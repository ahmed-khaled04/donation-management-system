package impacthub.command;

import impacthub.TestDb;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.Fundraiser;
import impacthub.persistence.GenericDAO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChangeEventDateCommandTest {
    private static final LocalDateTime ORIGINAL = LocalDateTime.now().plusDays(30);
    private static final LocalDateTime NEW_DATE = ORIGINAL.plusDays(7);

    private final CommandInvoker invoker = new CommandInvoker();
    private EventService service;
    private GenericDAO<Event> events;
    private Event gala;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        service = new EventService();
        events = new GenericDAO<>(Event.class);
        gala = service.createEvent("Fundraiser", "Gala", ORIGINAL, "Hall");
    }

    @Test
    void executeUndoAndRedoPersistDatesAndNotifyObservers() {
        List<LocalDateTime> notifiedDates = new ArrayList<>();
        service.registerObserver((subject, change) -> {
            if (change.getType().equals("EVENT_DATE_CHANGED")) {
                notifiedDates.add(((Event) change.getPayload()).getDate());
            }
        });
        Command command = new ChangeEventDateCommand(service, gala, NEW_DATE);
        invoker.setCommand(command);

        invoker.executeCommand();
        assertEquals(NEW_DATE, savedGala().getDate());
        assertEquals(List.of(command), invoker.getHistory());

        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(ORIGINAL, savedGala().getDate());
        assertTrue(invoker.getHistory().isEmpty());

        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(NEW_DATE, savedGala().getDate());
        assertEquals(List.of(command), invoker.getHistory());
        assertEquals(List.of(NEW_DATE, ORIGINAL, NEW_DATE), notifiedDates);
    }

    @Test
    void eachOperationUsesTheLatestSavedEvent() {
        Command command = new ChangeEventDateCommand(service, gala, NEW_DATE);
        LocalDateTime dateBeforeExecute = ORIGINAL.plusDays(1);
        service.changeDate(savedGala(), dateBeforeExecute);
        service.changeVenue(savedGala(), "Garden");

        command.execute();
        assertEquals(NEW_DATE, savedGala().getDate());
        assertEquals("Garden", savedGala().getVenue());

        service.changeVenue(savedGala(), "Auditorium");
        command.undo();
        assertEquals(dateBeforeExecute, savedGala().getDate());
        assertEquals("Auditorium", savedGala().getVenue());

        LocalDateTime dateBeforeRedo = ORIGINAL.plusDays(2);
        service.changeDate(savedGala(), dateBeforeRedo);
        service.changeVenue(savedGala(), "Atrium");
        command.execute();
        assertEquals(NEW_DATE, savedGala().getDate());
        assertEquals("Atrium", savedGala().getVenue());
        command.undo();
        assertEquals(dateBeforeRedo, savedGala().getDate());
    }

    @Test
    void invalidNewDateLeavesPersistenceAndRedoHistoryIntact() {
        Command valid = new ChangeEventDateCommand(service, gala, NEW_DATE);
        invoker.setCommand(valid);
        invoker.executeCommand();
        assertTrue(invoker.undoButtonWasPushed());
        invoker.setCommand(new ChangeEventDateCommand(service, gala, LocalDateTime.now().minusDays(1)));

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertEquals(ORIGINAL, savedGala().getDate());
        assertTrue(invoker.getHistory().isEmpty());
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of(valid), invoker.getHistory());
        assertEquals(NEW_DATE, savedGala().getDate());
    }

    @Test
    void undoToAPastDateFailsAndRetainsTheCommandInHistory() {
        Event oldEvent = new Fundraiser("Old Gala", LocalDateTime.now().minusDays(1), "Hall");
        events.insert(oldEvent);
        Command command = new ChangeEventDateCommand(service, oldEvent, NEW_DATE);
        invoker.setCommand(command);
        invoker.executeCommand();

        assertThrows(IllegalArgumentException.class, invoker::undoButtonWasPushed);

        assertEquals(NEW_DATE, events.findById(oldEvent.getId()).getDate());
        assertEquals(List.of(command), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void undoIsRefusedWhenSomeoneElseMovedTheEventSince() {
        invoker.setCommand(new ChangeEventDateCommand(service, gala, NEW_DATE));
        invoker.executeCommand();
        LocalDateTime theirDate = NEW_DATE.plusDays(3);
        service.changeDate(savedGala(), theirDate);

        assertThrows(IllegalStateException.class, invoker::undoButtonWasPushed);

        assertEquals(theirDate, savedGala().getDate());
        assertEquals(1, invoker.getHistory().size());
    }

    @Test
    void redoOfADeletedEventFailsAndRemainsAvailableForRetry() {
        invoker.setCommand(new ChangeEventDateCommand(service, gala, NEW_DATE));
        invoker.executeCommand();
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(events.delete(gala.getId()));

        assertThrows(IllegalArgumentException.class, invoker::redoButtonWasPushed);
        assertTrue(invoker.getHistory().isEmpty());
        assertNull(savedGala());
        assertThrows(IllegalArgumentException.class, invoker::redoButtonWasPushed);
    }

    private Event savedGala() {
        return events.findById(gala.getId());
    }
}
