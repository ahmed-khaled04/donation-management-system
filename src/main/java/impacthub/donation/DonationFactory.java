package impacthub.donation;

import impacthub.people.Donor;

/**
 * Factory Method: the abstract creator. makeDonation() is the same for every donation method;
 * each subclass decides which kind of Donation to create in createDonation().
 */
public abstract class DonationFactory {

    /** Checks there is a donor, then lets the subclass create the donation. */
    public Donation makeDonation(Donor donor, double amount) {
        if (donor == null) {
            throw new IllegalArgumentException("A donation needs a donor.");
        }
        return createDonation(donor, amount);
    }

    /** The factory method: subclasses return their own kind of donation. */
    protected abstract Donation createDonation(Donor donor, double amount);
}
