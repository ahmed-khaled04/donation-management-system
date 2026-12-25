package impacthub.volunteer;

import impacthub.command.AssignVolunteerCommand;
import impacthub.command.Command;
import impacthub.command.CommandInvoker;
import impacthub.command.LogHoursCommand;
import impacthub.command.MacroCommand;
import impacthub.event.Event;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.people.Skill;
import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Handles the Volunteers window's actions. */
public class VolunteerController {
    private final VolunteerView view;
    private final VolunteerService volunteerService;
    private final PersonService personService;
    private final GenericDAO<Event> events = new GenericDAO<>(Event.class);
    private final GenericDAO<Assignment> assignments = new GenericDAO<>(Assignment.class);
    private final GenericDAO<Skill> skills = new GenericDAO<>(Skill.class);
    private final CommandInvoker invoker = new CommandInvoker();
    private final Map<Command, Event> eventOf = new HashMap<>(); // which list to refresh after undo or redo
    private final List<MacroCommand> teams = new ArrayList<>();

    public VolunteerController(VolunteerView view, VolunteerService volunteerService, PersonService personService) {
        this.view = view;
        this.volunteerService = volunteerService;
        this.personService = personService;
    }

    public void loadVolunteers() {
        view.showMessage("--- volunteers ---");
        for (Person p : personService.searchByName("")) {
            if (p instanceof Volunteer v) {
                view.showMessage(describe(v));
            }
        }
    }

    private static String describe(Volunteer v) {
        String skillNames = v.getSkills().stream().map(Skill::getName).collect(Collectors.joining(", "));
        return "#" + v.getId() + " " + v.getName() + " | skills: " + skillNames
                + " | available: " + String.join(", ", v.getAvailability())
                + " | prefers: " + String.join(", ", v.getPreferences())
                + " | " + v.getTotalHours() + " h";
    }

    public List<Skill> getSkills() {
        return skills.findAll();
    }

    /** Lists who suits the event by skill and preference, best first; [preferred] marks those who prefer this type of event. skill null means any skill. */
    public void findSuitable(int eventId, Skill skill) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        List<Volunteer> suitable = volunteerService.findSuitable(e, skill);
        view.showMessage("--- " + suitable.size() + " suitable volunteer(s) for " + e.getName() + " (" + e.getType() + ") ---");
        for (Volunteer v : suitable) {
            view.showMessage((volunteerService.prefers(v, e) ? "[preferred] " : "") + describe(v));
        }
    }

    public void assign(int volunteerId, int eventId, String role) {
        if (blockedByIncompleteTeam()) {
            return;
        }
        Event e = events.findById(eventId);
        if (!(personService.findById(volunteerId) instanceof Volunteer v) || e == null) {
            view.showMessage("Check the volunteer id and event id.");
            return;
        }
        if (execute(new AssignVolunteerCommand(volunteerService, v, e, role), e)) {
            view.showMessage(v.getName() + " is " + role + " at " + e.getName() + ".");
            refresh(e);
        }
    }

    /** Assigns everyone or no one, as a single action that can be undone. */
    public void assignTeam(List<Integer> volunteerIds, int eventId, String role) {
        if (blockedByIncompleteTeam()) {
            return;
        }
        Event e = events.findById(eventId);
        if (e == null || volunteerIds.isEmpty()) {
            view.showMessage("Enter at least one volunteer id and an existing event id.");
            return;
        }
        List<Command> assignmentsToMake = new ArrayList<>();
        for (int id : volunteerIds) {
            if (!(personService.findById(id) instanceof Volunteer v)) {
                view.showMessage("No volunteer with id " + id + ". Nobody was assigned.");
                return;
            }
            assignmentsToMake.add(new AssignVolunteerCommand(volunteerService, v, e, role));
        }
        MacroCommand team = new MacroCommand(assignmentsToMake);
        teams.add(team);
        eventOf.put(team, e);
        invoker.setCommand(team);
        try {
            invoker.executeCommand();
            view.showMessage("Assigned a team of " + volunteerIds.size() + " to " + e.getName() + ".");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showMessage(team.isPartiallyApplied()
                    ? "Team assignment failed: " + ex.getMessage() + " Some assignments could not be rolled back."
                            + " Press Undo to finish removing them."
                    : "Team assignment failed and was rolled back: " + ex.getMessage());
        }
        refresh(e);
    }

    public void logHours(int assignmentId, double hours) {
        if (blockedByIncompleteTeam()) {
            return;
        }
        Assignment a = assignments.findById(assignmentId);
        if (a == null) {
            view.showMessage("No assignment with id " + assignmentId + ".");
            return;
        }
        if (execute(new LogHoursCommand(volunteerService, a, hours), a.getEvent())) {
            view.showMessage("Logged " + hours + " h for " + a.getVolunteer().getName() + ".");
            refresh(a.getEvent());
        }
    }

    /** Undoes the last action, or finishes removing a team that was left partly assigned. */
    public void undo() {
        List<Command> history = invoker.getHistory();
        Command last = history.isEmpty() ? null : history.get(0);
        MacroCommand incomplete = incompleteTeam();
        // a team that failed while being executed or redone is not in the history, so undo it directly
        boolean recovering = incomplete != null && incomplete != last;
        if (!recovering && last == null) {
            view.showMessage("Nothing to undo.");
            return;
        }
        Command target = recovering ? incomplete : last;
        try {
            if (recovering) {
                incomplete.undo();
            } else {
                invoker.undoButtonWasPushed();
            }
            view.showMessage("Undone: " + target.getDescription());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showMessage(incompleteTeam() == null
                    ? "Cannot undo: " + ex.getMessage() + " Press Skip undo to keep it and undo older actions."
                    : "Undo stopped part way: " + ex.getMessage() + " Part of the team is still assigned."
                            + " Fix the problem and press Undo again.");
        }
        refresh(eventOf.get(target));
    }

    /** Leaves the last action as it is, so the older ones can still be undone. */
    public void skipUndo() {
        if (blockedByIncompleteTeam()) {
            return;
        }
        List<Command> history = invoker.getHistory();
        view.showMessage(invoker.skipUndo()
                ? "Skipped, not undone: " + history.get(0).getDescription()
                : "Nothing to skip.");
    }

    public void redo() {
        if (blockedByIncompleteTeam()) {
            return;
        }
        try {
            if (!invoker.redoButtonWasPushed()) {
                view.showMessage("Nothing to redo.");
                return;
            }
            Command redone = invoker.getHistory().get(0);
            view.showMessage("Redone: " + redone.getDescription());
            refresh(eventOf.get(redone));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            MacroCommand incomplete = incompleteTeam();
            if (incomplete == null) {
                view.showMessage("Cannot redo: " + ex.getMessage());
                return;
            }
            view.showMessage("Redo failed: " + ex.getMessage() + " Some assignments could not be rolled back."
                    + " Press Undo to finish removing them.");
            refresh(eventOf.get(incomplete));
        }
    }

    private boolean execute(Command command, Event event) {
        eventOf.put(command, event);
        invoker.setCommand(command);
        try {
            invoker.executeCommand();
            return true;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showMessage(ex.getMessage());
            return false;
        }
    }

    private MacroCommand incompleteTeam() {
        return teams.stream().filter(MacroCommand::isPartiallyApplied).findFirst().orElse(null);
    }

    /** Other changes wait until a partly applied team is sorted out, so they cannot pile on top of it. */
    private boolean blockedByIncompleteTeam() {
        if (incompleteTeam() == null) {
            return false;
        }
        view.showMessage("A team change is only partly applied. Press Undo to finish it before changing anything else.");
        return true;
    }

    private void refresh(Event event) {
        view.showAssignments(volunteerService.getAssignmentsByEvent(event));
        loadVolunteers();
    }

    public void issueCertificate(int volunteerId) {
        if (!(personService.findById(volunteerId) instanceof Volunteer v)) {
            view.showMessage("No volunteer with id " + volunteerId + ".");
            return;
        }
        view.showCertificate(volunteerService.generateCertificate(v).render());
    }
}
