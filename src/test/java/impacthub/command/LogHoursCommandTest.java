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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogHoursCommandTest {
    private final CommandInvoker invoker = new CommandInvoker();
    private PersonService people;
    private VolunteerService service;
    private Volunteer ali;
    private Event training;
    private Assignment assignment;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        service = new VolunteerService();
        ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "01000000000", "pass");
        training = new EventService().createEvent("Workshop", "Training", LocalDateTime.now().plusDays(30), "Hall");
        assignment = service.assign(ali, training, "Helper");
    }

    @Test
    void executeUndoAndRedoUpdateBothTotalsWithoutDoubleCounting() {
        invoker.setCommand(new LogHoursCommand(service, assignment, 4));

        invoker.executeCommand();
        assertHours(4);
        assertTrue(invoker.undoButtonWasPushed());
        assertHours(0);
        assertTrue(invoker.redoButtonWasPushed());
        assertHours(4);
    }

    @Test
    void hoursLoggedByOthersAreKeptEvenThoughTheCommandHoldsAnOldCopy() {
        Command command = new LogHoursCommand(service, assignment, 4);
        service.logHours(savedAssignment(), 2);

        command.execute();
        assertHours(6);

        service.logHours(savedAssignment(), 1);
        command.undo();
        assertHours(3);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, 24.5, Double.NaN})
    void invalidHoursFailAndAreNotRecorded(double hours) {
        invoker.setCommand(new LogHoursCommand(service, assignment, hours));

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertHours(0);
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void loggingOnARemovedAssignmentFailsAndLeavesTheVolunteerTotal() {
        service.unassign(assignment);
        invoker.setCommand(new LogHoursCommand(service, assignment, 4));

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertEquals(0, savedTotal());
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void hoursCanBeRedoneAfterTheAssignmentItselfWasUndoneAndRedone() {
        service.unassign(assignment);
        AssignVolunteerCommand assign = new AssignVolunteerCommand(service, ali, training, "Helper");
        invoker.setCommand(assign);
        invoker.executeCommand();
        invoker.setCommand(new LogHoursCommand(service, savedAssignment(), 4));
        invoker.executeCommand();

        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(invoker.redoButtonWasPushed());
        assertTrue(invoker.redoButtonWasPushed());

        assertHours(4);
    }

    private void assertHours(double expected) {
        assertEquals(expected, savedAssignment().getHoursWorked());
        assertEquals(expected, savedTotal());
    }

    private Assignment savedAssignment() {
        List<Assignment> saved = service.getAssignmentsByEvent(training);
        assertEquals(1, saved.size());
        return saved.get(0);
    }

    private double savedTotal() {
        return ((Volunteer) people.findById(ali.getId())).getTotalHours();
    }
}
