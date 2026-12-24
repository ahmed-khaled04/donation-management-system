package impacthub.event;

import impacthub.TestDb;
import impacthub.event.ticket.Ticket;
import impacthub.notification.Channel;
import impacthub.notification.NotificationService;
import impacthub.notification.NotificationStrategy;
import impacthub.observer.AttendeeNotificationObserver;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventServiceTest {
    private static final LocalDateTime DATE = LocalDateTime.now().plusDays(30);

    private PersonService people;
    private EventService service;
    private GenericDAO<Event> events;
    private Person sara;
    private Person omar;
    private Event gala;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        service = new EventService();
        events = new GenericDAO<>(Event.class);
        sara = people.register("Donor", "Sara", "sara@mail.com", "01000000000", "pass");
        omar = people.register("Donor", "Omar", "omar@mail.com", "01000000000", "pass");
        gala = service.createEvent("Fundraiser", "Gala", DATE, "Hall");
    }

    @Test
    void eachFactoryCreatesItsOwnType() {
        assertInstanceOf(Fundraiser.class, new FundraiserFactory().makeEvent("n", DATE, "v"));
        assertInstanceOf(Workshop.class, new WorkshopFactory().makeEvent("n", DATE, "v"));
        assertInstanceOf(Outreach.class, new OutreachFactory().makeEvent("n", DATE, "v"));
    }

    @Test
    void everyFactoryChecksTheDetailsBeforeCreating() {
        for (EventFactory factory : List.of(new FundraiserFactory(), new WorkshopFactory(), new OutreachFactory())) {
            Event event = factory.makeEvent("  Name ", DATE, " Hall ");
            assertEquals("Name", event.getName());
            assertEquals("Hall", event.getVenue());
            assertEquals(DATE, event.getDate());
            assertThrows(IllegalArgumentException.class, () -> factory.makeEvent(" ", DATE, "v"));
            assertThrows(IllegalArgumentException.class, () -> factory.makeEvent("n", DATE, " "));
            assertThrows(IllegalArgumentException.class, () -> factory.makeEvent("n", LocalDateTime.now().minusDays(1), "v"));
        }
    }

    @Test
    void servicePicksTheFactoryForTheChosenType() {
        assertInstanceOf(Fundraiser.class, events.findById(gala.getId()));
        assertInstanceOf(Workshop.class, service.createEvent("Workshop", "Java", DATE, "Lab"));
        assertInstanceOf(Outreach.class, service.createEvent("Outreach", "Visit", DATE, "Giza"));

        int saved = events.findAll().size();
        assertThrows(IllegalArgumentException.class, () -> service.createEvent("Party", "n", DATE, "v"));
        assertEquals(saved, events.findAll().size());
    }

    @Test
    void registeringTwiceIsRefusedAndCountsOnce() {
        service.registerAttendee(gala, sara);
        assertThrows(IllegalArgumentException.class,
                () -> service.registerAttendee(events.findById(gala.getId()), people.findById(sara.getId())));
        assertEquals(1, events.findById(gala.getId()).getAttendees().size());
    }

    @Test
    void onlyRegisteredPeopleCanBeMarkedAsAttended() {
        service.registerAttendee(gala, sara);
        service.startEvent(gala);
        service.markAttendance(gala, sara);
        assertThrows(IllegalArgumentException.class, () -> service.markAttendance(gala, omar));
        List<Person> attended = events.findById(gala.getId()).getAttended();
        assertEquals(1, attended.size());
        assertEquals(sara.getId(), attended.get(0).getId());
    }

    @Test
    void eventsThatAlreadyTookPlaceCannotBeRegisteredForOrSold() {
        Event past = new Fundraiser("Old Gala", LocalDateTime.now().minusDays(1), "Hall");
        events.insert(past);
        assertThrows(IllegalArgumentException.class, () -> service.registerAttendee(past, sara));
        assertThrows(IllegalArgumentException.class, () -> service.sellTicket(past, sara, List.of()));
        assertTrue(service.getTicketsByEvent(past).isEmpty());
    }

    @Test
    void newDatesMustBeInTheFutureAndNamesAndVenuesAreRequired() {
        LocalDateTime yesterday = LocalDateTime.now().minusDays(1);
        LocalDateTime nextWeek = LocalDateTime.now().plusDays(7);
        assertThrows(IllegalArgumentException.class, () -> service.createEvent("Workshop", "Java", yesterday, "Lab"));
        assertThrows(IllegalArgumentException.class, () -> service.createEvent("Workshop", " ", nextWeek, "Lab"));
        assertThrows(IllegalArgumentException.class, () -> service.createEvent("Workshop", "Java", nextWeek, " "));
        assertThrows(IllegalArgumentException.class, () -> service.changeDate(gala, yesterday));
        assertThrows(IllegalArgumentException.class, () -> service.changeVenue(gala, " "));
    }

    @Test
    void ticketPricesAddUpForEveryCombination() {
        assertEquals(100, service.sellTicket(gala, sara, List.of()).getPrice());
        assertEquals(250, service.sellTicket(gala, sara, List.of("VIP")).getPrice());
        assertEquals(140, service.sellTicket(gala, sara, List.of("MEAL")).getPrice());
        assertEquals(290, service.sellTicket(gala, sara, List.of("VIP", "MEAL")).getPrice());
    }

    @Test
    void sellingATicketRegistersTheHolder() {
        service.sellTicket(gala, sara, List.of());
        assertEquals(1, events.findById(gala.getId()).getAttendees().size());
    }

    @Test
    void soldTicketsAreSavedWithTheirExtrasAndListedByEvent() {
        Event workshop = service.createEvent("Workshop", "Java", DATE, "Lab");
        Ticket sold = service.sellTicket(gala, omar, List.of("VIP", "MEAL"));
        service.sellTicket(workshop, sara, List.of());

        assertTrue(sold.getId() > 0);
        List<Ticket> saved = service.getTicketsByEvent(gala);
        assertEquals(1, saved.size());
        assertEquals(sold.getId(), saved.get(0).getId());
        assertEquals(290, saved.get(0).getPrice());
        assertEquals("Gala ticket for Omar + VIP seating + dinner", saved.get(0).getDescription());
    }

    @Test
    void savedTicketsSurviveTheHolderBeingDeleted() {
        service.sellTicket(gala, omar, List.of("VIP"));
        people.delete(omar.getId());
        assertEquals(250, service.getTicketsByEvent(gala).get(0).getPrice());
    }

    @Test
    void changesAreSavedAndNotifyOnlyPeopleWhoStillExist() {
        List<Integer> notified = new ArrayList<>();
        NotificationService notifications = new NotificationService();
        NotificationStrategy spy = (to, msg) -> notified.add(to.getId());
        notifications.setStrategy(spy);
        notifications.registerStrategy(Channel.EMAIL, spy);
        notifications.registerStrategy(Channel.SMS, spy);
        new AttendeeNotificationObserver(service, notifications);
        service.registerAttendee(gala, sara);
        service.registerAttendee(gala, omar);
        people.delete(omar.getId());

        Event current = events.findById(gala.getId());
        service.changeDate(current, DATE.plusDays(1));
        service.changeVenue(current, "New Hall");
        service.sendReminders(current);

        assertEquals(List.of(sara.getId(), sara.getId(), sara.getId()), notified);
        Event saved = events.findById(gala.getId());
        assertEquals(DATE.plusDays(1), saved.getDate());
        assertEquals("New Hall", saved.getVenue());
    }

    @Test
    void theStateIsRestoredWhenAnEventIsLoaded() {
        service.registerAttendee(gala, sara);
        service.startEvent(events.findById(gala.getId()));

        Event ongoing = events.findById(gala.getId());
        assertEquals(EventStatus.ONGOING, ongoing.getStatus());
        assertThrows(IllegalArgumentException.class, () -> service.registerAttendee(ongoing, omar));
        service.markAttendance(ongoing, sara);
        service.completeEvent(ongoing);

        Event completed = events.findById(gala.getId());
        assertEquals(EventStatus.COMPLETED, completed.getStatus());
        assertEquals(1, completed.getAttended().size());
        assertThrows(IllegalArgumentException.class, () -> service.cancelEvent(completed));
    }

    @Test
    void refusedActionsSaveNothingAndTellNobody() {
        service.cancelEvent(gala);
        List<String> changes = new ArrayList<>();
        service.registerObserver((source, change) -> changes.add(change.getType()));

        assertThrows(IllegalArgumentException.class, () -> service.startEvent(gala));
        assertThrows(IllegalArgumentException.class, () -> service.completeEvent(gala));
        assertThrows(IllegalArgumentException.class, () -> service.cancelEvent(gala));
        assertThrows(IllegalArgumentException.class, () -> service.sellTicket(gala, sara, List.of()));
        assertThrows(IllegalArgumentException.class, () -> service.changeDate(gala, DATE.plusDays(1)));

        assertTrue(changes.isEmpty());
        assertTrue(service.getTicketsByEvent(gala).isEmpty());
        Event saved = events.findById(gala.getId());
        assertEquals(EventStatus.CANCELLED, saved.getStatus());
        assertEquals(DATE, saved.getDate());
        assertTrue(saved.getAttendees().isEmpty());
    }

    @Test
    void everyStatusChangeTellsTheObservers() {
        List<String> changes = new ArrayList<>();
        service.registerObserver((source, change) -> changes.add(change.getType() + ": " + change.getDescription()));

        service.startEvent(gala);
        service.completeEvent(gala);
        service.cancelEvent(service.createEvent("Outreach", "Visit", DATE, "Giza"));

        assertEquals("EVENT_ONGOING: Started Gala", changes.get(0));
        assertEquals("EVENT_COMPLETED: Completed Gala", changes.get(1));
        assertEquals("EVENT_CANCELLED: Cancelled Visit", changes.get(3));
    }
}
