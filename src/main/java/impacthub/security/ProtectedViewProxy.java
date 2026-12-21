package impacthub.security;

import impacthub.View;
import impacthub.people.Role;
import impacthub.people.Session;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Proxy pattern (protection + virtual proxy): stands in for a real window, opens it only for the allowed
 * roles and creates it only the first time it is allowed. Stub for Tobgi (Phase 2: proxy + roles).
 */
public class ProtectedViewProxy implements View {
    private final Supplier<View> creator;
    private final Session session;
    private final Set<Role> allowed;
    private final Runnable onDenied;
    private View realView;

    /** onDenied runs instead of opening the window, for example to show a message on the dashboard. */
    public ProtectedViewProxy(Supplier<View> creator, Session session, Set<Role> allowed, Runnable onDenied) {
        this.creator = creator;
        this.session = session;
        this.allowed = Set.copyOf(allowed);
        this.onDenied = onDenied;
    }

    @Override
    public void show() {
        if (!canOpen()) {
            onDenied.run();
            return;
        }
        if (realView == null) {
            realView = creator.get();
        }
        realView.show();
    }

    @Override
    public void showMessage(String msg) {
        if (realView != null) {
            realView.showMessage(msg);
        }
    }

    private boolean canOpen() {
        return allowed.stream().anyMatch(session::hasRole);
    }
}
