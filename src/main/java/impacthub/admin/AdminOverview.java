package impacthub.admin;

import impacthub.beneficiary.Resource;

import java.util.List;
import java.util.Map;

/** The numbers on the admin page, gathered by ImpactHubFacade from all the modules. */
public class AdminOverview {
    private final double totalRaised;
    private final int donationCount;
    private final int upcomingEvents;
    private final double volunteerHours;
    // keyed by person type until the Role enum is added (Phase 2, proxy + roles)
    private final Map<String, Integer> usersByRole;
    private final List<Resource> lowStock;

    public AdminOverview(double totalRaised, int donationCount, int upcomingEvents, double volunteerHours,
                         Map<String, Integer> usersByRole, List<Resource> lowStock) {
        this.totalRaised = totalRaised;
        this.donationCount = donationCount;
        this.upcomingEvents = upcomingEvents;
        this.volunteerHours = volunteerHours;
        this.usersByRole = Map.copyOf(usersByRole);
        this.lowStock = List.copyOf(lowStock);
    }

    public double getTotalRaised() {
        return totalRaised;
    }

    public int getDonationCount() {
        return donationCount;
    }

    public int getUpcomingEvents() {
        return upcomingEvents;
    }

    public double getVolunteerHours() {
        return volunteerHours;
    }

    public Map<String, Integer> getUsersByRole() {
        return usersByRole;
    }

    public List<Resource> getLowStock() {
        return lowStock;
    }
}
