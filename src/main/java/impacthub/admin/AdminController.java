package impacthub.admin;

import impacthub.people.Person;
import impacthub.people.Role;

/** Handles the admin page's actions. It is the facade's client: it only talks to ImpactHubFacade. */
public class AdminController {
    private final AdminView view;
    private final ImpactHubFacade facade;

    public AdminController(AdminView view, ImpactHubFacade facade) {
        this.view = view;
        this.facade = facade;
    }

    public void loadOverview() {
        view.showOverview(facade.getOverview());
    }

    /** role null shows everyone. */
    public void loadUsers(Role role) {
        view.showUsers(facade.listUsers(role));
    }

    public void createStaff(String name, String email, String phone, String password) {
        try {
            Person staff = facade.createStaffAccount(name, email, phone, password);
            view.showMessage("Created staff account #" + staff.getId() + " for " + staff.getName() + ".");
            loadOverview();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void deleteUser(int id) {
        try {
            view.showMessage(facade.deleteUser(id) ? "Deleted user #" + id + "." : "No user with id " + id + ".");
            loadOverview();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void closeEvent(int eventId) {
        try {
            view.showMessage(facade.closeEvent(eventId));
            loadOverview();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void generateReport(String kind, int targetId, int year) {
        try {
            view.showReport(facade.generateReport(kind, targetId, year));
            view.showMessage("");
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }
}
