package impacthub.event;

import impacthub.TestDb;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The Events window's date and status changes through the real controller and command invoker. */
class EventCommandIntegrationTest {
    private static class CapturingView extends EventView {
        final List<String> messages = new ArrayList<>();
        final List<LocalDateTime> listedDates = new ArrayList<>();

        CapturingView(EventService events, PersonService people) {
            super(events, people);
        }

        @Override
        public void showMessage(String msg) {
            messages.add(msg);
        }

        @Override
        public void showEventList(List<Event> list) {
            listedDates.add(list.get(0).getDate());
        }

        String lastMessage() {
            return messages.get(messages.size() - 1);
        }
    }

    private static final LocalDateTime ORIGINAL = LocalDateTime.now().plusDays(30);
    private static final LocalDateTime MOVED = ORIGINAL.plusDays(7);

    private final GenericDAO<Event> events = new GenericDAO<>(Event.class);
    private CapturingView view;
    private EventController controller;
    private Event gala;

    /** The view is a JavaFX class; these tests are skipped on a machine with no display. */
    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // fine: another test started it
        } catch (RuntimeException | LinkageError noDisplay) {
            Assumptions.abort("JavaFX cannot start here: " + noDisplay);
        }
    }

    @BeforeEach
    void setUp() {
        TestDb.clear();
        EventService service = new EventService();
        PersonService people = new PersonService();
        view = new CapturingView(service, people);
        controller = new EventController(view, service, people);
        gala = service.createEvent("Fundraiser", "Gala", ORIGINAL, "Hall");
    }

    @Test
    void statusButtonsMoveTheEventAndExplainRefusals() {
        controller.changeStatus(gala.getId(), "COMPLETE");
        assertEquals("Gala has not started, so it cannot be completed.", view.lastMessage());

        controller.changeStatus(gala.getId(), "START");
        assertEquals("Gala is now ongoing.", view.lastMessage());
        controller.changeStatus(gala.getId(), "COMPLETE");
        assertEquals("Gala is now completed.", view.lastMessage());
        controller.changeStatus(gala.getId(), "CANCEL");
        assertEquals("Gala is already completed.", view.lastMessage());

        assertEquals(EventStatus.COMPLETED, events.findById(gala.getId()).getStatus());
        controller.changeStatus(999, "START");
        assertEquals("No event with id 999.", view.lastMessage());
    }

    @Test
    void attendanceIsMarkedOnceTheEventStarted() {
        Person sara = new PersonService().register("Donor", "Sara", "sara@mail.com", "01000000001", "pass");
        controller.registerAttendee(gala.getId(), sara.getId());
        controller.markAttendance(gala.getId(), sara.getId());
        assertEquals("Gala has not started, so attendance cannot be marked yet.", view.lastMessage());

        controller.changeStatus(gala.getId(), "START");
        controller.markAttendance(gala.getId(), sara.getId());
        assertEquals("Sara attended Gala.", view.lastMessage());
        assertEquals(1, events.findById(gala.getId()).getAttended().size());

        controller.markAttendance(gala.getId(), sara.getId());
        assertTrue(view.lastMessage().contains("already marked"));
        controller.markAttendance(gala.getId(), 999);
        assertEquals("Check the event id and person id.", view.lastMessage());
    }

    @Test
    void aDateChangeCannotBeUndoneOnceTheEventStarted() {
        controller.changeDate(gala.getId(), MOVED);
        controller.changeStatus(gala.getId(), "START");
        controller.undo();

        assertTrue(view.lastMessage().startsWith("Cannot undo: Gala has already started"));
        assertEquals(MOVED, savedDate());
    }

    @Test
    void changeUndoAndRedoPersistTheDateAndRefreshTheList() {
        controller.changeDate(gala.getId(), MOVED);
        controller.undo();
        assertEquals(ORIGINAL, savedDate());
        controller.redo();

        assertEquals(MOVED, savedDate());
        assertEquals(List.of(MOVED, ORIGINAL, MOVED), view.listedDates);
        assertTrue(view.lastMessage().startsWith("Redone: "));
    }

    @Test
    void anInvalidDateIsReportedAndKeepsTheHistory() {
        controller.changeDate(gala.getId(), MOVED);
        controller.changeDate(gala.getId(), LocalDateTime.now().minusDays(1));
        assertEquals("The date must be in the future.", view.lastMessage());

        controller.undo();
        assertEquals(ORIGINAL, savedDate());
        controller.undo();
        assertEquals("Nothing to undo.", view.lastMessage());
    }

    @Test
    void aFailedUndoIsReportedAndStaysInTheHistory() {
        controller.changeDate(gala.getId(), MOVED);
        events.delete(gala.getId());

        controller.undo();
        controller.undo();

        // both attempts found the command still there to undo
        assertEquals(2, view.messages.stream().filter(m -> m.startsWith("Cannot undo: ")).count());
        controller.redo();
        assertEquals("Nothing to redo.", view.lastMessage());
    }

    private LocalDateTime savedDate() {
        return events.findById(gala.getId()).getDate();
    }
}
