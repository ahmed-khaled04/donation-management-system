package impacthub.security;

import impacthub.View;
import impacthub.people.Role;
import impacthub.people.Session;

import java.util.Set;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Proxy pattern (protection + virtual proxy): stands in for a real window, opens it only for the allowed
 * roles and creates it only the first time it is allowed.
 */
public class ProtectedViewProxy implements View {
    private final Supplier<View> creator;
    private final Session session;
    private final Set<Role> allowed;
    private final Runnable onDenied;
    private View realView;

    /** onDenied runs instead of opening the window, for example to show a message on the dashboard. */
    public ProtectedViewProxy(Supplier<View> creator, Session session, Set<Role> allowed, Runnable onDenied) {
        this.creator = Objects.requireNonNull(creator, "creator");
        this.session = Objects.requireNonNull(session, "session");
        this.allowed = Set.copyOf(allowed);
        this.onDenied = Objects.requireNonNull(onDenied, "onDenied");
    }

    @Override
    public void show() {
        if (!canOpen()) {
            onDenied.run();
            return;
        }
        if (realView == null) {
            realView = Objects.requireNonNull(creator.get(), "creator returned no view");
        }
        realView.show();
    }

    @Override
    public void showMessage(String msg) {
        if (!canOpen()) {
            onDenied.run();
            return;
        }
        if (realView != null) {
            realView.showMessage(msg);
        }
    }

    private boolean canOpen() {
        return allowed.stream().anyMatch(session::hasRole);
    }
}
