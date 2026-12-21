package impacthub.admin;

import impacthub.command.CommandInvoker;
import impacthub.people.Role;

/** Handles the admin page's actions. It is the facade's client: it only talks to ImpactHubFacade. */
public class AdminController {
    private final AdminView view;
    private final ImpactHubFacade facade;
    private final CommandInvoker invoker = new CommandInvoker();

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
        CreateStaffCommand command = new CreateStaffCommand(facade, name, email, phone, password);
        invoker.setCommand(command);
        try {
            invoker.executeCommand();
            view.showMessage("Created staff account #" + command.getStaff().getId() + " for "
                    + command.getStaff().getName() + ".");
            refreshAfterChange();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void undoLast() {
        view.showMessage(invoker.undoButtonWasPushed() ? "Undone." : "Nothing to undo.");
        refreshAfterChange();
    }

    public void redoLast() {
        try {
            view.showMessage(invoker.redoButtonWasPushed() ? "Redone." : "Nothing to redo.");
        } catch (IllegalArgumentException e) {
            // for example the e-mail was taken by someone else in the meantime
            view.showMessage("Cannot redo: " + e.getMessage());
        }
        refreshAfterChange();
    }

    private void refreshAfterChange() {
        loadOverview();
        view.showHistory(invoker.getHistory());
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
