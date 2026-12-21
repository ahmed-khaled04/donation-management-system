package impacthub.notification.adapters;

import impacthub.notification.Message;
import impacthub.notification.NotificationStrategy;
import impacthub.people.Person;

/** Adapter: lets SmtpMailClient be used where a NotificationStrategy is expected. */
public class EmailAdapter implements NotificationStrategy {
    private final SmtpMailClient client;

    public EmailAdapter(SmtpMailClient client) {
        this.client = client;
    }

    @Override
    public boolean send(Person to, Message msg) {
        return client.sendMail(to.getEmail(), msg.getSubject(), msg.getBody());
    }
}
