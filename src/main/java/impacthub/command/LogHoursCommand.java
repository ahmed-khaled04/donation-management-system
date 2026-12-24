package impacthub.command;

import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;

/** Logs hours on an assignment and removes the same hours on undo. */
public class LogHoursCommand implements Command {
    private final VolunteerService receiver;
    private final Assignment assignment;
    private final double hours;

    public LogHoursCommand(VolunteerService receiver, Assignment assignment, double hours) {
        this.receiver = receiver;
        this.assignment = assignment;
        this.hours = hours;
    }

    @Override
    public void execute() {
        receiver.logHours(loadAssignment(), hours);
    }

    @Override
    public void undo() {
        receiver.removeHours(loadAssignment(), hours);
    }

    @Override
    public String getDescription() {
        return "Log " + hours + " h for " + assignment.getVolunteer().getName()
                + " at " + assignment.getEvent().getName();
    }

    /**
     * Returns the saved assignment, so hours are never added to an old copy. It is matched by volunteer
     * and event because undoing and redoing an assignment saves it again under a new id.
     */
    private Assignment loadAssignment() {
        return receiver.getAssignmentsByEvent(assignment.getEvent()).stream()
                .filter(a -> a.getVolunteer().getId() == assignment.getVolunteer().getId())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(assignment.getVolunteer().getName()
                        + " is no longer assigned to " + assignment.getEvent().getName() + "."));
    }
}
