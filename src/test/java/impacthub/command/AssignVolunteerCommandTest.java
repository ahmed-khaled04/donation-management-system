package impacthub.command;

import impacthub.TestDb;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.people.PersonService;
import impacthub.people.Volunteer;
import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssignVolunteerCommandTest {
    private final CommandInvoker invoker = new CommandInvoker();
    private PersonService people;
    private VolunteerService service;
    private Volunteer ali;
    private Event training;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        service = new VolunteerService();
        ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "01000000000", "pass");
        training = new EventService().createEvent("Workshop", "Training", LocalDateTime.now().plusDays(30), "Hall");
    }

    @Test
    void executeUndoAndRedoPersistTheAssignmentAndNotifyObservers() {
        List<String> changes = new ArrayList<>();
        service.registerObserver((subject, change) -> changes.add(change.getType()));
        invoker.setCommand(new AssignVolunteerCommand(service, ali, training, "Helper"));

        invoker.executeCommand();
        Assignment saved = onlyAssignment();
        assertEquals(ali.getId(), saved.getVolunteer().getId());
        assertEquals("Helper", saved.getRole());

        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(service.getAssignmentsByEvent(training).isEmpty());

        assertTrue(invoker.redoButtonWasPushed());
        assertEquals("Helper", onlyAssignment().getRole());

        // the redone assignment is a new record, and undo must remove that one
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(service.getAssignmentsByEvent(training).isEmpty());
        assertEquals(List.of("VOLUNTEER_ASSIGNED", "VOLUNTEER_UNASSIGNED",
                "VOLUNTEER_ASSIGNED", "VOLUNTEER_UNASSIGNED"), changes);
    }

    @Test
    void aDuplicateAssignmentFailsAndIsNotRecorded() {
        service.assign(ali, training, "Driver");
        invoker.setCommand(new AssignVolunteerCommand(service, ali, training, "Helper"));

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertEquals("Driver", onlyAssignment().getRole());
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void undoIsRefusedWhileHoursAreLoggedAndCanBeRetried() {
        Command command = new AssignVolunteerCommand(service, ali, training, "Helper");
        invoker.setCommand(command);
        invoker.executeCommand();
        service.logHours(onlyAssignment(), 4);

        assertThrows(IllegalArgumentException.class, invoker::undoButtonWasPushed);
        assertEquals(4, onlyAssignment().getHoursWorked());
        assertEquals(List.of(command), invoker.getHistory());

        service.removeHours(onlyAssignment(), 4);
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(service.getAssignmentsByEvent(training).isEmpty());
    }

    @Test
    void redoForADeletedVolunteerFailsAndSavesNothing() {
        invoker.setCommand(new AssignVolunteerCommand(service, ali, training, "Helper"));
        invoker.executeCommand();
        assertTrue(invoker.undoButtonWasPushed());
        people.delete(ali.getId());

        assertThrows(IllegalArgumentException.class, invoker::redoButtonWasPushed);

        assertTrue(service.getAssignmentsByEvent(training).isEmpty());
        assertTrue(invoker.getHistory().isEmpty());
    }

    private Assignment onlyAssignment() {
        List<Assignment> saved = service.getAssignmentsByEvent(training);
        assertEquals(1, saved.size());
        return saved.get(0);
    }
}
