package impacthub.notification.adapters;

import impacthub.notification.Channel;
import impacthub.notification.Message;
import impacthub.people.Donor;
import impacthub.people.Person;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdaptersTest {
    private final Person sara = new Donor("Sara", "sara@mail.com", "0100", Channel.EMAIL);
    private final Message msg = new Message("Hello", "Thanks for your help");

    @Test
    void emailAdapterTranslatesSendIntoSendMail() {
        List<String> calls = new ArrayList<>();
        SmtpMailClient client = new SmtpMailClient() {
            @Override
            public boolean sendMail(String address, String subject, String body) {
                calls.add(address + "|" + subject + "|" + body);
                return true;
            }
        };

        assertTrue(new EmailAdapter(client).send(sara, msg));
        assertEquals(List.of("sara@mail.com|Hello|Thanks for your help"), calls);
    }

    @Test
    void smsAdapterTranslatesSendIntoSendText() {
        List<String> calls = new ArrayList<>();
        SmsGatewayClient client = new SmsGatewayClient() {
            @Override
            public boolean sendText(String phone, String text) {
                calls.add(phone + "|" + text);
                return true;
            }
        };

        assertTrue(new SmsAdapter(client).send(sara, msg));
        assertEquals(List.of("0100|Hello - Thanks for your help"), calls);
    }

    @Test
    void adaptersReturnTheClientResult() {
        SmtpMailClient failingMail = new SmtpMailClient() {
            @Override
            public boolean sendMail(String address, String subject, String body) {
                return false;
            }
        };
        SmsGatewayClient failingSms = new SmsGatewayClient() {
            @Override
            public boolean sendText(String phone, String text) {
                return false;
            }
        };

        assertFalse(new EmailAdapter(failingMail).send(sara, msg));
        assertFalse(new SmsAdapter(failingSms).send(sara, msg));
    }

    @Test
    void emailAdapterPassesAnEmptyAddressThroughUnchanged() {
        List<String> addresses = new ArrayList<>();
        SmtpMailClient client = new SmtpMailClient() {
            @Override
            public boolean sendMail(String address, String subject, String body) {
                addresses.add(address);
                return true;
            }
        };
        Person noEmail = new Donor("Omar", "", "0100", Channel.EMAIL);

        assertTrue(new EmailAdapter(client).send(noEmail, msg));
        assertEquals(List.of(""), addresses);
    }

    @Test
    void smsAdapterPassesAnEmptyPhoneThroughUnchanged() {
        List<String> phones = new ArrayList<>();
        SmsGatewayClient client = new SmsGatewayClient() {
            @Override
            public boolean sendText(String phone, String text) {
                phones.add(phone);
                return true;
            }
        };
        Person noPhone = new Donor("Omar", "omar@mail.com", "", Channel.SMS);

        assertTrue(new SmsAdapter(client).send(noPhone, msg));
        assertEquals(List.of(""), phones);
    }
}
