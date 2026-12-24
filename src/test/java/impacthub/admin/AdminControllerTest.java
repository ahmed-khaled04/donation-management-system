package impacthub.admin;

import impacthub.TestDb;
import impacthub.beneficiary.DistributionService;
import impacthub.command.Command;
import impacthub.donation.DonationService;
import impacthub.event.EventService;
import impacthub.lookup.ResourceCategory;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Role;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.VolunteerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The admin page's actions through the real controller; the view only records what it is told to show. */
class AdminControllerTest {
    private static class CapturingAdminView extends AdminView {
        String message = "";
        String report = "";
        AdminOverview overview;
        List<Person> users = List.of();
        List<Command> history = List.of();

        CapturingAdminView(ImpactHubFacade facade) {
            super(facade);
        }

        @Override
        public void showMessage(String msg) {
            message = msg;
        }

        @Override
        public void showOverview(AdminOverview o) {
            overview = o;
        }

        @Override
        public void showUsers(List<Person> list) {
            users = list;
        }

        @Override
        public void showHistory(List<Command> list) {
            history = list;
        }

        @Override
        public void showReport(String text) {
            report = text;
        }
    }

    private PersonService people;
    private DonationService donations;
    private AdminController controller;
    private CapturingAdminView view;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        donations = new DonationService();
        ImpactHubFacade facade = new ImpactHubFacade(people, donations, new EventService(),
                new VolunteerService(), new DistributionService());
        view = new CapturingAdminView(facade);
        controller = new AdminController(view, facade);
    }

    @Test
    void loadsOverviewAndUsers() {
        people.register("Donor", "Sara", "sara@mail.com", "01000000001", "pass");

        controller.loadOverview();
        controller.loadUsers(null);

        assertEquals(1, view.overview.getUsersByRole().get(Role.DONOR));
        assertEquals(1, view.users.size());
    }

    @Test
    void deletingRefreshesTheOverviewAndReportsUnknownIds() {
        Person sara = people.register("Donor", "Sara", "sara@mail.com", "01000000001", "pass");

        controller.deleteUser(sara.getId());
        assertEquals("Deleted user #" + sara.getId() + ".", view.message);
        assertTrue(view.overview.getUsersByRole().isEmpty());

        controller.deleteUser(sara.getId());
        assertEquals("No user with id " + sara.getId() + ".", view.message);
    }

    @Test
    void createStaffShowsTheNewAccountOrTheError() {
        controller.createStaff("Nour", "nour@mail.com", "01000000003", "pass");
        assertTrue(view.message.startsWith("Created staff account #"));
        assertEquals(1, view.overview.getUsersByRole().get(Role.STAFF));

        controller.createStaff("Nour", "nour@mail.com", "01000000003", "pass");
        assertEquals("The e-mail nour@mail.com is already registered.", view.message);
    }

    @Test
    void creatingStaffCanBeUndoneAndRedone() {
        controller.createStaff("Nour", "nour@mail.com", "01000000003", "pass");
        assertEquals(1, view.history.size());

        controller.undoLast();
        assertEquals("Undone.", view.message);
        assertNull(view.overview.getUsersByRole().get(Role.STAFF));
        assertTrue(view.history.isEmpty());

        controller.redoLast();
        assertEquals("Redone.", view.message);
        assertEquals(1, view.overview.getUsersByRole().get(Role.STAFF));
        assertNotNull(people.authenticate("nour@mail.com", "pass"), "the redone account can log in");

        controller.undoLast();
        controller.undoLast();
        assertEquals("Nothing to undo.", view.message);
    }

    @Test
    void aFailedCommandIsNotAddedToTheHistory() {
        controller.createStaff("Nour", "not-an-email", "01000000003", "pass");

        assertTrue(view.history.isEmpty());
        controller.undoLast();
        assertEquals("Nothing to undo.", view.message);
    }

    @Test
    void everyReportKindIsShown() {
        int year = Year.now().getValue();
        Person sara = people.register("Donor", "Sara", "sara@mail.com", "01000000001", "pass");
        Person ali = people.register("Volunteer", "Ali", "ali@mail.com", "01000000002", "pass");
        int gala = new EventService().createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(3), "Hall").getId();
        int food = new GenericDAO<>(ResourceCategory.class).insert(new ResourceCategory("Food"));

        controller.generateReport("TAX", sara.getId(), year);
        assertTrue(view.report.startsWith("=== Tax statement " + year + " ==="));
        controller.generateReport("HOURS", ali.getId(), 0);
        assertTrue(view.report.startsWith("=== Volunteer hours: Ali ==="));
        controller.generateReport("ATTENDANCE", gala, 0);
        assertTrue(view.report.startsWith("=== Event attendance: Gala ==="));
        controller.generateReport("IMPACT", food, 0);
        assertTrue(view.report.startsWith("=== Impact summary: Food ==="));
        assertEquals("", view.message);
    }

    @Test
    void reportErrorsAreShownAsMessages() {
        controller.generateReport("TAX", 999, Year.now().getValue());

        assertEquals("No donor with id 999.", view.message);
        assertEquals("", view.report);
    }
}
