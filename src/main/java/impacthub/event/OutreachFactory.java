package impacthub.event;

import java.time.LocalDateTime;

/** Factory Method: the concrete creator for outreach programs. */
public class OutreachFactory extends EventFactory {
    @Override
    protected Event createEvent(String name, LocalDateTime date, String venue) {
        return new Outreach(name, date, venue);
    }
}
