package impacthub.admin;

import impacthub.TestDb;
import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.donation.DonationService;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.EventStatus;
import impacthub.event.ticket.Ticket;
import impacthub.lookup.ResourceCategory;
import impacthub.people.Donor;
import impacthub.people.PersonService;
import impacthub.people.Role;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImpactHubFacadeTest {
    private PersonService people;
    private DonationService donations;
    private EventService events;
    private VolunteerService volunteers;
    private ImpactHubFacade facade;
    private Donor sara;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        donations = new DonationService();
        events = new EventService();
        volunteers = new VolunteerService();
        facade = new ImpactHubFacade(people, donations, events, volunteers, new DistributionService());
        sara = (Donor) people.register("Donor", "Sara", "sara@mail.com", "01000000001", "pass");
    }

    @Test
    void overviewGathersEveryModule() {
        donations.recordDonation("Online", sara, 300);
        donations.recordDonation("Check", sara, 200);
        Event gala = events.createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(3), "Hall");
        Volunteer ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "01000000002", "pass");
        Assignment a = volunteers.assign(ali, gala, "Usher");
        volunteers.logHours(a, 4);
        ResourceCategory food = new ResourceCategory("Food");
        new GenericDAO<>(ResourceCategory.class).insert(food);
        GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
        resources.insert(new Resource("Rice", "bags", 5, food));
        resources.insert(new Resource("Oil", "bottles", 500, food));

        AdminOverview o = facade.getOverview();

        assertEquals(500, o.getTotalRaised());
        assertEquals(2, o.getDonationCount());
        assertEquals(1, o.getUpcomingEvents());
        assertEquals(4, o.getVolunteerHours());
        assertEquals(1, o.getUsersByRole().get(Role.DONOR));
        assertEquals(1, o.getUsersByRole().get(Role.VOLUNTEER));
        assertEquals(List.of("Rice"), o.getLowStock().stream().map(Resource::getName).toList());
    }

    @Test
    void bookEventSellsATicketAndRegistersThePerson() {
        Event gala = events.createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(3), "Hall");

        Ticket ticket = facade.bookEvent(sara.getId(), gala.getId(), List.of("VIP"));

        assertTrue(ticket.getDescription().contains("VIP"));
        assertEquals(1, events.getTicketsByEvent(gala).size());
        assertThrows(IllegalArgumentException.class, () -> facade.bookEvent(999, gala.getId(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> facade.bookEvent(sara.getId(), 999, List.of()));
    }

    @Test
    void closingAFutureEventCancelsItOnce() {
        Event gala = events.createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(3), "Hall");

        assertEquals("Cancelled Gala.", facade.closeEvent(gala.getId()));
        assertEquals(EventStatus.CANCELLED, new GenericDAO<>(Event.class).findById(gala.getId()).getStatus());
        assertEquals(0, facade.getOverview().getUpcomingEvents());
        assertThrows(IllegalArgumentException.class, () -> facade.closeEvent(gala.getId()));
        assertThrows(IllegalArgumentException.class, () -> facade.closeEvent(999));
    }

    @Test
    void closingAPastEventCompletesIt() {
        Event gala = events.createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(3), "Hall");
        gala.updateDate(LocalDateTime.now().minusDays(1)); // the service refuses past dates, so set it directly
        new GenericDAO<>(Event.class).update(gala);

        assertEquals("Completed Gala.", facade.closeEvent(gala.getId()));
        assertEquals(EventStatus.COMPLETED, new GenericDAO<>(Event.class).findById(gala.getId()).getStatus());
    }

    @Test
    void listUsersFiltersByType() {
        people.register("Volunteer", "Ali", "ali@mail.com", "01000000002", "pass");

        assertEquals(2, facade.listUsers(null).size());
        assertEquals(List.of("Ali"), facade.listUsers(Role.VOLUNTEER).stream().map(p -> p.getName()).toList());
    }

    @Test
    void staffAccountsAreCreatedOnlyThroughTheFacade() {
        var staff = facade.createStaffAccount("Nour", "nour@mail.com", "01000000003", "pass");

        assertEquals(Role.STAFF, staff.getRole());
        assertEquals(List.of("Nour"), facade.listUsers(Role.STAFF).stream().map(p -> p.getName()).toList());
        assertThrows(IllegalArgumentException.class,
                () -> facade.createStaffAccount("Nour", "nour@mail.com", "01000000003", "pass"));
    }

    @Test
    void adminsCannotBeDeleted() {
        var admin = people.register("Admin", "Boss", "boss@mail.com", "01000000004", "pass");

        assertThrows(IllegalArgumentException.class, () -> facade.deleteUser(admin.getId()));
        assertEquals(1, facade.listUsers(Role.ADMIN).size());
    }

    @Test
    void deleteUserRemovesThePerson() {
        assertTrue(facade.deleteUser(sara.getId()));
        assertFalse(facade.deleteUser(sara.getId()));
        assertTrue(facade.listUsers(null).isEmpty());
    }

    @Test
    void reportsRefuseATargetOfTheWrongKind() {
        ResourceCategory clothes = new ResourceCategory("Clothes");
        new GenericDAO<>(ResourceCategory.class).insert(new ResourceCategory("Food"));
        new GenericDAO<>(ResourceCategory.class).insert(new ResourceCategory("Education"));
        new GenericDAO<>(ResourceCategory.class).insert(clothes);

        assertRefused("No volunteer with id " + sara.getId() + ".", "HOURS", sara.getId());
        assertRefused("No event with id 999.", "ATTENDANCE", 999);
        assertRefused("No resource category with id 999.", "IMPACT", 999);
        assertRefused("There is no impact measure for Clothes.", "IMPACT", clothes.getId());
    }

    private void assertRefused(String message, String kind, int targetId) {
        assertEquals(message, assertThrows(IllegalArgumentException.class,
                () -> facade.generateReport(kind, targetId, 0)).getMessage());
    }

    @Test
    void taxReportIsBuiltForADonorOnly() {
        donations.recordDonation("Online", sara, 250);

        String report = facade.generateReport("TAX", sara.getId(), Year.now().getValue());

        assertTrue(report.startsWith("=== Tax statement " + Year.now().getValue() + " ==="));
        assertTrue(report.contains("Sara"));
        assertTrue(report.contains("Total: 250.0 EGP"));
        assertTrue(report.contains("Signed:"), "the tax report overrides the signature hook");
        assertTrue(report.endsWith("=== End of report ===\n"));
        assertThrows(IllegalArgumentException.class, () -> facade.generateReport("TAX", 999, 2026));
        assertThrows(IllegalArgumentException.class, () -> facade.generateReport("NOPE", sara.getId(), 2026));
    }
}
