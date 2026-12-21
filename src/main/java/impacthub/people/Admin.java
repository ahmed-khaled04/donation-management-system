package impacthub.people;

import impacthub.notification.Channel;

/** Runs the organization: the only role that can open the admin page. Stub for Tobgi (Phase 2: proxy + roles). */
public class Admin extends Person {
    private static final long serialVersionUID = 1L;

    public Admin(String name, String email, String phone, Channel preferredChannel) {
        super(name, email, phone, preferredChannel);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }
}
