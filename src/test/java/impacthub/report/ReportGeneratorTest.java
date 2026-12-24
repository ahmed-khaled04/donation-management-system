package impacthub.report;

import impacthub.TestDb;
import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.donation.DonationService;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.ticket.Ticket;
import impacthub.lookup.ResourceCategory;
import impacthub.people.Beneficiary;
import impacthub.people.Donor;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportGeneratorTest {
    private static final String FOOTER = "=== End of report ===\n";

    private PersonService people;
    private EventService events;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        events = new EventService();
    }

    /** A report that records the order its steps are called in. */
    private static class RecordingReport extends ReportGenerator {
        final List<String> calls = new ArrayList<>();
        private final boolean signed;

        RecordingReport(boolean signed) {
            this.signed = signed;
        }

        @Override
        protected String getTitle() {
            calls.add("title");
            return "Test";
        }

        @Override
        protected void collectData() {
            calls.add("collect");
        }

        @Override
        protected String formatBody() {
            calls.add("body");
            return "BODY\n";
        }

        @Override
        protected boolean includeSignature() {
            return signed;
        }
    }

    private Event workshop(String name) {
        return events.createEvent("Workshop", name, LocalDateTime.now().plusDays(30), "Hall");
    }

    @Test
    void generateRunsTheStepsInTheTemplateOrder() {
        RecordingReport report = new RecordingReport(false);
        String text = report.generate();

        assertEquals(List.of("collect", "title", "body"), report.calls, "data is collected before anything is written");
        assertTrue(text.startsWith("=== Test ==="));
        assertTrue(text.indexOf("=== Test ===") < text.indexOf("BODY"));
        assertTrue(text.endsWith(FOOTER));
    }

    @Test
    void theSignatureHookIsOffByDefaultAndGoesBeforeTheFooter() {
        assertFalse(new RecordingReport(false).generate().contains("Signed:"));

        String signed = new RecordingReport(true).generate();
        assertTrue(signed.indexOf("BODY") < signed.indexOf("Signed:"));
        assertTrue(signed.indexOf("Signed:") < signed.indexOf(FOOTER));
    }

    @Test
    void taxStatementIsSignedAndTotalsOnlyThatYear() {
        DonationService donations = new DonationService();
        Donor sara = (Donor) people.register("Donor", "Sara", "sara@mail.com", "01000000000", "pass");
        Donor omar = (Donor) people.register("Donor", "Omar", "omar@mail.com", "01000000000", "pass");
        donations.recordDonation("Online", sara, 100);
        donations.recordDonation("Check", sara, 50);
        donations.recordDonation("Online", omar, 999);
        int year = Year.now().getValue();

        String text = new TaxStatementReport(donations, sara, year).generate();
        assertTrue(text.startsWith("=== Tax statement " + year + " ==="));
        assertTrue(text.contains("Sara") && !text.contains("Omar"));
        assertTrue(text.contains("Total: 150.0 EGP"));
        assertTrue(text.contains("Signed:"), "the tax statement overrides the hook");
        assertTrue(new TaxStatementReport(donations, sara, year - 1).generate().contains("Total: 0.0 EGP"));
    }

    @Test
    void volunteerHoursListsOnlyThatVolunteersAssignments() {
        VolunteerService volunteers = new VolunteerService();
        Volunteer ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "01000000000", "pass");
        Volunteer mona = (Volunteer) people.register("Volunteer", "Mona", "mona@mail.com", "01000000000", "pass");
        Assignment first = volunteers.assign(ali, workshop("Training"), "Helper");
        Assignment second = volunteers.assign(ali, workshop("Cleanup"), "Lead");
        volunteers.logHours(first, 4);
        volunteers.logHours(second, 2.5);
        volunteers.logHours(volunteers.assign(mona, workshop("Other"), "Helper"), 8);

        String text = new VolunteerHoursReport(ali).generate();
        assertTrue(text.startsWith("=== Volunteer hours: Ali ==="));
        assertTrue(text.contains("Training") && text.contains("Cleanup") && !text.contains("Other"));
        assertTrue(text.contains("Assignments: 2"));
        assertTrue(text.contains("Total: 6.5 h"));
        assertFalse(text.contains("Signed:"), "only the tax statement is signed");
        assertTrue(text.endsWith(FOOTER));
    }

    @Test
    void eventAttendanceCountsRegisteredAttendedAndTickets() {
        Event gala = events.createEvent("Fundraiser", "Gala", LocalDateTime.now().plusDays(10), "Hall");
        Person sara = people.register("Donor", "Sara", "sara@mail.com", "01000000000", "pass");
        Person omar = people.register("Donor", "Omar", "omar@mail.com", "01000000000", "pass");
        Ticket t1 = events.sellTicket(gala, sara, List.of());
        Ticket t2 = events.sellTicket(gala, omar, List.of("VIP"));
        events.startEvent(gala);
        events.markAttendance(gala, sara);

        String text = new EventAttendanceReport(events, gala).generate();
        assertTrue(text.startsWith("=== Event attendance: Gala ==="));
        assertTrue(text.contains("Registered: 2"));
        assertTrue(text.contains("Attended: 1"));
        assertTrue(text.contains("Attendance rate: 50.0%"));
        assertTrue(text.contains("Tickets sold: 2"));
        assertTrue(text.contains("Ticket revenue: " + (t1.getPrice() + t2.getPrice()) + " EGP"));
    }

    @Test
    void eventWithNobodyRegisteredHasAZeroRate() {
        String text = new EventAttendanceReport(events, workshop("Empty")).generate();
        assertTrue(text.contains("Registered: 0"));
        assertTrue(text.contains("Attendance rate: 0.0%"));
    }

    @Test
    void impactSummaryUsesTheProgramsImpactStrategy() {
        DistributionService distributions = new DistributionService();
        ResourceCategory food = new ResourceCategory("Food");
        new GenericDAO<>(ResourceCategory.class).insert(food);
        Resource rice = new Resource("Rice", "bags", 100, food);
        new GenericDAO<>(Resource.class).insert(rice);
        Beneficiary fatma = (Beneficiary) people.register("Beneficiary", "Fatma", "fatma@mail.com", "01000000000", "pass");
        fatma.setFamilySize(5);
        people.update(fatma);
        distributions.recordDistribution(fatma, rice, 2);

        String text = new ImpactSummaryReport(distributions, "Food").generate();
        assertTrue(text.startsWith("=== Impact summary: Food ==="));
        assertTrue(text.contains("Program: Food aid"));
        assertTrue(text.contains("Score: 5.0"));
        assertTrue(text.endsWith(FOOTER));
    }

    @Test
    void impactSummaryRefusesAProgramWithNoMeasure() {
        assertThrows(IllegalArgumentException.class,
                () -> new ImpactSummaryReport(new DistributionService(), "Health").generate());
    }
}
