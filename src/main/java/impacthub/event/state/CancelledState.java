package impacthub.event.state;

import impacthub.event.Event;
import impacthub.event.EventStatus;
import impacthub.people.Person;

import java.time.LocalDateTime;

/** State pattern: the event was called off. This is a final state, so every action is refused. */
public class CancelledState implements EventState {
    private final Event event;

    public CancelledState(Event event) {
        this.event = event;
    }

    @Override
    public void register(Person p) {
        throw refused();
    }

    @Override
    public void sellTicket(Person p) {
        throw refused();
    }

    @Override
    public void changeDate(LocalDateTime newDate) {
        throw refused();
    }

    @Override
    public void markAttendance(Person p) {
        throw refused();
    }

    @Override
    public void start() {
        throw refused();
    }

    @Override
    public void complete() {
        throw refused();
    }

    @Override
    public void cancel() {
        throw refused();
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.CANCELLED;
    }

    private IllegalArgumentException refused() {
        return new IllegalArgumentException(event.getName() + " is already cancelled.");
    }
}
