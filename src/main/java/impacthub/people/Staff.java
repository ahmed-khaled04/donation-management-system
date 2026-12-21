package impacthub.people;

import impacthub.notification.Channel;

/** An employee of the organization, created by an admin. Stub for Tobgi (Phase 2: proxy + roles). */
public class Staff extends Person {
    private static final long serialVersionUID = 1L;

    private String position = "";

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public Staff(String name, String email, String phone, Channel preferredChannel) {
        super(name, email, phone, preferredChannel);
    }

    @Override
    public Role getRole() {
        return Role.STAFF;
    }
}
