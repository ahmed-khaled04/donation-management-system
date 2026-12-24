package impacthub.command;

import impacthub.beneficiary.Distribution;
import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.Resource;
import impacthub.people.Beneficiary;
import impacthub.people.Person;
import impacthub.persistence.GenericDAO;

/** Records a distribution and remembers it so undo can cancel it and restore the stock. */
public class RecordDistributionCommand implements Command {
    private final DistributionService receiver;
    private final Beneficiary beneficiary;
    private final Resource resource;
    private final int quantity;
    private final GenericDAO<Person> people = new GenericDAO<>(Person.class);
    private final GenericDAO<Resource> resources = new GenericDAO<>(Resource.class);
    private Distribution distribution;

    public RecordDistributionCommand(DistributionService receiver, Beneficiary beneficiary,
                                     Resource resource, int quantity) {
        this.receiver = receiver;
        this.beneficiary = beneficiary;
        this.resource = resource;
        this.quantity = quantity;
    }

    @Override
    public void execute() {
        distribution = receiver.recordDistribution(loadBeneficiary(), loadResource(), quantity);
    }

    @Override
    public void undo() {
        receiver.cancelDistribution(distribution);
    }

    @Override
    public String getDescription() {
        return "Give " + quantity + " " + resource.getUnit() + " of " + resource.getName()
                + " to " + beneficiary.getName();
    }

    // The distribution stores a copy of the beneficiary, so it starts with the latest saved version.
    private Beneficiary loadBeneficiary() {
        if (!(people.findById(beneficiary.getId()) instanceof Beneficiary current)) {
            throw new IllegalArgumentException(beneficiary.getName() + " no longer exists.");
        }
        return current;
    }

    // The service checks and saves the stock of the resource it is given, so it must not be an old copy.
    private Resource loadResource() {
        Resource current = resources.findById(resource.getId());
        if (current == null) {
            throw new IllegalArgumentException("No resource with id " + resource.getId() + ".");
        }
        return current;
    }
}
