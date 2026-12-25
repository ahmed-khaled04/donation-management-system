package impacthub.people;

import impacthub.View;
import impacthub.beneficiary.Need;
import impacthub.lookup.ResourceCategory;
import impacthub.notification.Channel;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * People window. Logged out it only offers logging in and signing up; logged in it offers search, edit and delete.
 * The dashboard closes it whenever someone logs in or out, so it never shows the wrong one.
 */
public class PersonView implements View {
    private final PersonController controller;
    private final VBox form = new VBox(6);
    private final TextArea output = new TextArea();

    public PersonView(PersonService personService, Session session) {
        controller = new PersonController(this, personService, session);
    }

    @Override
    public void show() {
        output.setEditable(false);
        output.setPrefRowCount(6);
        boolean loggedIn = controller.isLoggedIn();
        VBox root = loggedIn ? peopleScreen() : accountScreen();
        root.setStyle("-fx-padding: 10;");

        Stage stage = new Stage();
        stage.setTitle(loggedIn ? "People" : "Log in / Sign up");
        stage.setScene(new Scene(root, 640, loggedIn ? 620 : 460));
        stage.show();
    }

    @Override
    public void showMessage(String msg) {
        output.appendText(msg + "\n");
    }

    public void showLoginForm() {
        TextField email = new TextField();
        email.setPromptText("email");
        PasswordField password = new PasswordField();
        password.setPromptText("password");
        Button go = new Button("Log in");
        go.setOnAction(e -> controller.login(email.getText(), password.getText()));
        form.getChildren().setAll(new Label("Log in"), email, password, go);
    }

    public void showSignupForm() {
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("Donor", "Volunteer", "Beneficiary");
        type.setValue("Donor");
        TextField name = new TextField();
        name.setPromptText("name");
        TextField email = new TextField();
        email.setPromptText("email");
        TextField phone = new TextField();
        phone.setPromptText("phone (optional)");
        PasswordField password = new PasswordField();
        password.setPromptText("password (at least 4 characters)");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("confirm password");
        Button go = new Button("Sign up");
        go.setOnAction(e -> {
            if (password.getText().equals(confirm.getText())) {
                controller.signup(type.getValue(), name.getText(), email.getText(), phone.getText(), password.getText());
            } else {
                showMessage("The passwords do not match.");
            }
        });
        form.getChildren().setAll(new Label("Sign up"), type, name, email, phone, password, confirm, go);
    }

    public void showProfile(Person p) {
        showMessage("#" + p.getId() + " " + p.getName() + " (" + p.getClass().getSimpleName() + ")"
                + " | " + p.getEmail() + " | " + p.getPhone() + " | contact by " + p.getPreferredChannel());
    }

    /** Every person has contact details; donors, volunteers and beneficiaries also have their own part. */
    public void showEditForm(Person p, List<Skill> skills, List<ResourceCategory> categories) {
        TextField phone = new TextField(p.getPhone());
        phone.setPromptText("phone");
        ComboBox<Channel> channel = new ComboBox<>();
        channel.getItems().addAll(Channel.values());
        channel.setValue(p.getPreferredChannel());
        TextField handle = new TextField(p.getSocialHandle());
        handle.setPromptText("social media handle");
        Button save = new Button("Save contact");
        save.setOnAction(e -> controller.saveContact(p.getId(), phone.getText(), channel.getValue(), handle.getText()));
        form.getChildren().setAll(new Label("Edit #" + p.getId() + " " + p.getName()),
                new HBox(8, phone, channel, handle, save));

        if (p instanceof Donor d) {
            addDonorFields(d);
        } else if (p instanceof Volunteer v) {
            addVolunteerFields(v, skills);
        } else if (p instanceof Beneficiary b) {
            addBeneficiaryFields(b, categories);
        }
    }

    private void addDonorFields(Donor d) {
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("Individual", "Corporate");
        type.setValue(d.getDonorType());
        TextField taxId = new TextField(d.getTaxId());
        taxId.setPromptText("tax ID");
        Button save = new Button("Save donor");
        save.setOnAction(e -> controller.saveDonor(d.getId(), type.getValue(), taxId.getText()));
        form.getChildren().add(new HBox(8, type, taxId, save));
    }

    private void addVolunteerFields(Volunteer v, List<Skill> skills) {
        FlowPane skillBoxes = new FlowPane(8, 4, new Label("Skills:"));
        Map<Skill, CheckBox> skillChecks = new LinkedHashMap<>();
        for (Skill s : skills) {
            CheckBox box = new CheckBox(s.getName());
            box.setSelected(v.getSkills().stream().anyMatch(own -> own.getId() == s.getId()));
            skillChecks.put(s, box);
            skillBoxes.getChildren().add(box);
        }
        HBox preferenceBoxes = new HBox(8, new Label("Prefers:"));
        Map<String, CheckBox> preferenceChecks = new LinkedHashMap<>();
        for (String type : List.of("Fundraiser", "Workshop", "Outreach")) {
            CheckBox box = new CheckBox(type);
            box.setSelected(v.getPreferences().contains(type));
            preferenceChecks.put(type, box);
            preferenceBoxes.getChildren().add(box);
        }
        TextField availability = new TextField(String.join(", ", v.getAvailability()));
        availability.setPromptText("availability, e.g. Weekends, Evenings");
        Button save = new Button("Save volunteer");
        save.setOnAction(e -> controller.saveVolunteer(v.getId(), ticked(skillChecks), availability.getText(),
                ticked(preferenceChecks)));
        form.getChildren().addAll(skillBoxes, preferenceBoxes, availability, save);
    }

    private static <T> List<T> ticked(Map<T, CheckBox> boxes) {
        return boxes.entrySet().stream().filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).toList();
    }

    private void addBeneficiaryFields(Beneficiary b, List<ResourceCategory> categories) {
        TextField address = new TextField(b.getAddress());
        address.setPromptText("address");
        TextField familySize = new TextField(String.valueOf(b.getFamilySize()));
        familySize.setPromptText("family size");
        Button save = new Button("Save beneficiary");
        save.setOnAction(e -> {
            try {
                controller.saveBeneficiary(b.getId(), address.getText(), Integer.parseInt(familySize.getText().trim()));
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the family size.");
            }
        });
        form.getChildren().addAll(new HBox(8, address, familySize, save), new Label("Needs (priority 1 is the most urgent)"));

        for (int i = 0; i < b.getNeeds().size(); i++) {
            Need need = b.getNeeds().get(i);
            int index = i;
            Button remove = new Button("Remove");
            remove.setOnAction(e -> controller.removeNeed(b.getId(), index));
            form.getChildren().add(new HBox(8, remove, new Label(need.getCategory().getName() + ": "
                    + need.getDescription() + " (priority " + need.getPriority() + ")")));
        }

        ComboBox<String> category = new ComboBox<>();
        category.setPromptText("category");
        categories.forEach(c -> category.getItems().add(c.getName()));
        TextField description = new TextField();
        description.setPromptText("new need");
        ComboBox<Integer> priority = new ComboBox<>();
        priority.getItems().addAll(1, 2, 3);
        priority.setValue(1);
        Button add = new Button("Add need");
        add.setOnAction(e -> {
            int index = category.getSelectionModel().getSelectedIndex();
            controller.addNeed(b.getId(), index < 0 ? null : categories.get(index), description.getText(), priority.getValue());
        });
        form.getChildren().add(new HBox(8, category, description, priority, add));
    }

    private VBox accountScreen() {
        Button login = new Button("Log in form");
        login.setOnAction(e -> showLoginForm());
        Button signup = new Button("Sign up form");
        signup.setOnAction(e -> showSignupForm());
        showLoginForm();
        return new VBox(8, new HBox(8, login, signup), form, output);
    }

    private VBox peopleScreen() {
        TextField searchName = new TextField();
        searchName.setPromptText("name (empty = everyone)");
        Button search = new Button("Search");
        search.setOnAction(e -> controller.search(searchName.getText()));

        TextField editId = new TextField();
        editId.setPromptText("person id");
        Button edit = new Button("Edit");
        edit.setOnAction(e -> {
            try {
                controller.openEditForm(Integer.parseInt(editId.getText().trim()));
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the id.");
            }
        });

        TextField deleteId = new TextField();
        deleteId.setPromptText("person id");
        Button delete = new Button("Delete");
        delete.setOnAction(e -> {
            try {
                controller.deletePerson(Integer.parseInt(deleteId.getText().trim()));
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the id.");
            }
        });
        return new VBox(8, new Label("Search"), new HBox(8, searchName, search),
                new Label("Edit"), new HBox(8, editId, edit), form,
                new Label("Delete"), new HBox(8, deleteId, delete), output);
    }
}
