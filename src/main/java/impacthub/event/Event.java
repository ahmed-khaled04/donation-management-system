package impacthub.event;

import impacthub.event.state.CancelledState;
import impacthub.event.state.CompletedState;
import impacthub.event.state.EventState;
import impacthub.event.state.OngoingState;
import impacthub.event.state.PlannedState;
import impacthub.people.Person;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * An event the organization runs, with its registered and attending people.
 * State pattern: this is the context. It asks its current state before every action, and the state
 * allows it, refuses it or moves the event to another state.
 */
public abstract class Event implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private final String name;
    private LocalDateTime date;
    private String venue;
    private EventStatus status = EventStatus.PLANNED;
    private final List<Person> attendees = new ArrayList<>();
    private final List<Person> attended = new ArrayList<>();

    // Only the status is saved. The states are created again when an event is loaded, see readObject().
    private transient EventState plannedState;
    private transient EventState ongoingState;
    private transient EventState completedState;
    private transient EventState cancelledState;
    private transient EventState state;

    protected Event(String name, LocalDateTime date, String venue) {
        this.name = name;
        this.date = date;
        this.venue = venue;
        createStates();
    }

    private void createStates() {
        plannedState = new PlannedState(this);
        ongoingState = new OngoingState(this);
        completedState = new CompletedState(this);
        cancelledState = new CancelledState(this);
        state = switch (status) {
            case PLANNED -> plannedState;
            case ONGOING -> ongoingState;
            case COMPLETED -> completedState;
            case CANCELLED -> cancelledState;
        };
    }

    /** Called by Java when a saved event is loaded: restores the state that matches the saved status. */
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        createStates();
    }

    public abstract String getType();

    /** Events have no limit on attendees unless their type sets one. */
    public boolean isFull() {
        return false;
    }

    public boolean isRegistered(Person p) {
        return contains(attendees, p);
    }

    public void register(Person p) {
        state.register(p);
        addAttendee(p);
    }

    /** A ticket holder is also registered for the event. */
    public void sellTicket(Person p) {
        state.sellTicket(p);
        addAttendee(p);
    }

    private void addAttendee(Person p) {
        if (!isRegistered(p)) {
            attendees.add(p);
        }
    }

    /** Only registered people can be marked as attended. */
    public void markAttendance(Person p) {
        state.markAttendance(p);
        if (isRegistered(p) && !contains(attended, p)) {
            attended.add(p);
        }
    }

    public void updateDate(LocalDateTime newDate) {
        state.changeDate(newDate);
        this.date = newDate;
    }

    public void updateVenue(String newVenue) {
        this.venue = newVenue;
    }

    public void start() {
        state.start();
    }

    public void complete() {
        state.complete();
    }

    public void cancel() {
        state.cancel();
    }

    /** Called by the states to move the event on. Everyone else uses start(), complete() and cancel(). */
    public void setState(EventState s) {
        this.state = s;
        this.status = s.getStatus();
    }

    public EventState getPlannedState() {
        return plannedState;
    }

    public EventState getOngoingState() {
        return ongoingState;
    }

    public EventState getCompletedState() {
        return completedState;
    }

    public EventState getCancelledState() {
        return cancelledState;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public String getVenue() {
        return venue;
    }

    public EventStatus getStatus() {
        return status;
    }

    public List<Person> getAttendees() {
        return attendees;
    }

    public List<Person> getAttended() {
        return attended;
    }

    // Saved people are compared by id; people not saved yet (id 0) by identity.
    private static boolean contains(List<Person> list, Person p) {
        return list.stream().anyMatch(x -> x == p || (p.getId() != 0 && x.getId() == p.getId()));
    }
}
