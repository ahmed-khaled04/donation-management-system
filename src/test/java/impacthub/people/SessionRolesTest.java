package impacthub.people;

import impacthub.notification.Channel;
import impacthub.observer.ChangeEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SessionRolesTest {
    @Test
    void eachPersonHasExactlyTheirOwnRole() {
        Session session = new Session();
        for (Role role : Role.values()) assertFalse(session.hasRole(role));
        Map<Role, Person> people = Map.of(
                Role.ADMIN, new Admin("Admin", "a@mail.com", "", Channel.EMAIL),
                Role.STAFF, new Staff("Staff", "s@mail.com", "", Channel.EMAIL),
                Role.DONOR, new Donor("Donor", "d@mail.com", "", Channel.EMAIL),
                Role.VOLUNTEER, new Volunteer("Volunteer", "v@mail.com", "", Channel.EMAIL),
                Role.BENEFICIARY, new Beneficiary("Beneficiary", "b@mail.com", "", Channel.EMAIL));
        people.forEach((expected, person) -> {
            assertEquals(expected, person.getRole());
            session.login(person);
            for (Role role : Role.values()) assertEquals(role == expected, session.hasRole(role));
            assertFalse(session.hasRole(null));
        });
        session.logout();
        assertNull(session.getCurrentUser());
        for (Role role : Role.values()) assertFalse(session.hasRole(role));
    }

    @Test
    void aNullLoginIsRejectedWithoutChangingTheAccountOrNotifyingObservers() {
        Session session = new Session();
        Staff staff = new Staff("Staff", "s@mail.com", "", Channel.EMAIL);
        session.login(staff);
        List<ChangeEvent> changes = new ArrayList<>();
        session.registerObserver((source, change) -> changes.add(change));
        assertThrows(NullPointerException.class, () -> session.login(null));
        assertSame(staff, session.getCurrentUser());
        assertTrue(changes.isEmpty());
    }
}
