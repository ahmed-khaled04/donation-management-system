package impacthub.event.state;

import impacthub.event.Event;
import impacthub.event.EventStatus;
import impacthub.people.Person;

import java.time.LocalDateTime;

/** State pattern: the event is running, so attendance can be marked but nobody new can join. */
public class OngoingState implements EventState {
    private final Event event;

    public OngoingState(Event event) {
        this.event = event;
    }

    @Override
    public void register(Person p) {
        throw refused("registration is closed");
    }

    @Override
    public void sellTicket(Person p) {
        throw refused("tickets are no longer sold");
    }

    @Override
    public void changeDate(LocalDateTime newDate) {
        throw refused("its date cannot change");
    }

    @Override
    public void markAttendance(Person p) {
        // allowed
    }

    @Override
    public void start() {
        throw new IllegalArgumentException(event.getName() + " has already started.");
    }

    @Override
    public void complete() {
        event.setState(event.getCompletedState());
    }

    @Override
    public void cancel() {
        event.setState(event.getCancelledState());
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.ONGOING;
    }

    private IllegalArgumentException refused(String reason) {
        return new IllegalArgumentException(event.getName() + " has already started, so " + reason + ".");
    }
}
