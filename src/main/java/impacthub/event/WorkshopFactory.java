package impacthub.event;

import java.time.LocalDateTime;

/** Factory Method: the concrete creator for workshops. */
public class WorkshopFactory extends EventFactory {
    @Override
    protected Event createEvent(String name, LocalDateTime date, String venue) {
        return new Workshop(name, date, venue);
    }
}
