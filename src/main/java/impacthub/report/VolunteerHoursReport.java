package impacthub.report;

import impacthub.people.Volunteer;
import impacthub.persistence.GenericDAO;
import impacthub.volunteer.Assignment;

import java.util.List;

/** Template Method step implementation: the hours one volunteer worked, event by event. */
public class VolunteerHoursReport extends ReportGenerator {
    private final GenericDAO<Assignment> assignmentTable = new GenericDAO<>(Assignment.class);
    private final Volunteer volunteer;
    private List<Assignment> assignments = List.of();
    private double totalHours;

    public VolunteerHoursReport(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    @Override
    protected String getTitle() {
        return "Volunteer hours: " + volunteer.getName();
    }

    @Override
    protected void collectData() {
        assignments = assignmentTable.findAll().stream()
                .filter(a -> a.getVolunteer().getId() == volunteer.getId())
                .toList();
        totalHours = assignments.stream().mapToDouble(Assignment::getHoursWorked).sum();
    }

    @Override
    protected String formatBody() {
        StringBuilder body = new StringBuilder("Volunteer: " + volunteer.getName() + " (id " + volunteer.getId() + ")\n");
        for (Assignment a : assignments) {
            body.append("  ").append(a.getEvent().getName()).append("  as ").append(a.getRole()).append("  ")
                    .append(a.getHoursWorked()).append(" h\n");
        }
        return body.append("Assignments: ").append(assignments.size())
                .append("\nTotal: ").append(totalHours).append(" h\n").toString();
    }
}
