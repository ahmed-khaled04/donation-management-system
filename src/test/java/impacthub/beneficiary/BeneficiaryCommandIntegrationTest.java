package impacthub.beneficiary;

import impacthub.TestDb;
import impacthub.lookup.ResourceCategory;
import impacthub.observer.StockObserver;
import impacthub.people.Beneficiary;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The Beneficiaries window's distributions through the real controller and command invoker. */
class BeneficiaryCommandIntegrationTest {
    private static class CapturingView extends BeneficiaryView {
        final List<String> messages = new ArrayList<>();
        List<Distribution> shown = List.of();

        CapturingView(DistributionService distributions, PersonService people) {
            super(distributions, people);
        }

        @Override
        public void showMessage(String msg) {
            messages.add(msg);
        }

        @Override
        public void showDistributions(List<Distribution> list) {
            shown = list;
        }

        String lastMessage() {
            return messages.get(messages.size() - 1);
        }
    }

    private final GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
    private DistributionService service;
    private CapturingView view;
    private BeneficiaryController controller;
    private Beneficiary fatma;
    private Resource rice;

    /** The view is a JavaFX class; these tests are skipped on a machine with no display. */
    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // fine: another test started it
        } catch (RuntimeException | LinkageError noDisplay) {
            Assumptions.abort("JavaFX cannot start here: " + noDisplay);
        }
    }

    @BeforeEach
    void setUp() {
        TestDb.clear();
        PersonService people = new PersonService();
        service = new DistributionService();
        new StockObserver(service);
        ResourceCategory food = new ResourceCategory("Food");
        new GenericDAO<>(ResourceCategory.class).insert(food);
        rice = new Resource("Rice", "bags", 100, food);
        resources.insert(rice);
        fatma = (Beneficiary) people.register("Beneficiary", "Fatma", "fatma@mail.com", "01000000000", "pass");
        view = new CapturingView(service, people);
        controller = new BeneficiaryController(view, service, people);
    }

    @Test
    void recordUndoAndRedoRefreshTheRecordsAndTheStock() {
        controller.recordDistribution(fatma.getId(), rice.getId(), 30);
        assertTrue(view.messages.contains("Gave 30 bags of Rice to Fatma. 70 left in stock."));
        assertShown(1, 70);

        controller.undo();
        assertShown(0, 100);
        controller.redo();
        assertShown(1, 70);
    }

    @Test
    void insufficientStockIsReportedAndNotRecorded() {
        controller.recordDistribution(fatma.getId(), rice.getId(), 101);

        assertEquals("Quantity must be between 1 and the stock (100).", view.lastMessage());
        controller.undo();
        assertEquals("Nothing to undo.", view.lastMessage());
    }

    @Test
    void aRefusedRedoIsReportedAndCanBeRetried() {
        controller.recordDistribution(fatma.getId(), rice.getId(), 30);
        controller.undo();
        setStock(10);

        controller.redo();
        assertTrue(view.lastMessage().startsWith("Cannot redo: "));
        setStock(100);
        controller.redo();

        assertShown(1, 70);
    }

    private void assertShown(int distributions, int stock) {
        assertEquals(distributions, view.shown.size());
        assertEquals(distributions, service.getDistributionsByBeneficiary(fatma).size());
        assertEquals(stock, resources.findById(rice.getId()).getStockQuantity());
        assertEquals("#" + rice.getId() + " Rice (Food) | " + stock + " bags in stock", view.lastMessage());
    }

    private void setStock(int quantity) {
        Resource saved = resources.findById(rice.getId());
        saved.setStockQuantity(quantity);
        resources.update(saved);
    }
}
