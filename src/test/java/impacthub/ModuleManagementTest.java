package impacthub;

import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.lookup.ResourceCategory;
import impacthub.notification.Channel;
import impacthub.notification.Message;
import impacthub.notification.MessageController;
import impacthub.notification.MessageView;
import impacthub.notification.NotificationService;
import impacthub.notification.NotificationStrategy;
import impacthub.notification.channels.SocialMediaStrategy;
import impacthub.observer.AttendeeNotificationObserver;
import impacthub.observer.BeneficiaryNotificationObserver;
import impacthub.observer.VolunteerNotificationObserver;
import impacthub.people.Beneficiary;
import impacthub.people.Donor;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Role;
import impacthub.people.Skill;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Reminders, matching volunteers, editing details, stock and messages. */
class ModuleManagementTest {
    private final List<String> sent = new ArrayList<>();
    private NotificationService notifications;
    private PersonService people;
    private EventService events;
    private VolunteerService volunteers;
    private DistributionService distributions;
    private Donor sara;
    private Volunteer ali;
    private Volunteer mona;
    private Beneficiary fatma;
    private Skill firstAid;
    private ResourceCategory food;
    private Event workshop;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        notifications = new NotificationService();
        NotificationStrategy spy = (to, msg) -> sent.add(to.getName() + ": " + msg.getBody());
        for (Channel c : Channel.values()) {
            notifications.registerStrategy(c, spy);
        }
        people = new PersonService();
        events = new EventService();
        volunteers = new VolunteerService();
        distributions = new DistributionService();
        sara = (Donor) people.register("Donor", "Sara", "sara@mail.com", "", "1234");
        ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "", "1234");
        mona = (Volunteer) people.register("Volunteer", "Mona", "mona@mail.com", "", "1234");
        fatma = (Beneficiary) people.register("Beneficiary", "Fatma", "fatma@mail.com", "", "1234");
        firstAid = new Skill("First aid");
        new GenericDAO<>(Skill.class).insert(firstAid);
        food = new ResourceCategory("Food");
        new GenericDAO<>(ResourceCategory.class).insert(food);
        workshop = events.createEvent("Workshop", "Training", LocalDateTime.now().plusDays(7), "Lab");
    }

    @Test
    void remindersReachEveryAttendeeOfAPlannedEventOnly() {
        new AttendeeNotificationObserver(events, notifications);
        assertThrows(IllegalArgumentException.class, () -> events.sendReminders(workshop)); // nobody registered
        events.registerAttendee(workshop, sara);
        events.registerAttendee(workshop, fatma);
        events.sendReminders(workshop);
        assertEquals(2, sent.size());
        assertTrue(sent.get(0).contains("is coming up on"));

        events.cancelEvent(workshop);
        assertThrows(IllegalArgumentException.class, () -> events.sendReminders(workshop));
        assertThrows(IllegalArgumentException.class, () -> events.changeVenue(workshop, "Hall"));
        assertEquals("Lab", workshop.getVenue());
        assertEquals(2, sent.size());
    }

    @Test
    void suitableVolunteersHaveTheSkillAndThoseWhoPreferTheEventComeFirst() {
        people.updateVolunteer(ali, List.of(firstAid), List.of("Weekends"), List.of("Outreach"));
        people.updateVolunteer(mona, List.of(firstAid), List.of(), List.of("Workshop"));
        people.register("Volunteer", "Unskilled", "u@mail.com", "", "1234");

        assertEquals(List.of("Mona", "Ali"), names(volunteers.findSuitable(workshop, firstAid)));
        assertEquals(List.of("Mona", "Ali", "Unskilled"), names(volunteers.findSuitable(workshop, null)));
        volunteers.assign(mona, workshop, "Trainer");
        assertEquals(List.of("Ali"), names(volunteers.findSuitable(workshop, firstAid)));
    }

    private static List<String> names(List<Volunteer> list) {
        return list.stream().map(Person::getName).toList();
    }

    @Test
    void editedDetailsAreSaved() {
        people.updateDonor(sara, "Corporate", " TX-9 ");
        people.updateVolunteer(ali, List.of(firstAid), List.of("Evenings"), List.of("Workshop"));
        people.updateBeneficiary(fatma, "Cairo", 5);
        people.addNeed(fatma, food, "Food basket", 1);

        Donor d = (Donor) people.findById(sara.getId());
        assertEquals("Corporate", d.getDonorType());
        assertEquals("TX-9", d.getTaxId());
        Volunteer v = (Volunteer) people.findById(ali.getId());
        assertEquals("First aid", v.getSkills().get(0).getName());
        assertEquals(List.of("Evenings"), v.getAvailability());
        assertEquals(List.of("Workshop"), v.getPreferences());
        Beneficiary b = (Beneficiary) people.findById(fatma.getId());
        assertEquals("Cairo", b.getAddress());
        assertEquals(5, b.getFamilySize());
        assertEquals("Food basket", b.getNeeds().get(0).getDescription());

        people.removeNeed(b, 0);
        assertTrue(((Beneficiary) people.findById(fatma.getId())).getNeeds().isEmpty());
    }

    @Test
    void wrongDetailsAreRefusedAndNothingIsSaved() {
        assertThrows(IllegalArgumentException.class, () -> people.updateContact(sara, "", Channel.SMS, ""));
        assertThrows(IllegalArgumentException.class, () -> people.updateContact(sara, "", Channel.SOCIAL, " "));
        assertThrows(IllegalArgumentException.class, () -> people.updateContact(sara, "abc", Channel.EMAIL, ""));
        assertThrows(IllegalArgumentException.class, () -> people.updateBeneficiary(fatma, " ", 3));
        assertThrows(IllegalArgumentException.class, () -> people.updateBeneficiary(fatma, "Cairo", 0));
        assertThrows(IllegalArgumentException.class, () -> people.addNeed(fatma, null, "Food", 1));
        assertThrows(IllegalArgumentException.class, () -> people.addNeed(fatma, food, " ", 1));
        assertEquals(Channel.EMAIL, people.findById(sara.getId()).getPreferredChannel());
        assertEquals("", fatma.getAddress());

        people.updateContact(sara, "01000000001", Channel.SOCIAL, "@sara");
        assertEquals(Channel.SOCIAL, people.findById(sara.getId()).getPreferredChannel());
        assertEquals("sara", people.findById(sara.getId()).getSocialHandle());
    }

    @Test
    void volunteersAndBeneficiariesAreNotified() {
        new VolunteerNotificationObserver(volunteers, notifications);
        new BeneficiaryNotificationObserver(distributions, notifications);
        Assignment a = volunteers.assign(ali, workshop, "Helper");
        volunteers.logHours(a, 2); // no message
        volunteers.removeHours(a, 2);
        volunteers.unassign(a);
        Resource rice = distributions.addResource("Rice", "bags", 10, food);
        distributions.cancelDistribution(distributions.recordDistribution(fatma, rice, 2));

        assertEquals(4, sent.size());
        assertTrue(sent.get(0).startsWith("Ali: ") && sent.get(0).contains("Helper at Training"));
        assertTrue(sent.get(1).contains("no longer assigned"));
        assertTrue(sent.get(2).startsWith("Fatma: ") && sent.get(2).contains("2 bags of Rice was recorded"));
        assertTrue(sent.get(3).contains("no longer recorded"));
    }

    @Test
    void resourcesCanBeAddedAndRestocked() {
        Resource rice = distributions.addResource("Rice", "bags", 10, food);
        distributions.restock(rice, 5);
        assertEquals(15, new GenericDAO<>(Resource.class).findById(rice.getId()).getStockQuantity());
        assertThrows(IllegalArgumentException.class, () -> distributions.addResource("rice", "kg", 1, food));
        assertThrows(IllegalArgumentException.class, () -> distributions.addResource("Oil", "kg", 1, null));
        assertThrows(IllegalArgumentException.class, () -> distributions.restock(rice, 0));
        assertThrows(IllegalArgumentException.class, () -> distributions.restock(rice, 1_000_000));
        assertEquals(15, rice.getStockQuantity());
    }

    @Test
    void staffCanMessagePeopleAndPostPublicly() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // fine: another test started it
        } catch (RuntimeException | LinkageError noDisplay) {
            Assumptions.abort("JavaFX cannot start here: " + noDisplay);
        }
        List<Message> posts = new ArrayList<>();
        SocialMediaStrategy social = new SocialMediaStrategy() {
            @Override
            public void post(Message msg) {
                posts.add(msg);
            }
        };
        List<String> shown = new ArrayList<>();
        MessageView view = new MessageView(notifications, social, people) {
            @Override
            public void showMessage(String msg) {
                shown.add(msg);
            }
        };
        MessageController controller = new MessageController(view, notifications, social, people);
        List<String> tracked = new ArrayList<>();
        controller.registerObserver((source, change) -> tracked.add(change.getType()));

        controller.sendToGroup(Role.VOLUNTEER, "Meeting", "Tomorrow at 5");
        assertEquals(List.of("Ali: Tomorrow at 5", "Mona: Tomorrow at 5"), sent);
        controller.sendToPerson(sara.getId(), "Hello", "Welcome");
        assertEquals("Sara: Welcome", sent.get(2));
        controller.postPublicly("Join us", "Food drive on Friday");
        assertEquals("Join us", posts.get(0).getSubject());

        controller.sendToPerson(999, "Hello", "Welcome");
        controller.sendToGroup(Role.DONOR, "", "Welcome");
        controller.postPublicly("Join us", " ");
        assertEquals(3, sent.size());
        assertEquals(1, posts.size());
        assertEquals(List.of("MESSAGE_SENT", "MESSAGE_SENT", "PUBLIC_POST"), tracked);
        assertEquals(6, shown.size());
    }
}
