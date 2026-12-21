package impacthub.report;

import impacthub.beneficiary.DistributionService;
import impacthub.beneficiary.ImpactReport;

/** Template Method step implementation: the impact of one program (Food or Education) on beneficiaries. */
public class ImpactSummaryReport extends ReportGenerator {
    private final DistributionService distributionService;
    private final String programType;
    private ImpactReport impact;

    public ImpactSummaryReport(DistributionService distributionService, String programType) {
        this.distributionService = distributionService;
        this.programType = programType;
    }

    @Override
    protected String getTitle() {
        return "Impact summary: " + programType;
    }

    /** Uses the impact strategy of the program; an unknown program is refused by the service. */
    @Override
    protected void collectData() {
        impact = distributionService.evaluateImpact(programType);
    }

    @Override
    protected String formatBody() {
        return "Program: " + impact.getProgramName() + "\n"
                + "Score: " + impact.getScore() + "\n"
                + "Summary: " + impact.getSummary() + "\n";
    }
}
