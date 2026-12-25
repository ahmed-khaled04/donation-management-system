package impacthub.volunteer;

import impacthub.Validation;
import impacthub.event.Event;
import impacthub.observer.ChangeEvent;
import impacthub.observer.Observer;
import impacthub.observer.Subject;
import impacthub.people.Person;
import impacthub.people.Skill;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Assigns volunteers to events, tracks their hours and issues certificates. */
public class VolunteerService implements Subject {
    private static final double MAX_HOURS_PER_ENTRY = 24;
    /** Adding and subtracting doubles leaves tiny differences, so anything smaller than this counts as zero. */
    private static final double HOURS_TOLERANCE = 1e-6;

    private final List<Observer> observers = new ArrayList<>();
    private final GenericDAO<Assignment> assignments = new GenericDAO<>(Assignment.class);
    private final GenericDAO<Person> people = new GenericDAO<>(Person.class);

    public Assignment assign(Volunteer v, Event e, String role) {
        String cleanRole = Validation.requireText(role, "The role");
        boolean alreadyAssigned = getAssignmentsByEvent(e).stream()
                .anyMatch(existing -> existing.getVolunteer().getId() == v.getId());
        if (alreadyAssigned) {
            throw new IllegalArgumentException(v.getName() + " is already assigned to " + e.getName() + ".");
        }
        Assignment a = new Assignment(v, e, cleanRole);
        assignments.insert(a);
        notifyObservers(new ChangeEvent("VOLUNTEER_ASSIGNED", a,
                "Assigned " + v.getName() + " as " + cleanRole + " at " + e.getName()));
        return a;
    }

    /** Undoes an assignment. Refused while it still has hours, so worked hours are never lost. */
    public void unassign(Assignment a) {
        // a may be an older copy, so check the hours on the saved assignment
        if (requireSaved(a).getHoursWorked() > 0) {
            throw new IllegalArgumentException(a.getVolunteer().getName() + " has hours logged at "
                    + a.getEvent().getName() + ". Remove the hours first.");
        }
        assignments.delete(a.getId());
        notifyObservers(new ChangeEvent("VOLUNTEER_UNASSIGNED", a,
                "Unassigned " + a.getVolunteer().getName() + " from " + a.getEvent().getName()));
    }

    public void logHours(Assignment a, double hours) {
        Validation.requirePositive(hours, MAX_HOURS_PER_ENTRY, "Hours");
        // check the volunteer first, so nothing is half saved if they were deleted
        if (!(people.findById(a.getVolunteer().getId()) instanceof Volunteer v)) {
            throw new IllegalArgumentException(a.getVolunteer().getName() + " no longer exists, so hours cannot be logged.");
        }
        a.setHoursWorked(a.getHoursWorked() + hours);
        assignments.update(a);
        // add the hours to the saved volunteer too
        v.setTotalHours(v.getTotalHours() + hours);
        people.update(v);
        notifyObservers(new ChangeEvent("HOURS_LOGGED", a, "Logged " + hours + " h for " + v.getName()));
    }

    /** Undoes logged hours: takes them off the assignment and off the volunteer's total. */
    public void removeHours(Assignment a, double hours) {
        Validation.requirePositive(hours, MAX_HOURS_PER_ENTRY, "Hours");
        // a may be an older copy, so subtract from the saved hours
        double logged = requireSaved(a).getHoursWorked();
        if (hours > logged + HOURS_TOLERANCE) {
            throw new IllegalArgumentException("Cannot remove " + hours + " h, only " + logged + " h are logged.");
        }
        // check the volunteer before saving, so nothing is half saved if they were deleted
        if (!(people.findById(a.getVolunteer().getId()) instanceof Volunteer v)) {
            throw new IllegalArgumentException(a.getVolunteer().getName() + " no longer exists, so hours cannot be removed.");
        }
        a.setHoursWorked(subtractHours(logged, hours));
        assignments.update(a);
        v.setTotalHours(subtractHours(v.getTotalHours(), hours));
        people.update(v);
        notifyObservers(new ChangeEvent("HOURS_REMOVED", a, "Removed " + hours + " h from " + v.getName()));
    }

    private Assignment requireSaved(Assignment a) {
        Assignment saved = assignments.findById(a.getId());
        if (saved == null) {
            throw new IllegalArgumentException("No assignment with id " + a.getId() + ".");
        }
        return saved;
    }

    private static double subtractHours(double from, double hours) {
        double left = from - hours;
        return left < HOURS_TOLERANCE ? 0 : left;
    }

    public List<Volunteer> findBySkill(Skill skill) {
        return people.findAll().stream()
                .filter(p -> p instanceof Volunteer)
                .map(p -> (Volunteer) p)
                .filter(v -> v.getSkills().stream().anyMatch(s -> s.getId() == skill.getId()))
                .toList();
    }

    /**
     * The volunteers who suit an event: not assigned to it yet and with the skill it needs (null means any skill).
     * Those who prefer this type of event come first.
     */
    public List<Volunteer> findSuitable(Event e, Skill skill) {
        List<Integer> assigned = getAssignmentsByEvent(e).stream().map(a -> a.getVolunteer().getId()).toList();
        List<Volunteer> qualified = skill != null ? findBySkill(skill) : people.findAll().stream()
                .filter(Volunteer.class::isInstance)
                .map(Volunteer.class::cast)
                .toList();
        return qualified.stream()
                .filter(v -> !assigned.contains(v.getId()))
                .sorted(Comparator.comparing((Volunteer v) -> !prefers(v, e)))
                .toList();
    }

    public boolean prefers(Volunteer v, Event e) {
        return v.getPreferences().stream().anyMatch(type -> type.equalsIgnoreCase(e.getType()));
    }

    public List<Assignment> getAssignmentsByEvent(Event e) {
        return assignments.findAll().stream()
                .filter(a -> a.getEvent().getId() == e.getId())
                .toList();
    }

    public VolunteerCertificate generateCertificate(Volunteer v) {
        notifyObservers(new ChangeEvent("CERTIFICATE_ISSUED", v, "Issued a certificate to " + v.getName()));
        return new VolunteerCertificate(v);
    }

    @Override
    public void registerObserver(Observer o) {
        observers.add(o);
    }

    @Override
    public void removeObserver(Observer o) {
        observers.remove(o);
    }

    @Override
    public void notifyObservers(ChangeEvent change) {
        for (Observer o : observers) {
            o.update(this, change);
        }
    }
}
