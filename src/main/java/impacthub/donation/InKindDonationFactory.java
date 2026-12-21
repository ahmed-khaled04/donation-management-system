package impacthub.donation;

import impacthub.people.Donor;

/** Factory Method: the concrete creator for in-kind donations (goods). */
public class InKindDonationFactory extends DonationFactory {
    @Override
    protected Donation createDonation(Donor donor, double amount) {
        return new InKindDonation(donor, amount);
    }
}
