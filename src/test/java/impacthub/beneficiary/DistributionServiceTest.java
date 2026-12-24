package impacthub.beneficiary;

import impacthub.TestDb;
import impacthub.lookup.ResourceCategory;
import impacthub.observer.ChangeEvent;
import impacthub.observer.StockObserver;
import impacthub.people.Beneficiary;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DistributionServiceTest {
    private PersonService people;
    private DistributionService service;
    private GenericDAO<Resource> resources;
    private GenericDAO<ResourceCategory> categories;
    private ResourceCategory food;
    private ResourceCategory education;
    private Resource rice;
    private Resource kit;
    private Beneficiary fatma;
    private Beneficiary hassan;

    @BeforeEach
    void setUp() {
        TestDb.clear();
        people = new PersonService();
        service = new DistributionService();
        new StockObserver(service);
        resources = new GenericDAO<>(Resource.class);
        categories = new GenericDAO<>(ResourceCategory.class);
        food = new ResourceCategory("Food");
        education = new ResourceCategory("Education");
        categories.insert(food);
        categories.insert(education);
        rice = new Resource("Rice", "bags", 200, food);
        kit = new Resource("Kit", "kits", 100, education);
        resources.insert(rice);
        resources.insert(kit);
        fatma = beneficiary("Fatma", "fatma@mail.com", 5);
        hassan = beneficiary("Hassan", "hassan@mail.com", 3);
    }

    private Beneficiary beneficiary(String name, String email, int familySize) {
        Beneficiary b = (Beneficiary) people.register("Beneficiary", name, email, "01000000000", "pass");
        b.setFamilySize(familySize);
        people.update(b);
        return b;
    }

    @Test
    void reducesAndSavesTheStock() {
        service.recordDistribution(fatma, rice, 10);
        assertEquals(190, resources.findById(rice.getId()).getStockQuantity());
    }

    @Test
    void refusesQuantitiesOutsideTheStock() {
        assertThrows(IllegalArgumentException.class, () -> service.recordDistribution(fatma, rice, 0));
        assertThrows(IllegalArgumentException.class, () -> service.recordDistribution(fatma, rice, -1));
        assertThrows(IllegalArgumentException.class, () -> service.recordDistribution(fatma, rice, 201));
        assertEquals(200, resources.findById(rice.getId()).getStockQuantity());
        assertTrue(service.getDistributionsByBeneficiary(fatma).isEmpty());
    }

    @Test
    void canGiveAwayTheWholeStock() {
        service.recordDistribution(fatma, rice, 200);
        assertEquals(0, resources.findById(rice.getId()).getStockQuantity());
    }

    @Test
    void cancellingDeletesTheDistributionAndRestoresTheStock() {
        Distribution kept = service.recordDistribution(fatma, rice, 5);
        Distribution cancelled = service.recordDistribution(fatma, rice, 10);

        service.cancelDistribution(cancelled);

        assertEquals(195, resources.findById(rice.getId()).getStockQuantity());
        assertEquals(195, rice.getStockQuantity());
        assertEquals(List.of(kept.getId()),
                service.getDistributionsByBeneficiary(fatma).stream().map(Distribution::getId).toList());
    }

    @Test
    void cancellingKeepsStockChangesMadeSinceTheDistribution() {
        Distribution first = service.recordDistribution(fatma, resources.findById(rice.getId()), 10);
        service.recordDistribution(hassan, resources.findById(rice.getId()), 20);

        service.cancelDistribution(first);

        assertEquals(180, resources.findById(rice.getId()).getStockQuantity());
    }

    @Test
    void cancellingKeepsACategoryRenamedSinceTheDistribution() {
        Distribution d = service.recordDistribution(fatma, rice, 10);
        Resource saved = resources.findById(rice.getId());
        saved.getCategory().setName("Nutrition");
        resources.update(saved);

        service.cancelDistribution(d);

        assertEquals("Nutrition", resources.findById(rice.getId()).getCategory().getName());
        assertEquals(200, resources.findById(rice.getId()).getStockQuantity());
    }

    @Test
    void cancellingTwiceIsRefusedAndRestoresTheStockOnce() {
        Distribution d = service.recordDistribution(fatma, rice, 10);
        service.cancelDistribution(d);

        assertThrows(IllegalArgumentException.class, () -> service.cancelDistribution(d));
        assertEquals(200, resources.findById(rice.getId()).getStockQuantity());
    }

    @Test
    void aCancelledDistributionCanBeRecordedAgain() {
        service.cancelDistribution(service.recordDistribution(fatma, rice, 200));
        service.recordDistribution(fatma, rice, 200);

        assertEquals(0, resources.findById(rice.getId()).getStockQuantity());
        assertEquals(1, service.getDistributionsByBeneficiary(fatma).size());
    }

    @Test
    void cancellingTellsTheObservers() {
        Distribution d = service.recordDistribution(fatma, rice, 10);
        List<ChangeEvent> changes = new ArrayList<>();
        service.registerObserver((source, change) -> changes.add(change));

        service.cancelDistribution(d);

        assertEquals(1, changes.size());
        assertEquals("DISTRIBUTION_CANCELLED", changes.get(0).getType());
        assertSame(d, changes.get(0).getPayload());
        assertEquals("Cancelled giving 10 bags of Rice to Fatma", changes.get(0).getDescription());
    }

    @Test
    void foodImpactCountsEachFamilyOnce() {
        service.recordDistribution(fatma, rice, 1);
        service.recordDistribution(fatma, rice, 1);
        service.recordDistribution(hassan, rice, 1);
        assertEquals(8, service.evaluateImpact("Food").getScore());
    }

    @Test
    void educationImpactIsTheShareThatMetARecordedNeed() {
        hassan.getNeeds().add(new Need(education, "Supplies", 1));
        people.update(hassan);
        service.recordDistribution(hassan, kit, 1);
        service.recordDistribution(fatma, kit, 1);
        assertEquals(50, service.evaluateImpact("Education").getScore());
    }

    @Test
    void aProgramWithNoDistributionsScoresZero() {
        assertEquals(0, service.evaluateImpact("Food").getScore());
        assertEquals(0, service.evaluateImpact("Education").getScore());
    }

    private void renameEducation(String name) {
        education.setName(name);
        categories.update(education);
    }

    @Test
    void programsWithNoImpactMeasureAreRefusedNotScoredWithTheWrongOne() {
        categories.insert(new ResourceCategory("Health"));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateImpact("Health"));
    }

    @Test
    void aRenamedFoodCategoryIsStillScoredAsFoodAid() {
        service.recordDistribution(fatma, rice, 1);
        food.setName("food updated");
        categories.update(food);

        ImpactReport report = service.evaluateImpact("Food");
        assertEquals("Food aid", report.getProgramName());
        assertEquals(5, report.getScore());
    }

    @Test
    void aRenamedEducationCategoryIsStillScoredAsEducation() {
        service.recordDistribution(fatma, kit, 1);
        renameEducation("Schooling");

        ImpactReport report = service.evaluateImpact("Education");
        assertEquals("Education", report.getProgramName());
        assertTrue(report.getSummary().startsWith("0 of 1"));
    }

    @Test
    void newDistributionsAfterARenameAreCountedToo() {
        food.setName("food updated");
        categories.update(food);
        service.recordDistribution(fatma, resources.findById(rice.getId()), 1);
        assertEquals(5, service.evaluateImpact("Food").getScore());
    }

    @Test
    void otherCategoriesAreNotPartOfAProgram() {
        ResourceCategory health = new ResourceCategory("Health");
        categories.insert(health);
        Resource masks = new Resource("Masks", "boxes", 10, health);
        resources.insert(masks);
        service.recordDistribution(hassan, masks, 1);

        assertEquals(0, service.evaluateImpact("Food").getScore());
        assertTrue(service.evaluateImpact("Education").getSummary().startsWith("0 of 0"));
    }

    @Test
    void aProgramWithNoCategoryIsRefused() {
        categories.delete(food.getId());
        assertThrows(IllegalArgumentException.class, () -> service.evaluateImpact("Food"));
    }

    @Test
    void pastDistributionsCountAgainWhenTheNameIsRestored() {
        service.recordDistribution(fatma, kit, 1);
        renameEducation("Schooling");
        renameEducation("Education");
        assertTrue(service.evaluateImpact("Education").getSummary().startsWith("0 of 1"));
    }

    @Test
    void savedCopiesWithOldCategoryNamesStillMatchById() {
        hassan.getNeeds().add(new Need(education, "Supplies", 1));
        people.update(hassan); // the saved need keeps the name "Education"
        renameEducation("Schooling");
        service.recordDistribution(hassan, kit, 1); // the saved distribution keeps the name "Schooling"
        renameEducation("Education");

        assertEquals(100, service.evaluateImpact("Education").getScore());
    }
}
