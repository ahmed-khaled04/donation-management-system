package impacthub.notification.adapters;

/** Adaptee: a mail library with its own interface (simulated: printed to the console). */
public class SmtpMailClient {
    public boolean sendMail(String address, String subject, String body) {
        System.out.println("[SMTP to " + address + "] " + subject + " - " + body);
        return true;
    }
}
