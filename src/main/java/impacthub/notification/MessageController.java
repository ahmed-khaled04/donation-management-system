package impacthub.notification;

import impacthub.Validation;
import impacthub.notification.channels.SocialMediaStrategy;
import impacthub.observer.ChangeEvent;
import impacthub.observer.Observer;
import impacthub.observer.Subject;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Role;

import java.util.ArrayList;
import java.util.List;

/** Handles the Messages window's actions. */
public class MessageController implements Subject {
    private final List<Observer> observers = new ArrayList<>();
    private final MessageView view;
    private final NotificationService notificationService;
    private final SocialMediaStrategy socialMedia;
    private final PersonService personService;

    public MessageController(MessageView view, NotificationService notificationService,
                             SocialMediaStrategy socialMedia, PersonService personService) {
        this.view = view;
        this.notificationService = notificationService;
        this.socialMedia = socialMedia;
        this.personService = personService;
    }

    public void sendToPerson(int personId, String subject, String body) {
        Person p = personService.findById(personId);
        if (p == null) {
            view.showMessage("No person with id " + personId + ".");
            return;
        }
        send(List.of(p), p.getName(), subject, body);
    }

    /** Everyone in the group gets the message through their own preferred channel. */
    public void sendToGroup(Role role, String subject, String body) {
        List<Person> group = personService.searchByName("").stream().filter(p -> p.getRole() == role).toList();
        send(group, "every " + role.name().toLowerCase(), subject, body);
    }

    public void postPublicly(String subject, String body) {
        try {
            Message msg = createMessage(subject, body);
            socialMedia.post(msg);
            notifyObservers(new ChangeEvent("PUBLIC_POST", msg, "Posted \"" + msg.getSubject() + "\" on social media"));
            view.showMessage("Posted on social media.");
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    private void send(List<Person> people, String to, String subject, String body) {
        try {
            Message msg = createMessage(subject, body);
            long sent = people.stream().filter(p -> notificationService.sendNotification(p, msg)).count();
            if (sent > 0) {
                notifyObservers(new ChangeEvent("MESSAGE_SENT", msg, "Sent \"" + msg.getSubject() + "\" to " + to));
            }
            view.showMessage("Sent to " + sent + " person(s).");
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    private static Message createMessage(String subject, String body) {
        String cleanSubject = Validation.requireText(subject, "The subject");
        if (body.isBlank()) {
            throw new IllegalArgumentException("The message is required.");
        }
        return new Message(cleanSubject, body.trim());
    }

    @Override
    public void registerObserver(Observer o) {
        observers.add(o);
    }

    @Override
    public void removeObserver(Observer o) {
        observers.remove(o);
    }

    @Override
    public void notifyObservers(ChangeEvent change) {
        for (Observer o : observers) {
            o.update(this, change);
        }
    }
}
