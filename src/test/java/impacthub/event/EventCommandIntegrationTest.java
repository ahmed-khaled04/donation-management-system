package impacthub.event;

import impacthub.TestDb;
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

/** The Events window's date changes through the real controller and command invoker. */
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
