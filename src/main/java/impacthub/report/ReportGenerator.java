package impacthub.report;

import java.time.LocalDate;

/**
 * Template Method pattern: generate() fixes the order of the steps; subclasses fill in the abstract steps
 * and may override the includeSignature() hook. Stub for Dahy (Phase 2: Template Method).
 */
public abstract class ReportGenerator {
    /** The template method: the same skeleton for every report. */
    public final String generate() {
        collectData();
        StringBuilder text = new StringBuilder(header()).append(formatBody());
        if (includeSignature()) {
            text.append("\nSigned: Impact Hub administration\n");
        }
        return text.append(footer()).toString();
    }

    protected final String header() {
        return "=== " + getTitle() + " ===\nGenerated " + LocalDate.now() + "\n\n";
    }

    protected final String footer() {
        return "\n=== End of report ===\n";
    }

    /** Hook: reports are unsigned unless a subclass says otherwise. */
    protected boolean includeSignature() {
        return false;
    }

    protected abstract String getTitle();

    protected abstract void collectData();

    protected abstract String formatBody();
}
