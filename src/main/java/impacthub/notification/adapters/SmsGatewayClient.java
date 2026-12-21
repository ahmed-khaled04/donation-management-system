package impacthub.notification.adapters;

/** Adaptee: an SMS gateway with its own interface (simulated: printed to the console). */
public class SmsGatewayClient {
    public boolean sendText(String phone, String text) {
        System.out.println("[SMS GATEWAY to " + phone + "] " + text);
        return true;
    }
}
