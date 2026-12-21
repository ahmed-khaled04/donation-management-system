package impacthub.notification.adapters;

import impacthub.notification.Message;
import impacthub.notification.NotificationStrategy;
import impacthub.people.Person;

/** Adapter: lets SmsGatewayClient be used where a NotificationStrategy is expected. */
public class SmsAdapter implements NotificationStrategy {
    private final SmsGatewayClient client;

    public SmsAdapter(SmsGatewayClient client) {
        this.client = client;
    }

    @Override
    public boolean send(Person to, Message msg) {
        return client.sendText(to.getPhone(), msg.getSubject() + " - " + msg.getBody());
    }
}
