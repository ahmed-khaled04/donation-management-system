package impacthub.event.state;

import impacthub.event.Event;
import impacthub.event.EventStatus;
import impacthub.event.Fundraiser;
import impacthub.event.Workshop;
import impacthub.notification.Channel;
import impacthub.people.Donor;
import impacthub.people.Person;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What each state allows and refuses, without a database. */
class EventStateTest {
    private static final LocalDateTime DATE = LocalDateTime.now().plusDays(30);

    private final Person sara = new Donor("Sara", "sara@mail.com", "0101", Channel.EMAIL);
    private final Person omar = new Donor("Omar", "omar@mail.com", "0102", Channel.SMS);

    /** A gala Sara is registered for, moved to the given status through the real actions. */
    private Event galaIn(EventStatus status) {
        Event gala = new Fundraiser("Gala", DATE, "Hall");
        gala.register(sara);
        switch (status) {
            case PLANNED -> { }
            case ONGOING -> gala.start();
            case COMPLETED -> {
                gala.start();
                gala.complete();
            }
            case CANCELLED -> gala.cancel();
        }
        assertEquals(status, gala.getStatus());
        return gala;
    }

    private void run(Event gala, String action) {
        switch (action) {
            case "start" -> gala.start();
            case "complete" -> gala.complete();
            case "cancel" -> gala.cancel();
            case "register" -> gala.register(omar);
            case "sellTicket" -> gala.sellTicket(omar);
            case "changeDate" -> gala.updateDate(DATE.plusDays(1));
            case "markAttendance" -> gala.markAttendance(sara);
            default -> fail("Unknown action " + action);
        }
    }

    @Test
    void aNewEventIsPlanned() {
        assertEquals(EventStatus.PLANNED, new Fundraiser("Gala", DATE, "Hall").getStatus());
    }

    @ParameterizedTest
    @CsvSource({
            "PLANNED, start, ONGOING",
            "PLANNED, cancel, CANCELLED",
            "ONGOING, complete, COMPLETED",
            "ONGOING, cancel, CANCELLED"
    })
    void allowedTransitionsMoveTheEvent(EventStatus from, String action, EventStatus to) {
        Event gala = galaIn(from);
        run(gala, action);
        assertEquals(to, gala.getStatus());
    }

    @ParameterizedTest
    @CsvSource({
            "PLANNED, complete, has not started",
            "PLANNED, markAttendance, has not started",
            "ONGOING, start, already started",
            "ONGOING, register, registration is closed",
            "ONGOING, sellTicket, tickets are no longer sold",
            "ONGOING, changeDate, date cannot change",
            "COMPLETED, start, already completed",
            "COMPLETED, complete, already completed",
            "COMPLETED, cancel, already completed",
            "COMPLETED, register, already completed",
            "COMPLETED, sellTicket, already completed",
            "COMPLETED, changeDate, already completed",
            "COMPLETED, markAttendance, already completed",
            "CANCELLED, start, already cancelled",
            "CANCELLED, complete, already cancelled",
            "CANCELLED, cancel, already cancelled",
            "CANCELLED, register, already cancelled",
            "CANCELLED, sellTicket, already cancelled",
            "CANCELLED, changeDate, already cancelled",
            "CANCELLED, markAttendance, already cancelled"
    })
    void refusedActionsExplainWhyAndChangeNothing(EventStatus status, String action, String reason) {
        Event gala = galaIn(status);

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> run(gala, action));

        assertTrue(refused.getMessage().startsWith("Gala "), refused.getMessage());
        assertTrue(refused.getMessage().contains(reason), refused.getMessage());
        assertEquals(status, gala.getStatus());
        assertEquals(List.of(sara), gala.getAttendees());
        assertTrue(gala.getAttended().isEmpty());
        assertEquals(DATE, gala.getDate());
    }

    @Test
    void aPlannedEventAcceptsPeopleAndANewDate() {
        Event gala = galaIn(EventStatus.PLANNED);
        gala.sellTicket(omar);
        gala.updateDate(DATE.plusDays(1));

        assertEquals(List.of(sara, omar), gala.getAttendees());
        assertEquals(DATE.plusDays(1), gala.getDate());
    }

    @Test
    void anOngoingEventMarksOnlyRegisteredPeople() {
        Event gala = galaIn(EventStatus.ONGOING);
        gala.markAttendance(sara);
        gala.markAttendance(omar);
        assertEquals(List.of(sara), gala.getAttended());
    }

    @Test
    void aFullWorkshopRefusesNewPeopleButStillSellsToSomeoneRegistered() {
        Workshop java = new Workshop("Java", DATE, "Lab");
        java.register(sara);
        while (!java.isFull()) {
            java.register(new Donor("Guest", "guest@mail.com", "", Channel.EMAIL));
        }
        assertEquals(java.getCapacity(), java.getAttendees().size());

        assertThrows(IllegalArgumentException.class, () -> java.register(omar));
        assertThrows(IllegalArgumentException.class, () -> java.sellTicket(omar));
        assertDoesNotThrow(() -> java.sellTicket(sara));
        assertEquals(java.getCapacity(), java.getAttendees().size());
    }

    @ParameterizedTest
    @EnumSource(EventStatus.class)
    void everyStateReportsItsOwnStatus(EventStatus status) {
        Event gala = galaIn(EventStatus.PLANNED);
        EventState state = switch (status) {
            case PLANNED -> gala.getPlannedState();
            case ONGOING -> gala.getOngoingState();
            case COMPLETED -> gala.getCompletedState();
            case CANCELLED -> gala.getCancelledState();
        };
        assertEquals(status, state.getStatus());
    }
}
