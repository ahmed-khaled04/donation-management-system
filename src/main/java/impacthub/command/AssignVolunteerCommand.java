package impacthub.command;

import impacthub.event.Event;
import impacthub.people.Person;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.Assignment;
import impacthub.volunteer.VolunteerService;

/** Assigns a volunteer to an event and remembers the assignment to remove on undo. */
public class AssignVolunteerCommand implements Command {
    private final VolunteerService receiver;
    private final Volunteer volunteer;
    private final Event event;
    private final String role;
    private final GenericDAO<Person> people = new GenericDAO<>(Person.class);
    private final GenericDAO<Event> events = new GenericDAO<>(Event.class);
    private Assignment assignment;

    public AssignVolunteerCommand(VolunteerService receiver, Volunteer volunteer, Event event, String role) {
        this.receiver = receiver;
        this.volunteer = volunteer;
        this.event = event;
        this.role = role;
    }

    @Override
    public void execute() {
        assignment = receiver.assign(loadVolunteer(), loadEvent(), role);
    }

    @Override
    public void undo() {
        receiver.unassign(assignment);
    }

    @Override
    public String getDescription() {
        return "Assign " + volunteer.getName() + " as " + role + " at " + event.getName();
    }

    // The assignment stores copies of both, so each execution starts with the latest saved versions.
    private Volunteer loadVolunteer() {
        if (!(people.findById(volunteer.getId()) instanceof Volunteer current)) {
            throw new IllegalArgumentException(volunteer.getName() + " no longer exists, so they cannot be assigned.");
        }
        return current;
    }

    private Event loadEvent() {
        Event current = events.findById(event.getId());
        if (current == null) {
            throw new IllegalArgumentException("No event with id " + event.getId() + ".");
        }
        return current;
    }
}
