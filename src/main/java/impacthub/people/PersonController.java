package impacthub.people;

import impacthub.lookup.ResourceCategory;
import impacthub.notification.Channel;
import impacthub.persistence.GenericDAO;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Handles the People window's actions. */
public class PersonController {
    private final PersonView view;
    private final PersonService personService;
    private final Session session;
    private final GenericDAO<Skill> skills = new GenericDAO<>(Skill.class);
    private final GenericDAO<ResourceCategory> categories = new GenericDAO<>(ResourceCategory.class);

    public PersonController(PersonView view, PersonService personService, Session session) {
        this.view = view;
        this.personService = personService;
        this.session = session;
    }

    public boolean isLoggedIn() {
        return session.isLoggedIn();
    }

    /** Signing up also logs the new person in. */
    public void signup(String type, String name, String email, String phone, String password) {
        try {
            session.login(personService.register(type, name, email, phone, password));
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void login(String email, String password) {
        if (email.isBlank() || password.isEmpty()) {
            view.showMessage("Please enter your e-mail and password.");
            return;
        }
        Person p = personService.authenticate(email.trim(), password);
        if (p == null) {
            view.showMessage("Wrong email or password.");
            return;
        }
        session.login(p);
    }

    public void search(String name) {
        var found = personService.searchByName(name);
        view.showMessage(found.size() + " person(s) found:");
        found.forEach(view::showProfile);
    }

    /** Opens the form that fits the person: donor, volunteer and beneficiary details, or contact details only. */
    public void openEditForm(int id) {
        Person p = personService.findById(id);
        if (p == null) {
            view.showMessage("No person with id " + id + ".");
            return;
        }
        view.showEditForm(p, skills.findAll(), categories.findAll());
    }

    public void saveContact(int id, String phone, Channel channel, String socialHandle) {
        save(id, Person.class, p -> personService.updateContact(p, phone, channel, socialHandle));
    }

    public void saveDonor(int id, String donorType, String taxId) {
        save(id, Donor.class, d -> personService.updateDonor(d, donorType, taxId));
    }

    /** availability is a comma-separated text, for example "Weekends, Evenings". */
    public void saveVolunteer(int id, List<Skill> chosenSkills, String availability, List<String> preferences) {
        List<String> times = Arrays.stream(availability.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
        save(id, Volunteer.class, v -> personService.updateVolunteer(v, chosenSkills, times, preferences));
    }

    public void saveBeneficiary(int id, String address, int familySize) {
        save(id, Beneficiary.class, b -> personService.updateBeneficiary(b, address, familySize));
    }

    public void addNeed(int id, ResourceCategory category, String description, int priority) {
        if (save(id, Beneficiary.class, b -> personService.addNeed(b, category, description, priority))) {
            openEditForm(id);
        }
    }

    public void removeNeed(int id, int index) {
        if (save(id, Beneficiary.class, b -> personService.removeNeed(b, index))) {
            openEditForm(id);
        }
    }

    /** Changes the latest saved copy of the person, so nothing saved since the form was opened is lost. */
    private <T extends Person> boolean save(int id, Class<T> type, Consumer<T> change) {
        Person p = personService.findById(id);
        if (!type.isInstance(p)) {
            view.showMessage("No person with id " + id + ".");
            return false;
        }
        try {
            change.accept(type.cast(p));
            view.showMessage("Saved the details of " + p.getName() + ".");
            return true;
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
            return false;
        }
    }

    public void deletePerson(int id) {
        if (session.isLoggedIn() && session.getCurrentUser().getId() == id) {
            view.showMessage("You cannot delete your own account while you are logged in.");
            return;
        }
        view.showMessage(personService.delete(id) ? "Deleted person #" + id + "." : "No person with id " + id + ".");
    }
}
