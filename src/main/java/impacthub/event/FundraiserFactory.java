package impacthub.event;

import java.time.LocalDateTime;

/** Factory Method: the concrete creator for fundraisers. */
public class FundraiserFactory extends EventFactory {
    @Override
    protected Event createEvent(String name, LocalDateTime date, String venue) {
        return new Fundraiser(name, date, venue);
    }
}
