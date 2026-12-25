package impacthub.observer;

import impacthub.notification.Message;
import impacthub.notification.NotificationService;
import impacthub.volunteer.Assignment;

import java.time.format.DateTimeFormatter;

/** Tells a volunteer when they are assigned to an event or taken off it. */
public class VolunteerNotificationObserver implements Observer {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Subject subject;
    private final NotificationService notificationService;

    public VolunteerNotificationObserver(Subject subject, NotificationService notificationService) {
        this.subject = subject;
        this.notificationService = notificationService;
        subject.registerObserver(this);
    }

    @Override
    public void update(Subject source, ChangeEvent change) {
        boolean assigned = "VOLUNTEER_ASSIGNED".equals(change.getType());
        if (!assigned && !"VOLUNTEER_UNASSIGNED".equals(change.getType())) {
            return;
        }
        Assignment a = (Assignment) change.getPayload();
        String event = a.getEvent().getName();
        Message msg = new Message("Volunteering at " + event, "Dear " + a.getVolunteer().getName() + ", " + (assigned
                ? "you are assigned as " + a.getRole() + " at " + event + " on " + a.getEvent().getDate().format(DATE) + "."
                : "you are no longer assigned to " + event + "."));
        notificationService.sendNotification(a.getVolunteer(), msg);
    }
}
