package impacthub.admin;

import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.donation.Donation;
import impacthub.donation.DonationService;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.EventStatus;
import impacthub.event.ticket.Ticket;
import impacthub.people.Donor;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.VolunteerService;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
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
        Map<String, Integer> byType = new LinkedHashMap<>();
        for (Person p : everyone) {
            byType.merge(p.getClass().getSimpleName(), 1, Integer::sum);
        }

        List<Resource> lowStock = resourceTable.findAll().stream()
                .filter(r -> r.getStockQuantity() < LOW_STOCK_LIMIT)
                .toList();
        return new AdminOverview(totalRaised, allDonations.size(), upcoming, hours, byType, lowStock);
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

    /** kind "TAX": the tax statement of donor targetId for the given year. */
    public String generateReport(String kind, int targetId, int year) {
        if ("TAX".equals(kind)) {
            if (!(people.findById(targetId) instanceof Donor donor)) {
                throw new IllegalArgumentException("No donor with id " + targetId + ".");
            }
            return donations.generateTaxStatement(donor, year);
        }
        throw new IllegalArgumentException("Unknown report: " + kind + ".");
    }

    /** type is "Donor", "Volunteer", "Beneficiary"..., or null for everyone. */
    public List<Person> listUsers(String type) {
        return people.searchByName("").stream()
                .filter(p -> type == null || p.getClass().getSimpleName().equals(type))
                .toList();
    }

    public boolean deleteUser(int id) {
        return people.delete(id);
    }
}
