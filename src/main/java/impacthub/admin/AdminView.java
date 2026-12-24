package impacthub.admin;

import impacthub.View;
import impacthub.beneficiary.Resource;
import impacthub.command.Command;
import impacthub.people.Person;
import impacthub.people.Role;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.Year;
import java.util.List;
import java.util.Map;

/** Admin page: an overview of every module, user management and reports, one tab each. */
public class AdminView implements View {
    private final AdminController controller;

    // created in show(), so the view can be built (and tested) without starting JavaFX
    private Label message;
    private TextArea overview;
    private ListView<String> users;
    private TextArea report;
    private ListView<String> history;

    public AdminView(ImpactHubFacade facade) {
        controller = new AdminController(this, facade);
    }

    @Override
    public void show() {
        message = new Label();
        message.setStyle("-fx-text-fill: #b00020;");

        TabPane tabs = new TabPane(overviewTab(), usersTab(), reportsTab(), historyTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox root = new VBox(8, tabs, message);
        root.setStyle("-fx-padding: 10;");

        controller.loadOverview();
        controller.loadUsers(null);

        Stage stage = new Stage();
        stage.setTitle("Admin");
        stage.setScene(new Scene(root, 640, 520));
        stage.show();
    }

    private Tab overviewTab() {
        overview = new TextArea();
        overview.setEditable(false);
        overview.setPrefRowCount(16);
        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> controller.loadOverview());
        TextField eventId = new TextField();
        eventId.setPromptText("event id");
        Button close = new Button("Close event");
        close.setOnAction(e -> {
            try {
                controller.closeEvent(Integer.parseInt(eventId.getText().trim()));
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the event id.");
            }
        });
        Label hint = new Label("A past event is completed, a future one is cancelled.");
        return new Tab("Overview", new VBox(8, refresh, overview, new HBox(8, eventId, close), hint));
    }

    private Tab usersTab() {
        // the empty first entry means every role
        ComboBox<Role> role = new ComboBox<>();
        role.getItems().add(null);
        role.getItems().addAll(Role.values());
        role.setPromptText("All roles");
        role.setOnAction(e -> controller.loadUsers(role.getValue()));

        users = new ListView<>();
        users.setPlaceholder(new Label("No users."));
        TextField userId = new TextField();
        userId.setPromptText("user id");
        Button delete = new Button("Delete user");
        delete.setOnAction(e -> {
            try {
                controller.deleteUser(Integer.parseInt(userId.getText().trim()));
                controller.loadUsers(role.getValue());
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the user id.");
            }
        });

        TextField name = new TextField();
        name.setPromptText("name");
        TextField email = new TextField();
        email.setPromptText("e-mail");
        TextField phone = new TextField();
        phone.setPromptText("phone");
        PasswordField password = new PasswordField();
        password.setPromptText("password");
        Button createStaff = new Button("Create staff account");
        createStaff.setOnAction(e -> {
            controller.createStaff(name.getText(), email.getText(), phone.getText(), password.getText());
            password.clear();
            controller.loadUsers(role.getValue());
        });
        return new Tab("Users", new VBox(8, new HBox(8, new Label("Show"), role), users, new HBox(8, userId, delete),
                new Label("New staff account"), new HBox(8, name, email), new HBox(8, phone, password, createStaff)));
    }

    private Tab reportsTab() {
        ComboBox<String> kind = new ComboBox<>();
        kind.getItems().addAll("TAX", "HOURS", "ATTENDANCE", "IMPACT");
        kind.setValue("TAX");
        TextField targetId = new TextField();
        targetId.setPromptText("donor id");
        TextField year = new TextField(String.valueOf(Year.now().getValue()));
        kind.setOnAction(e -> {
            targetId.setPromptText(switch (kind.getValue()) {
                case "HOURS" -> "volunteer id";
                case "ATTENDANCE" -> "event id";
                case "IMPACT" -> "resource category id";
                default -> "donor id";
            });
            year.setDisable(!"TAX".equals(kind.getValue())); // only the tax statement covers one year
        });
        Button generate = new Button("Generate");
        generate.setOnAction(e -> {
            try {
                controller.generateReport(kind.getValue(), Integer.parseInt(targetId.getText().trim()),
                        year.isDisabled() ? 0 : Integer.parseInt(year.getText().trim()));
            } catch (NumberFormatException ex) {
                showMessage("Please enter numbers for the id and the year.");
            }
        });
        report = new TextArea();
        report.setEditable(false);
        return new Tab("Reports", new VBox(8, new HBox(8, kind, targetId, year, generate), report));
    }

    private Tab historyTab() {
        history = new ListView<>();
        history.setPlaceholder(new Label("Nothing to undo."));
        Button undo = new Button("Undo");
        undo.setOnAction(e -> controller.undoLast());
        Button redo = new Button("Redo");
        redo.setOnAction(e -> controller.redoLast());
        return new Tab("History", new VBox(8, new HBox(8, undo, redo), history));
    }

    @Override
    public void showMessage(String msg) {
        message.setText(msg);
    }

    public void showOverview(AdminOverview o) {
        StringBuilder text = new StringBuilder()
                .append("Money raised: ").append(o.getTotalRaised()).append(" EGP from ")
                .append(o.getDonationCount()).append(" donation(s)\n")
                .append("Upcoming events: ").append(o.getUpcomingEvents()).append('\n')
                .append("Volunteer hours: ").append(o.getVolunteerHours()).append("\n\nUsers\n");
        for (Map.Entry<Role, Integer> entry : o.getUsersByRole().entrySet()) {
            text.append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
        text.append("\nLow stock (under ").append(ImpactHubFacade.LOW_STOCK_LIMIT).append(" units)\n");
        if (o.getLowStock().isEmpty()) {
            text.append("  none\n");
        }
        for (Resource r : o.getLowStock()) {
            text.append("  ").append(r.getName()).append(": ").append(r.getStockQuantity()).append(' ')
                    .append(r.getUnit()).append('\n');
        }
        overview.setText(text.toString());
    }

    public void showUsers(List<Person> list) {
        users.getItems().setAll(list.stream()
                .map(p -> "#" + p.getId() + "  " + p.getName() + "  |  " + p.getRole()
                        + "  |  " + p.getEmail())
                .toList());
    }

    /** Most recent first. */
    public void showHistory(List<Command> list) {
        history.getItems().setAll(list.stream().map(Command::getDescription).toList());
    }

    public void showReport(String text) {
        report.setText(text);
    }
}
