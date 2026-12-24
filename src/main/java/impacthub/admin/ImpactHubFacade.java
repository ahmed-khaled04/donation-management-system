package impacthub.admin;

import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.donation.Donation;
import impacthub.donation.DonationService;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.EventStatus;
import impacthub.event.ticket.Ticket;
import impacthub.lookup.ResourceCategory;
import impacthub.people.Donor;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Role;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.report.EventAttendanceReport;
import impacthub.report.ImpactSummaryReport;
import impacthub.report.ReportGenerator;
import impacthub.report.TaxStatementReport;
import impacthub.report.VolunteerHoursReport;
import impacthub.volunteer.VolunteerService;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Facade pattern: one simple entry point to the five services for the admin page.
 * The admin page (the client) never talks to the services directly.
 */
public class ImpactHubFacade {
    /** A resource with fewer units than this is shown as low stock. */
    public static final int LOW_STOCK_LIMIT = 20;

    private final PersonService people;
    private final DonationService donations;
    private final EventService events;
    private final VolunteerService volunteers;
    private final DistributionService distributions;

    private final GenericDAO<Event> eventTable = new GenericDAO<>(Event.class);
    private final GenericDAO<Resource> resourceTable = new GenericDAO<>(Resource.class);
    private final GenericDAO<ResourceCategory> categoryTable = new GenericDAO<>(ResourceCategory.class);

    public ImpactHubFacade(PersonService people, DonationService donations, EventService events,
                           VolunteerService volunteers, DistributionService distributions) {
        this.people = people;
        this.donations = donations;
        this.events = events;
        this.volunteers = volunteers;
        this.distributions = distributions;
    }

    /** Gathers the numbers of every module in one call. */
    public AdminOverview getOverview() {
        List<Donation> allDonations = donations.getAllDonations();
        double totalRaised = allDonations.stream().mapToDouble(Donation::getAmount).sum();

        LocalDateTime now = LocalDateTime.now();
        int upcoming = (int) eventTable.findAll().stream()
                .filter(e -> e.getStatus() == EventStatus.PLANNED && e.getDate().isAfter(now))
                .count();

        List<Person> everyone = people.searchByName("");
        double hours = everyone.stream()
                .filter(Volunteer.class::isInstance)
                .mapToDouble(p -> ((Volunteer) p).getTotalHours())
                .sum();
        Map<Role, Integer> byRole = new EnumMap<>(Role.class);
        for (Person p : everyone) {
            byRole.merge(p.getRole(), 1, Integer::sum);
        }

        List<Resource> lowStock = resourceTable.findAll().stream()
                .filter(r -> r.getStockQuantity() < LOW_STOCK_LIMIT)
                .toList();
        return new AdminOverview(totalRaised, allDonations.size(), upcoming, hours, byRole, lowStock);
    }

    /** Registers the person for the event and sells them a ticket ("VIP" / "MEAL" extras). */
    public Ticket bookEvent(int personId, int eventId, List<String> extras) {
        Person person = people.findById(personId);
        if (person == null) {
            throw new IllegalArgumentException("No person with id " + personId + ".");
        }
        Event event = eventTable.findById(eventId);
        if (event == null) {
            throw new IllegalArgumentException("No event with id " + eventId + ".");
        }
        return events.sellTicket(event, person, extras);
    }

    /**
     * Closes the event: one that has already taken place is completed, a future one is cancelled.
     * Returns what was done, for the admin page to show.
     */
    public String closeEvent(int eventId) {
        Event event = eventTable.findById(eventId);
        if (event == null) {
            throw new IllegalArgumentException("No event with id " + eventId + ".");
        }
        if (event.getDate().isAfter(LocalDateTime.now())) {
            events.cancelEvent(event);
            return "Cancelled " + event.getName() + ".";
        }
        // only an ongoing event can be completed, so start one that nobody started
        if (event.getStatus() == EventStatus.PLANNED) {
            events.startEvent(event);
        }
        events.completeEvent(event);
        return "Completed " + event.getName() + ".";
    }

    /**
     * Every report is a ReportGenerator. The kind decides what targetId means:
     * "TAX" a donor (the only report that uses the year), "HOURS" a volunteer, "ATTENDANCE" an event and
     * "IMPACT" a resource category, whose program is measured.
     */
    public String generateReport(String kind, int targetId, int year) {
        return createReport(kind, targetId, year).generate();
    }

    private ReportGenerator createReport(String kind, int targetId, int year) {
        switch (kind) {
            case "TAX" -> {
                if (!(people.findById(targetId) instanceof Donor donor)) {
                    throw new IllegalArgumentException("No donor with id " + targetId + ".");
                }
                return new TaxStatementReport(donations, donor, year);
            }
            case "HOURS" -> {
                if (!(people.findById(targetId) instanceof Volunteer volunteer)) {
                    throw new IllegalArgumentException("No volunteer with id " + targetId + ".");
                }
                return new VolunteerHoursReport(volunteer);
            }
            case "ATTENDANCE" -> {
                Event event = eventTable.findById(targetId);
                if (event == null) {
                    throw new IllegalArgumentException("No event with id " + targetId + ".");
                }
                return new EventAttendanceReport(events, event);
            }
            case "IMPACT" -> {
                ResourceCategory category = categoryTable.findById(targetId);
                if (category == null) {
                    throw new IllegalArgumentException("No resource category with id " + targetId + ".");
                }
                if (category.getProgram() == null) {
                    throw new IllegalArgumentException("There is no impact measure for " + category.getName() + ".");
                }
                return new ImpactSummaryReport(distributions, category.getProgram());
            }
            default -> throw new IllegalArgumentException("Unknown report: " + kind + ".");
        }
    }

    /** role null lists everyone. */
    public List<Person> listUsers(Role role) {
        return people.searchByName("").stream()
                .filter(p -> role == null || p.getRole() == role)
                .toList();
    }

    /** Staff accounts are only made here, never through the public sign-up. */
    public Person createStaffAccount(String name, String email, String phone, String password) {
        return people.register("Staff", name, email, phone, password);
    }

    /** Admin accounts cannot be deleted from the admin page, so there is always someone who can open it. */
    public boolean deleteUser(int id) {
        if (people.findById(id) instanceof Person p && p.getRole() == Role.ADMIN) {
            throw new IllegalArgumentException("Admin accounts cannot be deleted here.");
        }
        return people.delete(id);
    }
}
