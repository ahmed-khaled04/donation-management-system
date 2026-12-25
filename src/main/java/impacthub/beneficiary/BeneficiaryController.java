package impacthub.beneficiary;

import impacthub.command.Command;
import impacthub.command.CommandInvoker;
import impacthub.command.RecordDistributionCommand;
import impacthub.lookup.ResourceCategory;
import impacthub.people.Beneficiary;
import impacthub.people.Person;
import impacthub.people.PersonService;
import impacthub.persistence.GenericDAO;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Handles the Beneficiaries window's actions. */
public class BeneficiaryController {
    private final BeneficiaryView view;
    private final DistributionService distributionService;
    private final PersonService personService;
    private final GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
    private final GenericDAO<ResourceCategory> categories = new GenericDAO<>(ResourceCategory.class);
    private final CommandInvoker invoker = new CommandInvoker();
    private final Map<Command, Beneficiary> beneficiaryOf = new HashMap<>(); // whose records to refresh

    public BeneficiaryController(BeneficiaryView view, DistributionService distributionService,
                                 PersonService personService) {
        this.view = view;
        this.distributionService = distributionService;
        this.personService = personService;
    }

    /** Lists beneficiaries with their needs, and the resources in stock. */
    public void loadBeneficiaries() {
        view.showMessage("--- beneficiaries ---");
        for (Person p : personService.searchByName("")) {
            if (p instanceof Beneficiary b) {
                String needs = b.getNeeds().stream()
                        .map(n -> n.getCategory().getName() + ": " + n.getDescription() + " (priority " + n.getPriority() + ")")
                        .collect(Collectors.joining("; "));
                view.showMessage("#" + b.getId() + " " + b.getName() + " | family of " + b.getFamilySize()
                        + " | " + b.getAddress() + " | needs: " + needs);
            }
        }
        showResources();
    }

    public void recordDistribution(int beneficiaryId, int resourceId, int quantity) {
        Resource r = resources.findById(resourceId);
        if (!(personService.findById(beneficiaryId) instanceof Beneficiary b) || r == null) {
            view.showMessage("Check the beneficiary id and resource id.");
            return;
        }
        Command command = new RecordDistributionCommand(distributionService, b, r, quantity);
        beneficiaryOf.put(command, b);
        invoker.setCommand(command);
        try {
            invoker.executeCommand();
            view.showMessage("Gave " + quantity + " " + r.getUnit() + " of " + r.getName() + " to " + b.getName()
                    + ". " + resources.findById(resourceId).getStockQuantity() + " left in stock.");
            refresh(b);
        } catch (IllegalArgumentException | IllegalStateException e) {
            view.showMessage(e.getMessage());
        }
    }

    public List<ResourceCategory> getCategories() {
        return categories.findAll();
    }

    public void addResource(String name, String unit, int quantity, ResourceCategory category) {
        try {
            Resource r = distributionService.addResource(name, unit, quantity, category);
            view.showMessage("Added " + r.getName() + " as resource #" + r.getId() + ".");
            showResources();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void restock(int resourceId, int quantity) {
        Resource r = resources.findById(resourceId);
        if (r == null) {
            view.showMessage("No resource with id " + resourceId + ".");
            return;
        }
        try {
            distributionService.restock(r, quantity);
            view.showMessage(r.getName() + " now has " + r.getStockQuantity() + " " + r.getUnit() + " in stock.");
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public void undo() {
        List<Command> history = invoker.getHistory();
        if (history.isEmpty()) {
            view.showMessage("Nothing to undo.");
            return;
        }
        Command last = history.get(0);
        try {
            invoker.undoButtonWasPushed();
            view.showMessage("Undone: " + last.getDescription());
            refresh(beneficiaryOf.get(last));
        } catch (IllegalArgumentException | IllegalStateException e) {
            view.showMessage("Cannot undo: " + e.getMessage() + " Press Skip undo to keep it and undo older actions.");
        }
    }

    /** Leaves the last action as it is, so the older ones can still be undone. */
    public void skipUndo() {
        List<Command> history = invoker.getHistory();
        view.showMessage(invoker.skipUndo()
                ? "Skipped, not undone: " + history.get(0).getDescription()
                : "Nothing to skip.");
    }

    public void redo() {
        try {
            if (!invoker.redoButtonWasPushed()) {
                view.showMessage("Nothing to redo.");
                return;
            }
            Command redone = invoker.getHistory().get(0);
            view.showMessage("Redone: " + redone.getDescription());
            refresh(beneficiaryOf.get(redone));
        } catch (IllegalArgumentException | IllegalStateException e) {
            // for example the stock has been used up in the meantime
            view.showMessage("Cannot redo: " + e.getMessage());
        }
    }

    public void showImpact(String programType) {
        try {
            view.showImpact(distributionService.evaluateImpact(programType));
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    private void refresh(Beneficiary b) {
        view.showDistributions(distributionService.getDistributionsByBeneficiary(b));
        showResources();
    }

    private void showResources() {
        view.showMessage("--- resources ---");
        for (Resource r : resources.findAll()) {
            view.showMessage("#" + r.getId() + " " + r.getName() + " (" + r.getCategory().getName() + ") | "
                    + r.getStockQuantity() + " " + r.getUnit() + " in stock");
        }
    }
}
