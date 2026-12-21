package impacthub.notification;

import impacthub.notification.channels.SocialMediaStrategy;
import impacthub.people.Donor;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NotificationServiceTest {
    private final Message msg = new Message("s", "b");

    @Test
    void usesStrategyRegisteredForPreferredChannel() {
        List<String> log = new ArrayList<>();
        NotificationService service = new NotificationService();
        service.registerStrategy(Channel.EMAIL, (to, m) -> log.add("email") );
        service.registerStrategy(Channel.SMS, (to, m) -> log.add("sms"));

        assertTrue(service.sendNotification(new Donor("a", "a@mail.com", "0100", Channel.SMS), msg));
        assertEquals(List.of("sms"), log);
    }

    @Test
    void fallsBackToDefaultStrategy() {
        List<String> log = new ArrayList<>();
        NotificationService service = new NotificationService();
        service.setStrategy((to, m) -> log.add("default"));

        assertTrue(service.sendNotification(new Donor("a", "a@mail.com", "0100", Channel.SOCIAL), msg));
        assertEquals(List.of("default"), log);
    }

    @Test
    void returnsFalseWhenNoStrategyAvailable() {
        assertFalse(new NotificationService().sendNotification(new Donor("a", "a@mail.com", "0100", Channel.SOCIAL), msg));
    }

    @Test
    void returnsStrategyResult() {
        NotificationService service = new NotificationService();
        service.registerStrategy(Channel.EMAIL, (to, m) -> false);
        assertFalse(service.sendNotification(new Donor("a", "a@mail.com", "0100", Channel.EMAIL), msg));
    }

    @Test
    void messageKeepsFieldsAndSetsCreationTime() {
        assertEquals("s", msg.getSubject());
        assertEquals("b", msg.getBody());
        assertNotNull(msg.getCreatedAt());
    }

    private String printed(Runnable action) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(out));
        try {
            action.run();
        } finally {
            System.setOut(original);
        }
        return out.toString();
    }

    @Test
    void emailGoesThroughTheEmailAdapterByDefault() {
        NotificationService service = new NotificationService();
        String out = printed(() -> assertTrue(
                service.sendNotification(new Donor("a", "a@mail.com", "0100", Channel.EMAIL), msg)));
        assertTrue(out.contains("[SMTP to a@mail.com] s - b"));
    }

    @Test
    void smsGoesThroughTheSmsAdapterByDefault() {
        NotificationService service = new NotificationService();
        String out = printed(() -> assertTrue(
                service.sendNotification(new Donor("a", "a@mail.com", "0100", Channel.SMS), msg)));
        assertTrue(out.contains("[SMS GATEWAY to 0100] s - b"));
    }

    @Test
    void socialStillUsesSocialMediaStrategyNextToTheAdapters() {
        NotificationService service = new NotificationService();
        service.registerStrategy(Channel.SOCIAL, new SocialMediaStrategy());
        String out = printed(() -> {
            service.sendNotification(new Donor("Mona", "m@mail.com", "0101", Channel.SOCIAL), msg);
            service.sendNotification(new Donor("Omar", "o@mail.com", "0102", Channel.EMAIL), msg);
        });
        assertTrue(out.contains("[SOCIAL to @Mona] s - b"));
        assertTrue(out.contains("[SMTP to o@mail.com] s - b"));
    }
}
