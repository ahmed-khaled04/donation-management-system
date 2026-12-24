package impacthub.command;

import impacthub.TestDb;
import impacthub.beneficiary.Distribution;
import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.lookup.ResourceCategory;
import impacthub.observer.StockObserver;
import impacthub.people.Beneficiary;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RecordDistributionCommandTest {
    private final CommandInvoker invoker = new CommandInvoker();
    private PersonService people;
    private DistributionService service;
    private GenericDAO<Resource> resources;
    private Beneficiary fatma;
    private Resource rice;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        service = new DistributionService();
        new StockObserver(service);
        GenericDAO<ResourceCategory> categories = new GenericDAO<>(ResourceCategory.class);
        ResourceCategory food = new ResourceCategory("Food");
        categories.insert(food);
        resources = new GenericDAO<>(Resource.class);
        rice = new Resource("Rice", "bags", 100, food);
        resources.insert(rice);
        fatma = (Beneficiary) people.register("Beneficiary", "Fatma", "fatma@mail.com", "01000000000", "pass");
    }

    @Test
    void executeUndoAndRedoPersistTheStockAndNotifyObservers() {
        List<String> changes = new ArrayList<>();
        service.registerObserver((subject, change) -> changes.add(change.getType()));
        invoker.setCommand(new RecordDistributionCommand(service, fatma, rice, 30));

        invoker.executeCommand();
        Distribution first = onlyDistribution();
        assertEquals(30, first.getQuantity());
        assertEquals(70, savedStock());

        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(service.getDistributionsByBeneficiary(fatma).isEmpty());
        assertEquals(100, savedStock());

        assertTrue(invoker.redoButtonWasPushed());
        assertNotEquals(first.getId(), onlyDistribution().getId());
        assertEquals(70, savedStock());

        // undo after redo must cancel the new record, not the first one
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(service.getDistributionsByBeneficiary(fatma).isEmpty());
        assertEquals(100, savedStock());
        assertEquals(List.of("DISTRIBUTION_RECORDED", "DISTRIBUTION_CANCELLED",
                "DISTRIBUTION_RECORDED", "DISTRIBUTION_CANCELLED"), changes);
    }

    @Test
    void anOldResourceCopyDoesNotOverwriteStockChangedSince() {
        Command command = new RecordDistributionCommand(service, fatma, rice, 30);
        setStock(50);

        command.execute();
        assertEquals(20, savedStock());

        setStock(25);
        command.undo();
        assertEquals(55, savedStock());
    }

    @Test
    void insufficientStockFailsAndIsNotRecorded() {
        invoker.setCommand(new RecordDistributionCommand(service, fatma, rice, 101));

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertEquals(100, savedStock());
        assertTrue(service.getDistributionsByBeneficiary(fatma).isEmpty());
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void redoIsRefusedWhenTheStockWasUsedUpAndCanBeRetried() {
        invoker.setCommand(new RecordDistributionCommand(service, fatma, rice, 30));
        invoker.executeCommand();
        assertTrue(invoker.undoButtonWasPushed());
        setStock(10);

        assertThrows(IllegalArgumentException.class, invoker::redoButtonWasPushed);
        assertEquals(10, savedStock());
        assertTrue(invoker.getHistory().isEmpty());

        setStock(40);
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(10, savedStock());
    }

    @Test
    void recordingForADeletedBeneficiaryFailsAndSavesNothing() {
        invoker.setCommand(new RecordDistributionCommand(service, fatma, rice, 30));
        people.delete(fatma.getId());

        assertThrows(IllegalArgumentException.class, invoker::executeCommand);

        assertEquals(100, savedStock());
        assertTrue(service.getDistributionsByBeneficiary(fatma).isEmpty());
    }

    private Distribution onlyDistribution() {
        List<Distribution> saved = service.getDistributionsByBeneficiary(fatma);
        assertEquals(1, saved.size());
        return saved.get(0);
    }

    private int savedStock() {
        return resources.findById(rice.getId()).getStockQuantity();
    }

    private void setStock(int quantity) {
        Resource saved = resources.findById(rice.getId());
        saved.setStockQuantity(quantity);
        resources.update(saved);
    }
}
