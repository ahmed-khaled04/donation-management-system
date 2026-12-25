package impacthub.observer;

import impacthub.event.Event;
import impacthub.notification.Message;
import impacthub.notification.NotificationService;
import impacthub.people.Person;

import java.time.format.DateTimeFormatter;

public class AttendeeNotificationObserver implements Observer {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Subject subject;
    private final NotificationService notificationService;

    public AttendeeNotificationObserver(Subject subject, NotificationService notificationService) {
        this.subject = subject;
        this.notificationService = notificationService;
        subject.registerObserver(this);
    }

    @Override
    public void update(Subject source, ChangeEvent change) {
        String body;
        switch (change.getType()) {
            case "EVENT_DATE_CHANGED" -> body = "has moved to a new date: ";
            case "EVENT_VENUE_CHANGED" -> body = "has moved to a new venue: ";
            case "EVENT_REMINDER" -> body = "is coming up on ";
            default -> {
                return;
            }
        }
        Event event = (Event) change.getPayload();
        String detail = change.getType().equals("EVENT_VENUE_CHANGED")
                ? event.getVenue() : event.getDate().format(DATE);
        Message msg = new Message("Update: " + event.getName(),
                "The event " + event.getName() + " " + body + detail + ".");
        for (Person attendee : event.getAttendees()) {
            notificationService.sendNotification(attendee, msg);
        }
    }
}
