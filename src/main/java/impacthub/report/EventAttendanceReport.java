package impacthub.report;

import impacthub.event.Event;
import impacthub.event.EventService;
import impacthub.event.ticket.Ticket;

import java.util.List;

/** Template Method step implementation: who registered for an event, who came, and the tickets sold. */
public class EventAttendanceReport extends ReportGenerator {
    private final EventService eventService;
    private final Event event;
    private List<Ticket> tickets = List.of();
    private int registered;
    private int attended;
    private double attendanceRate;
    private double ticketRevenue;

    public EventAttendanceReport(EventService eventService, Event event) {
        this.eventService = eventService;
        this.event = event;
    }

    @Override
    protected String getTitle() {
        return "Event attendance: " + event.getName();
    }

    @Override
    protected void collectData() {
        tickets = eventService.getTicketsByEvent(event);
        registered = event.getAttendees().size();
        attended = event.getAttended().size();
        attendanceRate = registered == 0 ? 0 : 100.0 * attended / registered;
        ticketRevenue = tickets.stream().mapToDouble(Ticket::getPrice).sum();
    }

    @Override
    protected String formatBody() {
        return "Event: " + event.getName() + " (" + event.getType() + ", " + event.getDate().toLocalDate()
                + ", " + event.getVenue() + ")\n"
                + "Registered: " + registered + "\n"
                + "Attended: " + attended + "\n"
                + "Attendance rate: " + String.format("%.1f", attendanceRate) + "%\n"
                + "Tickets sold: " + tickets.size() + "\n"
                + "Ticket revenue: " + ticketRevenue + " EGP\n";
    }
}
