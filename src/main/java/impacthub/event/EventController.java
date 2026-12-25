package impacthub.event;

import impacthub.command.ChangeEventDateCommand;
import impacthub.command.Command;
import impacthub.command.CommandInvoker;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;

import java.time.LocalDateTime;
import java.util.List;

/** Handles the Events window's actions. */
public class EventController {
    private final EventView view;
    private final EventService eventService;
    private final PersonService personService;
    private final GenericDAO<Event> events = new GenericDAO<>(Event.class);
    private final CommandInvoker invoker = new CommandInvoker();

    public EventController(EventView view, EventService eventService, PersonService personService) {
        this.view = view;
        this.eventService = eventService;
        this.personService = personService;
    }

    public void loadEvents() {
        view.showEventList(events.findAll());
    }

    public void createEvent(String type, String name, LocalDateTime date, String venue) {
        try {
            Event e = eventService.createEvent(type, name, date, venue);
            view.showMessage("Created " + e.getType() + " #" + e.getId() + ": " + e.getName() + ".");
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void changeDate(int eventId, LocalDateTime newDate) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        invoker.setCommand(new ChangeEventDateCommand(eventService, e, newDate));
        try {
            invoker.executeCommand();
            view.showMessage(e.getName() + " moved to " + newDate + ". " + e.getAttendees().size() + " attendee(s) notified.");
            loadEvents();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void changeVenue(int eventId, String newVenue) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        try {
            eventService.changeVenue(e, newVenue);
            view.showMessage(e.getName() + " moved to " + e.getVenue() + ". " + e.getAttendees().size() + " attendee(s) notified.");
            loadEvents();
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void sendReminders(int eventId) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        try {
            eventService.sendReminders(e);
            view.showMessage("Reminder sent to " + e.getAttendees().size() + " attendee(s) of " + e.getName() + ".");
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    /** action: "START", "COMPLETE" or "CANCEL". The event's current state decides whether it is allowed. */
    public void changeStatus(int eventId, String action) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        try {
            switch (action) {
                case "START" -> eventService.startEvent(e);
                case "COMPLETE" -> eventService.completeEvent(e);
                case "CANCEL" -> eventService.cancelEvent(e);
                default -> throw new IllegalArgumentException("Unknown action: " + action + ".");
            }
            view.showMessage(e.getName() + " is now " + e.getStatus().name().toLowerCase() + ".");
            loadEvents();
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void undo() {
        List<Command> history = invoker.getHistory();
        if (history.isEmpty()) {
            view.showMessage("Nothing to undo.");
            return;
        }
        try {
            invoker.undoButtonWasPushed();
            view.showMessage("Undone: " + history.get(0).getDescription());
            loadEvents();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            // for example the old date is in the past by now
            view.showMessage("Cannot undo: " + ex.getMessage() + " Press Skip undo to keep it and undo older actions.");
        }
    }

    /** Leaves the last action as it is, so the older ones can still be undone. */
    public void skipUndo() {
        List<Command> history = invoker.getHistory();
        view.showMessage(invoker.skipUndo()
                ? "Skipped, not undone: " + history.get(0).getDescription()
                : "Nothing to skip.");
    }

    public void redo() {
        try {
            if (!invoker.redoButtonWasPushed()) {
                view.showMessage("Nothing to redo.");
                return;
            }
            view.showMessage("Redone: " + invoker.getHistory().get(0).getDescription());
            loadEvents();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showMessage("Cannot redo: " + ex.getMessage());
        }
    }

    public void registerAttendee(int eventId, int personId) {
        Event e = events.findById(eventId);
        Person p = personService.findById(personId);
        if (e == null || p == null) {
            view.showMessage("Check the event id and person id.");
            return;
        }
        try {
            eventService.registerAttendee(e, p);
            view.showMessage(p.getName() + " is registered for " + e.getName() + ".");
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    /** Only people registered for an ongoing event can be marked. */
    public void markAttendance(int eventId, int personId) {
        Event e = events.findById(eventId);
        Person p = personService.findById(personId);
        if (e == null || p == null) {
            view.showMessage("Check the event id and person id.");
            return;
        }
        try {
            eventService.markAttendance(e, p);
            view.showMessage(p.getName() + " attended " + e.getName() + ".");
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void sellTicket(int eventId, int personId, List<String> extras) {
        Event e = events.findById(eventId);
        Person p = personService.findById(personId);
        if (e == null || p == null) {
            view.showMessage("Check the event id and person id.");
            return;
        }
        try {
            view.showTicket(eventService.sellTicket(e, p, extras));
        } catch (IllegalArgumentException ex) {
            view.showMessage(ex.getMessage());
        }
    }

    public void loadTickets(int eventId) {
        Event e = events.findById(eventId);
        if (e == null) {
            view.showMessage("No event with id " + eventId + ".");
            return;
        }
        view.showTicketList(eventService.getTicketsByEvent(e));
    }
}
