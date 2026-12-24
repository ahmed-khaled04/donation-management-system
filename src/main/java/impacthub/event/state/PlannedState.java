package impacthub.event.state;

import impacthub.event.Event;
import impacthub.event.EventStatus;
import impacthub.people.Person;

import java.time.LocalDateTime;

/** State pattern: the event has not started, so people can still join it and its date can still move. */
public class PlannedState implements EventState {
    private final Event event;

    public PlannedState(Event event) {
        this.event = event;
    }

    @Override
    public void register(Person p) {
        // someone who already has a place is not refused because the event filled up
        if (event.isFull() && !event.isRegistered(p)) {
            throw new IllegalArgumentException(event.getName() + " is full.");
        }
    }

    @Override
    public void sellTicket(Person p) {
        register(p); // a ticket also registers its holder, so the same rule applies
    }

    @Override
    public void changeDate(LocalDateTime newDate) {
        // allowed
    }

    @Override
    public void markAttendance(Person p) {
        throw new IllegalArgumentException(event.getName() + " has not started, so attendance cannot be marked yet.");
    }

    @Override
    public void start() {
        event.setState(event.getOngoingState());
    }

    @Override
    public void complete() {
        throw new IllegalArgumentException(event.getName() + " has not started, so it cannot be completed.");
    }

    @Override
    public void cancel() {
        event.setState(event.getCancelledState());
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.PLANNED;
    }
}
