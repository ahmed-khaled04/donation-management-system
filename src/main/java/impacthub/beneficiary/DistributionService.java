package impacthub.beneficiary;

import impacthub.Validation;
import impacthub.lookup.ResourceCategory;
import impacthub.observer.ChangeEvent;
import impacthub.observer.Observer;
import impacthub.observer.Subject;
import impacthub.people.Beneficiary;
import impacthub.persistence.GenericDAO;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Hands resources to beneficiaries and evaluates the impact of each program. */
public class DistributionService implements Subject {
    private static final int MAX_STOCK = 1_000_000;

    private final List<Observer> observers = new ArrayList<>();
    private final GenericDAO<Distribution> distributions = new GenericDAO<>(Distribution.class);
    private final GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
    private final GenericDAO<ResourceCategory> categories = new GenericDAO<>(ResourceCategory.class);
    private final ImpactEvaluator evaluator = new ImpactEvaluator();

    public Distribution recordDistribution(Beneficiary b, Resource r, int quantity) {
        if (quantity <= 0 || quantity > r.getStockQuantity()) {
            throw new IllegalArgumentException("Quantity must be between 1 and the stock (" + r.getStockQuantity() + ").");
        }
        Distribution d = new Distribution(b, r, quantity);
        distributions.insert(d);
        notifyObservers(new ChangeEvent("DISTRIBUTION_RECORDED", d,
                "Gave " + quantity + " " + r.getUnit() + " of " + r.getName() + " to " + b.getName()));
        resources.update(d.getResource()); // save the stock reduced by StockObserver
        return d;
    }

    /** Undoes a recorded distribution: deletes it and puts its quantity back in stock. */
    public void cancelDistribution(Distribution d) {
        if (!distributions.delete(d.getId())) {
            throw new IllegalArgumentException("No distribution with id " + d.getId() + ".");
        }
        Resource r = d.getResource();
        // d keeps an old copy of the resource, so change the saved one: its stock or category name may be newer
        Resource saved = resources.findById(r.getId());
        if (saved != null) {
            saved.setStockQuantity(saved.getStockQuantity() + d.getQuantity());
            resources.update(saved);
            r.setStockQuantity(saved.getStockQuantity());
        }
        notifyObservers(new ChangeEvent("DISTRIBUTION_CANCELLED", d,
                "Cancelled giving " + d.getQuantity() + " " + r.getUnit() + " of " + r.getName()
                        + " to " + d.getBeneficiary().getName()));
    }

    public Resource addResource(String name, String unit, int quantity, ResourceCategory category) {
        String cleanName = Validation.requireText(name, "The resource name");
        String cleanUnit = Validation.requireText(unit, "The unit");
        Validation.requirePositive(quantity, MAX_STOCK, "Quantity");
        if (category == null) {
            throw new IllegalArgumentException("Please choose a category.");
        }
        if (resources.findAll().stream().anyMatch(r -> r.getName().equalsIgnoreCase(cleanName))) {
            throw new IllegalArgumentException(cleanName + " already exists. Restock it instead.");
        }
        Resource r = new Resource(cleanName, cleanUnit, quantity, category);
        resources.insert(r);
        notifyObservers(new ChangeEvent("RESOURCE_ADDED", r, "Added " + quantity + " " + cleanUnit + " of " + cleanName));
        return r;
    }

    public void restock(Resource r, int quantity) {
        Validation.requirePositive(quantity, MAX_STOCK, "Quantity");
        Validation.requirePositive((double) r.getStockQuantity() + quantity, MAX_STOCK, "The stock");
        r.setStockQuantity(r.getStockQuantity() + quantity);
        resources.update(r);
        notifyObservers(new ChangeEvent("RESOURCE_RESTOCKED", r,
                "Restocked " + quantity + " " + r.getUnit() + " of " + r.getName()));
    }

    public List<Distribution> getDistributionsByBeneficiary(Beneficiary b) {
        return distributions.findAll().stream()
                .filter(d -> d.getBeneficiary().getId() == b.getId())
                .toList();
    }

    /** programType is "Food" (people fed) or "Education" (needs met); it covers the categories in that program. */
    public ImpactReport evaluateImpact(String programType) {
        if (programType.equalsIgnoreCase("Food")) {
            evaluator.setStrategy(new FoodAidImpactStrategy());
        } else if (programType.equalsIgnoreCase("Education")) {
            evaluator.setStrategy(new EducationImpactStrategy());
        } else {
            throw new IllegalArgumentException("There is no impact measure for " + programType + ".");
        }
        // saved distributions keep the category name they had, so match on the id, which never changes
        Set<Integer> categoryIds = categories.findAll().stream()
                .filter(c -> programType.equalsIgnoreCase(c.getProgram()))
                .map(ResourceCategory::getId)
                .collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            throw new IllegalArgumentException("No resource category belongs to the " + programType + " program, so its impact cannot be evaluated.");
        }
        List<Distribution> inProgram = distributions.findAll().stream()
                .filter(d -> categoryIds.contains(d.getResource().getCategory().getId()))
                .toList();
        return evaluator.evaluate(inProgram);
    }

    @Override
    public void registerObserver(Observer o) {
        observers.add(o);
    }

    @Override
    public void removeObserver(Observer o) {
        observers.remove(o);
    }

    @Override
    public void notifyObservers(ChangeEvent change) {
        for (Observer o : observers) {
            o.update(this, change);
        }
    }
}
