package impacthub.admin;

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

    /** type null shows everyone. */
    public void loadUsers(String type) {
        view.showUsers(facade.listUsers(type));
    }

    public void deleteUser(int id) {
        view.showMessage(facade.deleteUser(id) ? "Deleted user #" + id + "." : "No user with id " + id + ".");
        loadOverview();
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
