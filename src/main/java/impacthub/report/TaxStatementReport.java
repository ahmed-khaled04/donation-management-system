package impacthub.report;

import impacthub.donation.Donation;
import impacthub.donation.DonationService;
import impacthub.people.Donor;

import java.util.List;

/** One donor's donations in one year. Stub for Dahy (Phase 2: Template Method). */
public class TaxStatementReport extends ReportGenerator {
    private final DonationService donationService;
    private final Donor donor;
    private final int year;
    private List<Donation> donations = List.of();
    private double total;

    public TaxStatementReport(DonationService donationService, Donor donor, int year) {
        this.donationService = donationService;
        this.donor = donor;
        this.year = year;
    }

    @Override
    protected String getTitle() {
        return "Tax statement " + year;
    }

    @Override
    protected void collectData() {
        donations = donationService.getDonationsByDonor(donor).stream()
                .filter(d -> d.getDate().getYear() == year)
                .toList();
        total = donations.stream().mapToDouble(Donation::getAmount).sum();
    }

    @Override
    protected String formatBody() {
        StringBuilder body = new StringBuilder("Donor: " + donor.getName() + " (tax id " + donor.getTaxId() + ")\n");
        for (Donation d : donations) {
            body.append("  #").append(d.getId()).append("  ").append(d.getDate().toLocalDate()).append("  ")
                    .append(d.getType()).append("  ").append(d.getAmount()).append(" EGP\n");
        }
        return body.append("Total: ").append(total).append(" EGP\n").toString();
    }

    /** Tax statements are official documents, so they are signed. */
    @Override
    protected boolean includeSignature() {
        return true;
    }
}
