package impacthub.dashboard;

import impacthub.View;
import impacthub.observer.ChangeEvent;
import impacthub.observer.Observer;
import impacthub.observer.Subject;
import impacthub.people.Person;
import impacthub.people.Session;
import impacthub.people.Role;
import impacthub.security.ProtectedViewProxy;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Decides what the dashboard shows and opens management windows only for staff and admins. */
public class DashboardController implements Observer {
    private final DashboardView view;
    private final Session session;
    private final ActivityLogService activityLog;
    private Person previousUser;

    public DashboardController(DashboardView view, Session session, ActivityLogService activityLog) {
        this.view = view;
        this.session = session;
        this.activityLog = activityLog;
        // logging in and out are tracked actions too, so this one subscription covers every change
        activityLog.registerObserver(this);
    }

    @Override
    public void update(Subject source, ChangeEvent change) {
        refresh();
    }

    public void refresh() {
        boolean loggedIn = session.isLoggedIn();
        Person user = session.getCurrentUser();
        if (user != previousUser) {
            // Windows opened by the previous state must not stay usable (for example after logging out).
            view.closeOtherWindows();
            previousUser = user;
        }
        view.showAccount(user);
        view.showActivity(loggedIn ? activityLog.getRecent() : List.of());
    }

    public void openService(Supplier<View> service) {
        new ProtectedViewProxy(() -> {
            view.showMessage("");
            return service.get();
        }, session, Set.of(Role.STAFF, Role.ADMIN), () -> view.showMessage(session.isLoggedIn()
                ? "Only staff and admins can open management services."
                : "Please log in or sign up first.")).show();
    }

    public void openAuth(Runnable openWindow) {
        if (session.isLoggedIn()) {
            view.showMessage("You are already logged in. Log out first to switch account.");
            return;
        }
        view.showMessage("");
        openWindow.run();
    }

    public void logout() {
        session.logout();
        view.showMessage("You have been logged out.");
    }
}
