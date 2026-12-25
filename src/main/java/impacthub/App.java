package impacthub;

import impacthub.admin.AdminView;
import impacthub.admin.ImpactHubFacade;
import impacthub.beneficiary.BeneficiaryView;
import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Need;
import impacthub.beneficiary.Resource;
import impacthub.dashboard.ActivityLogService;
import impacthub.dashboard.DashboardView;
import impacthub.donation.DonationService;
import impacthub.donation.DonationView;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.EventView;
import impacthub.lookup.LookupView;
import impacthub.lookup.ResourceCategory;
import impacthub.notification.Channel;
import impacthub.notification.MessageView;
import impacthub.notification.NotificationService;
import impacthub.notification.adapters.EmailAdapter;
import impacthub.notification.adapters.SmtpMailClient;
import impacthub.notification.channels.SocialMediaStrategy;
import impacthub.observer.AttendeeNotificationObserver;
import impacthub.observer.BeneficiaryNotificationObserver;
import impacthub.observer.ReceiptObserver;
import impacthub.observer.StatsObserver;
import impacthub.observer.StockObserver;
import impacthub.observer.Subject;
import impacthub.observer.ThankYouObserver;
import impacthub.observer.VolunteerNotificationObserver;
import impacthub.people.Beneficiary;
import impacthub.people.Donor;
import impacthub.people.PersonService;
import impacthub.people.PersonView;
import impacthub.people.Role;
import impacthub.people.Session;
import impacthub.people.Skill;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.security.ProtectedViewProxy;
import impacthub.volunteer.VolunteerService;
import impacthub.volunteer.VolunteerView;
import javafx.application.Application;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;


/** Starts the app: wires the services, observers and strategies, then opens the dashboard. */
public class App extends Application {
    @Override
    public void start(Stage stage) {
        NotificationService notificationService = new NotificationService();
        SocialMediaStrategy socialMedia = new SocialMediaStrategy();
        notificationService.registerStrategy(Channel.SOCIAL, socialMedia);
        // people with no preferred channel get e-mail, through the same adapter as everyone else
        notificationService.setStrategy(new EmailAdapter(new SmtpMailClient()));

        PersonService personService = new PersonService();
        DonationService donationService = new DonationService();
        new StatsObserver(donationService);
        new ThankYouObserver(donationService, notificationService);
        new ReceiptObserver(donationService);
        EventService eventService = new EventService();
        new AttendeeNotificationObserver(eventService, notificationService);
        DistributionService distributionService = new DistributionService();
        new StockObserver(distributionService);
        new BeneficiaryNotificationObserver(distributionService, notificationService);
        VolunteerService volunteerService = new VolunteerService();
        new VolunteerNotificationObserver(volunteerService, notificationService);

        if (isEmptyDatabase(personService)) {
            addSampleData(personService, eventService);
        }
        addAdminIfMissing(personService);

        // subscribed after the sample data, so only what users do is tracked
        Session session = new Session();
        ActivityLogService activityLog = new ActivityLogService(session);
        List<Subject> tracked = List.of(session, personService, donationService, eventService,
                volunteerService, distributionService);
        tracked.forEach(subject -> subject.registerObserver(activityLog));

        Map<String, Supplier<View>> services = new LinkedHashMap<>();
        services.put("People", () -> new PersonView(personService, session));
        services.put("Donations", () -> new DonationView(donationService, personService));
        services.put("Events", () -> new EventView(eventService, personService));
        services.put("Volunteers", () -> new VolunteerView(volunteerService, personService));
        services.put("Beneficiaries", () -> new BeneficiaryView(distributionService, personService));
        services.put("Messages", () -> {
            MessageView messages = new MessageView(notificationService, socialMedia, personService);
            messages.registerObserver(activityLog);
            return messages;
        });
        services.put("Lookup tables", () -> {
            LookupView lookups = new LookupView();
            lookups.registerObserver(activityLog);
            return lookups;
        });


        // Proxy: the admin page is only created and opened for an admin; others get a message instead.
        ImpactHubFacade facade = new ImpactHubFacade(personService, donationService, eventService,
                volunteerService, distributionService);
        AtomicReference<DashboardView> dashboard = new AtomicReference<>();
        View adminPage = new ProtectedViewProxy(() -> new AdminView(facade), session, Set.of(Role.ADMIN),
                () -> dashboard.get().showMessage("Only an admin can open the admin page."));
        services.put("Admin", () -> adminPage);

        dashboard.set(new DashboardView(stage, session, activityLog, () -> new PersonView(personService, session), services));
        dashboard.get().show();
    }

    /** Deleting every person must not bring the sample data back on top of the other tables. */
    private static boolean isEmptyDatabase(PersonService personService) {
        return personService.searchByName("").isEmpty()
                && new GenericDAO<>(Skill.class).findAll().isEmpty()
                && new GenericDAO<>(ResourceCategory.class).findAll().isEmpty()
                && new GenericDAO<>(Resource.class).findAll().isEmpty()
                && new GenericDAO<>(Event.class).findAll().isEmpty();
    }

    /** Every database gets one admin account, so the admin page can always be opened. */
    private static void addAdminIfMissing(PersonService personService) {
        boolean hasAdmin = personService.searchByName("").stream().anyMatch(p -> p.getRole() == Role.ADMIN);
        if (!hasAdmin) {
            personService.register("Admin", "Admin", "admin@impacthub.org", "01000000000", "1234");
        }
    }

    /** First run only: a few people, lookup rows, resources and an event to try the app with. */
    private static void addSampleData(PersonService personService, EventService eventService) {
        GenericDAO<Skill> skills = new GenericDAO<>(Skill.class);
        Skill firstAid = new Skill("First aid");
        Skill teaching = new Skill("Teaching");
        skills.insert(firstAid);
        skills.insert(teaching);
        skills.insert(new Skill("Cooking"));

        GenericDAO<ResourceCategory> categories = new GenericDAO<>(ResourceCategory.class);
        ResourceCategory food = new ResourceCategory("Food");
        ResourceCategory education = new ResourceCategory("Education");
        categories.insert(food);
        categories.insert(education);

        GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
        resources.insert(new Resource("Rice bag", "bags", 200, food));
        resources.insert(new Resource("School kit", "kits", 100, education));

        Donor sara = (Donor) personService.register("Donor", "Sara Ali", "sara@mail.com", "01000000001", "1234");
        sara.setTaxId("TX-1001");
        personService.update(sara);
        Donor omar = (Donor) personService.register("Donor", "Omar Co.", "omar@mail.com", "01000000002", "1234");
        omar.setDonorType("Corporate");
        omar.setPreferredChannel(Channel.SMS);
        personService.update(omar);

        Volunteer ali = (Volunteer) personService.register("Volunteer", "Ali Hassan", "ali@mail.com", "01000000003", "1234");
        ali.getSkills().add(firstAid);
        ali.getAvailability().add("Weekends");
        ali.getPreferences().add("Outreach");
        personService.update(ali);
        Volunteer mona = (Volunteer) personService.register("Volunteer", "Mona Adel", "mona@mail.com", "01000000004", "1234");
        mona.getSkills().add(teaching);
        mona.getAvailability().add("Evenings");
        mona.getPreferences().add("Workshop");
        mona.setPreferredChannel(Channel.SOCIAL);
        mona.setSocialHandle("mona.adel");
        personService.update(mona);

        Beneficiary fatma = (Beneficiary) personService.register("Beneficiary", "Fatma Said", "fatma@mail.com", "01000000005", "1234");
        fatma.setAddress("Cairo");
        fatma.setFamilySize(5);
        fatma.getNeeds().add(new Need(food, "Monthly food basket", 1));
        personService.update(fatma);
        Beneficiary hassan = (Beneficiary) personService.register("Beneficiary", "Hassan Omar", "hassan@mail.com", "01000000006", "1234");
        hassan.setAddress("Giza");
        hassan.setFamilySize(3);
        hassan.getNeeds().add(new Need(education, "School supplies for 2 children", 2));
        personService.update(hassan);

        eventService.createEvent("Fundraiser", "Charity Gala", LocalDateTime.now().plusDays(14).withHour(19).withMinute(0), "Grand Hall");
        eventService.createEvent("Workshop", "First Aid Training", LocalDateTime.now().plusDays(7).withHour(10).withMinute(0), "Community Center");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
