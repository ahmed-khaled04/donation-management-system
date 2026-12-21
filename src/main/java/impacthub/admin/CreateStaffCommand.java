package impacthub.admin;

import impacthub.command.Command;
import impacthub.people.Person;

/** Command: create a staff account; undo deletes it again. The facade is the receiver. */
public class CreateStaffCommand implements Command {
    private final ImpactHubFacade receiver;
    private final String name;
    private final String email;
    private final String phone;
    private final String password; // kept in memory only, so redo can create the account again
    private Person staff;

    public CreateStaffCommand(ImpactHubFacade receiver, String name, String email, String phone, String password) {
        this.receiver = receiver;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.password = password;
    }

    @Override
    public void execute() {
        staff = receiver.createStaffAccount(name, email, phone, password);
    }

    @Override
    public void undo() {
        receiver.deleteUser(staff.getId());
    }

    @Override
    public String getDescription() {
        return "Create staff account for " + name + " (" + email + ")";
    }

    /** The account made by the last execute(), or null before it ran. */
    public Person getStaff() {
        return staff;
    }
}
