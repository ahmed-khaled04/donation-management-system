package impacthub.command;

import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.persistence.GenericDAO;

import java.time.LocalDateTime;

/** Changes an event date and remembers the date to restore on undo. */
public class ChangeEventDateCommand implements Command {
    private final EventService receiver;
    private final Event event;
    private final LocalDateTime newDate;
    private final GenericDAO<Event> events = new GenericDAO<>(Event.class);
    private LocalDateTime oldDate;

    public ChangeEventDateCommand(EventService receiver, Event event, LocalDateTime newDate) {
        this.receiver = receiver;
        this.event = event;
        this.newDate = newDate;
    }

    @Override
    public void execute() {
        Event current = loadEvent();
        LocalDateTime previousDate = current.getDate();
        receiver.changeDate(current, newDate);
        oldDate = previousDate;
    }

    @Override
    public void undo() {
        Event current = loadEvent();
        // someone else may have moved the event since, and undo must not throw their change away
        if (!current.getDate().equals(newDate)) {
            throw new IllegalStateException(event.getName() + " was moved again to " + current.getDate()
                    + ", so undoing would lose that change.");
        }
        receiver.changeDate(current, oldDate);
    }

    @Override
    public String getDescription() {
        return "Change the date of " + event.getName() + " to " + newDate;
    }

    // The DAO persists the entire event, so each change starts with the latest saved version.
    private Event loadEvent() {
        Event current = events.findById(event.getId());
        if (current == null) {
            throw new IllegalArgumentException("No event with id " + event.getId() + ".");
        }
        return current;
    }
}
