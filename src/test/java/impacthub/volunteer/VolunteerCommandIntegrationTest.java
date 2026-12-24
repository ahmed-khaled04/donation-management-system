package impacthub.volunteer;

import impacthub.TestDb;
import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.people.PersonService;
import impacthub.people.Volunteer;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The Volunteers window's actions through the real controller, commands and macro command. */
class VolunteerCommandIntegrationTest {
    private static class CapturingView extends VolunteerView {
        final List<String> messages = new ArrayList<>();
        List<Assignment> shown = List.of();

        CapturingView(VolunteerService volunteers, PersonService people) {
            super(volunteers, people);
        }

        @Override
        public void showMessage(String msg) {
            messages.add(msg);
        }

        @Override
        public void showAssignments(List<Assignment> list) {
            shown = list;
        }

        boolean said(String start) {
            return messages.stream().anyMatch(m -> m.startsWith(start));
        }
    }

    /** A service whose rollback can be made to fail, which a real database cannot do on demand. */
    private static class FailingUnassignService extends VolunteerService {
        boolean failing;

        @Override
        public void unassign(Assignment a) {
            if (failing) {
                throw new IllegalStateException("The database is busy.");
            }
            super.unassign(a);
        }
    }

    private PersonService people;
    private FailingUnassignService service;
    private CapturingView view;
    private VolunteerController controller;
    private Volunteer ali;
    private Volunteer mona;
    private Event training;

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
        people = new PersonService();
        service = new FailingUnassignService();
        view = new CapturingView(service, people);
        controller = new VolunteerController(view, service, people);
        ali = (Volunteer) people.register("Volunteer", "Ali", "ali@mail.com", "01000000000", "pass");
        mona = (Volunteer) people.register("Volunteer", "Mona", "mona@mail.com", "01000000000", "pass");
        training = new EventService().createEvent("Workshop", "Training", LocalDateTime.now().plusDays(30), "Hall");
    }

    @Test
    void assigningAndLoggingHoursCanBeUndoneAndRedone() {
        controller.assign(ali.getId(), training.getId(), "Helper");
        controller.logHours(saved().get(0).getId(), 4);
        assertEquals(4, view.shown.get(0).getHoursWorked());

        controller.undo();
        controller.undo();
        assertTrue(saved().isEmpty());
        assertTrue(view.shown.isEmpty());

        controller.redo();
        controller.redo();
        assertEquals(4, saved().get(0).getHoursWorked());
        assertEquals(4, savedTotal(ali));
    }

    @Test
    void aFailedActionIsNotAddedToTheHistory() {
        controller.assign(ali.getId(), training.getId(), "Helper");
        controller.assign(ali.getId(), training.getId(), "Driver");
        assertTrue(view.said("Ali is already assigned"));

        controller.undo();
        assertTrue(saved().isEmpty());
        controller.undo();
        assertTrue(view.said("Nothing to undo."));
    }

    @Test
    void hoursOfADeletedVolunteerCanBeSkippedToUndoOlderActions() {
        controller.assign(mona.getId(), training.getId(), "Helper");
        controller.assign(ali.getId(), training.getId(), "Helper");
        controller.logHours(saved().get(1).getId(), 2);
        people.delete(ali.getId());
        controller.undo();
        assertTrue(view.said("Cannot undo: "));

        controller.skipUndo(); // the hours
        controller.skipUndo(); // Ali's assignment, which still has those hours
        controller.undo();

        assertEquals(List.of(ali.getId()), saved().stream().map(a -> a.getVolunteer().getId()).toList());
    }

    @Test
    void aTeamIsAssignedUndoneAndRedoneAsOneAction() {
        controller.assignTeam(List.of(ali.getId(), mona.getId()), training.getId(), "Helper");
        assertEquals(2, view.shown.size());

        controller.undo();
        assertTrue(saved().isEmpty());
        controller.redo();
        assertEquals(2, saved().size());
    }

    @Test
    void aTeamWithAConflictAssignsNobody() {
        service.assign(mona, training, "Driver");

        controller.assignTeam(List.of(ali.getId(), mona.getId()), training.getId(), "Helper");

        assertTrue(view.said("Team assignment failed and was rolled back"));
        assertFalse(view.said("Assigned a team"));
        assertEquals(1, saved().size());
        controller.undo();
        assertTrue(view.said("Nothing to undo."));
    }

    @Test
    void anUnknownVolunteerInTheTeamAssignsNobody() {
        controller.assignTeam(List.of(ali.getId(), 999), training.getId(), "Helper");

        assertTrue(view.said("No volunteer with id 999."));
        assertTrue(saved().isEmpty());
    }

    @Test
    void aFailedRollbackBlocksChangesUntilUndoFinishesIt() {
        service.assign(mona, training, "Driver");
        service.failing = true;
        controller.assignTeam(List.of(ali.getId(), mona.getId()), training.getId(), "Helper");
        assertTrue(view.messages.stream().anyMatch(m -> m.contains("could not be rolled back")));
        assertEquals(2, saved().size(), "Ali is still assigned");

        controller.logHours(saved().get(0).getId(), 1);
        controller.redo();
        controller.skipUndo();
        assertEquals(0, savedTotal(mona));
        assertTrue(view.said("A team change is only partly applied."));

        controller.undo();
        assertTrue(view.said("Undo stopped part way"));
        service.failing = false;
        controller.undo();

        assertEquals(List.of(mona.getId()), saved().stream().map(a -> a.getVolunteer().getId()).toList());
        controller.assign(ali.getId(), training.getId(), "Helper");
        assertEquals(2, saved().size(), "changes are allowed again");
    }

    @Test
    void aTeamUndoThatStopsPartWayCanBeFinishedLater() {
        controller.assignTeam(List.of(ali.getId(), mona.getId()), training.getId(), "Helper");
        Assignment alis = saved().get(0);
        service.logHours(alis, 2); // logged from somewhere else, so Ali cannot be unassigned

        controller.undo();
        assertTrue(view.said("Undo stopped part way"));
        assertEquals(1, view.shown.size());
        controller.assign(mona.getId(), training.getId(), "Driver");
        assertEquals(1, saved().size());

        service.removeHours(alis, 2);
        controller.undo();
        assertTrue(saved().isEmpty());
        controller.redo();
        assertEquals(2, saved().size());
    }

    private List<Assignment> saved() {
        return service.getAssignmentsByEvent(training);
    }

    private double savedTotal(Volunteer v) {
        return ((Volunteer) people.findById(v.getId())).getTotalHours();
    }
}
