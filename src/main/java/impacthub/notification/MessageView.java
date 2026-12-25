package impacthub.notification;

import impacthub.View;
import impacthub.notification.channels.SocialMediaStrategy;
import impacthub.observer.Observer;
import impacthub.people.PersonService;
import impacthub.people.Role;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Messages window: write a message to one person or a group, or post it on social media. */
public class MessageView implements View {
    private final MessageController controller;
    private final TextArea output = new TextArea();

    public MessageView(NotificationService notificationService, SocialMediaStrategy socialMedia, PersonService personService) {
        controller = new MessageController(this, notificationService, socialMedia, personService);
    }

    /** Lets the activity log follow what is done in this window. */
    public void registerObserver(Observer o) {
        controller.registerObserver(o);
    }

    @Override
    public void show() {
        TextField subject = new TextField();
        subject.setPromptText("subject");
        TextArea body = new TextArea();
        body.setPromptText("message");
        body.setPrefRowCount(4);

        TextField personId = new TextField();
        personId.setPromptText("person id");
        Button sendToPerson = new Button("Send to person");
        sendToPerson.setOnAction(e -> {
            try {
                controller.sendToPerson(Integer.parseInt(personId.getText().trim()), subject.getText(), body.getText());
            } catch (NumberFormatException ex) {
                showMessage("Please enter a number for the person id.");
            }
        });

        ComboBox<Role> group = new ComboBox<>();
        group.getItems().addAll(Role.DONOR, Role.VOLUNTEER, Role.BENEFICIARY, Role.STAFF);
        group.setValue(Role.DONOR);
        Button sendToGroup = new Button("Send to group");
        sendToGroup.setOnAction(e -> controller.sendToGroup(group.getValue(), subject.getText(), body.getText()));

        Button post = new Button("Post on social media");
        post.setOnAction(e -> controller.postPublicly(subject.getText(), body.getText()));

        output.setEditable(false);
        output.setPrefRowCount(8);
        VBox root = new VBox(8, new Label("Message"), subject, body,
                new HBox(8, personId, sendToPerson), new HBox(8, group, sendToGroup), post, output);
        root.setStyle("-fx-padding: 10;");

        Stage stage = new Stage();
        stage.setTitle("Messages");
        stage.setScene(new Scene(root, 520, 460));
        stage.show();
    }

    @Override
    public void showMessage(String msg) {
        output.appendText(msg + "\n");
    }
}
