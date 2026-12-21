package impacthub.observer;

import impacthub.TestDb;
import impacthub.donation.DonationService;
import impacthub.notification.Channel;
import impacthub.notification.NotificationService;
import impacthub.people.Donor;
import impacthub.people.PersonService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.*;

/** Observer and Adapter together: a recorded donation reaches the donor through the adapters. */
class DonationThankYouFlowTest {
    private DonationService donations;
    private Donor sara;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        PersonService people = new PersonService();
        donations = new DonationService();
        new ThankYouObserver(donations, new NotificationService());
        sara = (Donor) people.register("Donor", "Sara", "sara@mail.com", "01000000000", "pass");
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
    void recordedDonationSendsThankYouThroughTheEmailAdapter() {
        sara.setPreferredChannel(Channel.EMAIL);
        String out = printed(() -> donations.recordDonation("Online", sara, 100));
        assertTrue(out.contains("[SMTP to sara@mail.com] Thank you for your donation"));
    }

    @Test
    void recordedDonationSendsThankYouThroughTheSmsAdapter() {
        sara.setPreferredChannel(Channel.SMS);
        String out = printed(() -> donations.recordDonation("Online", sara, 100));
        assertTrue(out.contains("[SMS GATEWAY to 01000000000] Thank you for your donation"));
    }
}
