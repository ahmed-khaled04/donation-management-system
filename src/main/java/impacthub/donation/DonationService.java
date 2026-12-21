package impacthub.donation;

import impacthub.Validation;
import impacthub.donation.receipt.BasicReceipt;
import impacthub.donation.receipt.Receipt;
import impacthub.donation.receipt.TaxInfoDecorator;
import impacthub.donation.receipt.ThankYouNoteDecorator;
import impacthub.observer.ChangeEvent;
import impacthub.observer.Observer;
import impacthub.observer.Subject;
import impacthub.people.Donor;
import impacthub.people.Person;
import impacthub.persistence.GenericDAO;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Records donations and tells its observers about each new one. */
public class DonationService implements Subject {
    private static final double MAX_AMOUNT = 1_000_000_000;

    private final List<Observer> observers = new ArrayList<>();
    private final GenericDAO<Donation> donations = new GenericDAO<>(Donation.class);
    private final GenericDAO<Person> people = new GenericDAO<>(Person.class);
    /** One creator per donation method; a new method only needs a new factory here. */
    private final Map<String, DonationFactory> factories = new LinkedHashMap<>();

    public DonationService() {
        factories.put("Online", new OnlineDonationFactory());
        factories.put("Check", new CheckDonationFactory());
        factories.put("InKind", new InKindDonationFactory());
    }

    public Donation recordDonation(String type, Donor donor, double amount) {
        Validation.requirePositive(amount, MAX_AMOUNT, "The amount");
        DonationFactory factory = factories.get(type);
        if (factory == null) {
            throw new IllegalArgumentException("Unknown donation type: " + type);
        }
        Donation donation = factory.makeDonation(donor, amount);
        donations.insert(donation);
        notifyObservers(new ChangeEvent("DONATION_RECORDED", donation, "Recorded " + donation.getType() + " donation #"
                + donation.getId() + " of " + amount + " EGP from " + donor.getName()));
        people.update(donation.getDonor()); // save the new total set by StatsObserver
        return donation;
    }

    /** Every recorded donation, including those of donors who were deleted later. */
    public List<Donation> getAllDonations() {
        return donations.findAll();
    }

    public List<Donation> getDonationsByDonor(Donor donor) {
        return donations.findAll().stream()
                .filter(d -> d.getDonor().getId() == donor.getId())
                .toList();
    }

    public String generateTaxStatement(Donor donor, int year) {
        double total = getDonationsByDonor(donor).stream()
                .filter(d -> d.getDate().getYear() == year)
                .mapToDouble(Donation::getAmount)
                .sum();
        return "Tax statement " + year + " for " + donor.getName() + " (tax id " + donor.getTaxId() + "): total "
                + total;
    }

    /** Options: "TAX" adds tax information, "THANK_YOU" adds a thank-you note. */
    public Receipt buildReceipt(Donation donation, List<String> options) {
        Receipt receipt = new BasicReceipt(donation);
        if (options.contains("TAX")) {
            receipt = new TaxInfoDecorator(receipt);
        }
        if (options.contains("THANK_YOU")) {
            receipt = new ThankYouNoteDecorator(receipt);
        }
        return receipt;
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
