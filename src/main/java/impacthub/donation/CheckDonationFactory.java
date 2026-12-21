package impacthub.donation;

import impacthub.people.Donor;

/** Factory Method: the concrete creator for donations paid by check. */
public class CheckDonationFactory extends DonationFactory {
    @Override
    protected Donation createDonation(Donor donor, double amount) {
        return new CheckDonation(donor, amount);
    }
}
