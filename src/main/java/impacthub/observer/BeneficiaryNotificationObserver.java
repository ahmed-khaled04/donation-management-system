package impacthub.observer;

import impacthub.beneficiary.Distribution;
import impacthub.notification.Message;
import impacthub.notification.NotificationService;

/** Tells a beneficiary when a distribution to them is recorded or cancelled. */
public class BeneficiaryNotificationObserver implements Observer {
    private final Subject subject;
    private final NotificationService notificationService;

    public BeneficiaryNotificationObserver(Subject subject, NotificationService notificationService) {
        this.subject = subject;
        this.notificationService = notificationService;
        subject.registerObserver(this);
    }

    @Override
    public void update(Subject source, ChangeEvent change) {
        boolean recorded = "DISTRIBUTION_RECORDED".equals(change.getType());
        if (!recorded && !"DISTRIBUTION_CANCELLED".equals(change.getType())) {
            return;
        }
        Distribution d = (Distribution) change.getPayload();
        String items = d.getQuantity() + " " + d.getResource().getUnit() + " of " + d.getResource().getName();
        Message msg = new Message("Your support from Impact Hub", "Dear " + d.getBeneficiary().getName() + ", "
                + items + (recorded ? " was recorded for you." : " is no longer recorded for you."));
        notificationService.sendNotification(d.getBeneficiary(), msg);
    }
}
