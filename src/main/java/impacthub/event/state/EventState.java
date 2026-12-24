package impacthub.event.state;

import impacthub.event.EventStatus;
import impacthub.people.Person;

import java.time.LocalDateTime;

/**
 * State pattern: what an event allows at one point of its life, with one method per action.
 * Each state either allows the action or refuses it with an IllegalArgumentException that has a message
 * for the user. start(), complete() and cancel() also move the event to its next state.
 */
public interface EventState {
    void register(Person p);

    void sellTicket(Person p);

    void changeDate(LocalDateTime newDate);

    void markAttendance(Person p);

    void start();

    void complete();

    void cancel();

    EventStatus getStatus();
}
