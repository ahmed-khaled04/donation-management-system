package impacthub.event;

import impacthub.Validation;

import java.time.LocalDateTime;

/**
 * Factory Method: the abstract creator. makeEvent() is the same for every kind of event;
 * each subclass decides which kind of Event to create in createEvent().
 */
public abstract class EventFactory {

    /** Checks the details, then lets the subclass create the event. */
    public Event makeEvent(String name, LocalDateTime date, String venue) {
        String cleanName = Validation.requireText(name, "The event name");
        String cleanVenue = Validation.requireText(venue, "The venue");
        Validation.requireFutureDate(date);
        return createEvent(cleanName, date, cleanVenue);
    }

    /** The factory method: subclasses return their own kind of event. */
    protected abstract Event createEvent(String name, LocalDateTime date, String venue);

    public static Event create(String type, String name, LocalDateTime date, String venue) {
        return switch (type) {
            case "Fundraiser" -> new Fundraiser(name, date, venue);
            case "Workshop" -> new Workshop(name, date, venue);
            case "Outreach" -> new Outreach(name, date, venue);
            default -> throw new IllegalArgumentException("Unknown event type: " + type);
        };
    }
}
