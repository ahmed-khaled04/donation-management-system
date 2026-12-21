package impacthub.donation;

import impacthub.people.Donor;

/** Factory Method: the concrete creator for online donations. */
public class OnlineDonationFactory extends DonationFactory {
    @Override
    protected Donation createDonation(Donor donor, double amount) {
        return new OnlineDonation(donor, amount);
    }
}
