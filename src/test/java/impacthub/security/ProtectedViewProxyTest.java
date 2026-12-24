package impacthub.security;

import impacthub.View;
import impacthub.notification.Channel;
import impacthub.people.*;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ProtectedViewProxyTest {
    private final Session session = new Session();
    private final AtomicInteger creations = new AtomicInteger();
    private final AtomicInteger denials = new AtomicInteger();
    private final CountingView real = new CountingView();

    private static class CountingView implements View {
        int shown;
        String message;
        public void show() { shown++; }
        public void showMessage(String msg) { message = msg; }
    }

    private ProtectedViewProxy proxy(Set<Role> allowed) {
        return new ProtectedViewProxy(() -> {
            creations.incrementAndGet();
            return real;
        }, session, allowed, denials::incrementAndGet);
    }

    @Test
    void loggedOutAndCommunityRolesNeverCreateTheWindow() {
        ProtectedViewProxy proxy = proxy(Set.of(Role.STAFF, Role.ADMIN));
        proxy.show();
        for (Person person : new Person[] {
                new Donor("Donor", "d@mail.com", "", Channel.EMAIL),
                new Volunteer("Volunteer", "v@mail.com", "", Channel.EMAIL),
                new Beneficiary("Beneficiary", "b@mail.com", "", Channel.EMAIL)}) {
            session.login(person);
            proxy.show();
        }
        assertEquals(4, denials.get());
        assertEquals(0, creations.get());
        assertEquals(0, real.shown);
    }

    @Test
    void staffAndAdminCanOpenAndRepeatedShowsReuseTheWindow() {
        ProtectedViewProxy proxy = proxy(Set.of(Role.STAFF, Role.ADMIN));
        assertEquals(0, creations.get());
        session.login(new Staff("Staff", "s@mail.com", "", Channel.EMAIL));
        proxy.show();
        proxy.show();
        session.login(new Admin("Admin", "a@mail.com", "", Channel.EMAIL));
        proxy.show();
        assertEquals(1, creations.get());
        assertEquals(3, real.shown);
        assertEquals(0, denials.get());
    }

    @Test
    void adminOnlyWindowRefusesStaff() {
        session.login(new Staff("Staff", "s@mail.com", "", Channel.EMAIL));
        ProtectedViewProxy proxy = proxy(Set.of(Role.ADMIN));
        proxy.show();
        assertEquals(1, denials.get());
        assertEquals(0, creations.get());
        session.login(new Admin("Admin", "a@mail.com", "", Channel.EMAIL));
        proxy.show();
        assertEquals(1, real.shown);
    }

    @Test
    void everyCallRechecksTheSessionEvenAfterTheRealViewExists() {
        ProtectedViewProxy proxy = proxy(Set.of(Role.STAFF));
        session.login(new Staff("Staff", "s@mail.com", "", Channel.EMAIL));
        proxy.showMessage("before opening");
        assertEquals(0, creations.get());
        proxy.show();
        proxy.showMessage("allowed");
        assertEquals("allowed", real.message);
        session.logout();
        proxy.show();
        proxy.showMessage("after logout");
        session.login(new Donor("Donor", "d@mail.com", "", Channel.EMAIL));
        proxy.show();
        proxy.showMessage("after switching account");
        assertEquals(1, real.shown);
        assertEquals("allowed", real.message);
        assertEquals(4, denials.get());
    }

    @Test
    void callerCannotChangeTheAllowedRolesAfterConstruction() {
        Set<Role> allowed = new HashSet<>(Set.of(Role.ADMIN));
        ProtectedViewProxy proxy = proxy(allowed);
        allowed.add(Role.DONOR);
        session.login(new Donor("Donor", "d@mail.com", "", Channel.EMAIL));
        proxy.show();
        assertEquals(0, creations.get());
        assertEquals(1, denials.get());
    }

    @Test
    void anEmptyAllowlistDeniesEvenAnAdmin() {
        session.login(new Admin("Admin", "a@mail.com", "", Channel.EMAIL));
        proxy(Set.of()).show();
        assertEquals(0, creations.get());
        assertEquals(1, denials.get());
    }
}
