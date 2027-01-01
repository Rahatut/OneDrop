package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.notification.NotificationService;
import com.LesMiserables.OneDrop.organization.StaffRepository;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Who is told what when a request changes. Messages carry no phone numbers or medical details. */
@Component
public class RequestAlerts {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final NotificationService notifications;
    private final StaffRepository staff;

    public RequestAlerts(NotificationService notifications, StaffRepository staff) {
        this.notifications = notifications;
        this.staff = staff;
    }

    public void accepted(Request r) {
        toRequester(r, donorName(r) + " accepted your " + describe(r) + ". Phone them to arrange it, and mark it "
                + "as donated by the end of " + day(r) + " or the match expires.");
    }

    public void withdrawn(Request r, String donorName) {
        toRequester(r, donorName + " withdrew from your " + describe(r) + ". It is open again.");
    }

    public void donationConfirmed(Request r) {
        toDonor(r, r.getRequesterName() + " confirmed your donation at " + r.getHospital() + ". Thank you.");
    }

    public void cancelled(Request r) {
        toDonor(r, "The " + describe(r) + " was cancelled. You do not need to go.");
    }

    public void rescheduled(Request r) {
        toDonor(r, "The " + describe(r) + " is now needed by " + day(r) + ".");
    }

    public void matchExpired(Request r) {
        String message = "The match for the " + describe(r) + " expired: the donation was not confirmed by "
                + day(r) + ".";
        toRequester(r, message);
        toDonor(r, message);
    }

    public void unmatchedExpired(Request r) {
        toRequester(r, "Your " + describe(r) + " expired on " + day(r) + " without a donor.");
    }

    private void toRequester(Request r, String message) {
        if (r.getOrganization() == null) {
            notifications.send(r.getRecipient().getUser(), message);
        } else {
            staff.findByOrganization_Id(r.getOrganization().getId())
                    .forEach(member -> notifications.send(member.getUser(), message));
        }
    }

    private void toDonor(Request r, String message) {
        if (r.getMatchedDonor() != null) {
            notifications.send(r.getMatchedDonor().getUser(), message);
        }
    }

    private static String describe(Request r) {
        return r.getBloodType() + " request at " + r.getHospital();
    }

    private static String donorName(Request r) {
        return r.getMatchedDonor().getUser().getFullName();
    }

    private static String day(Request r) {
        return DAY.format(r.getRequiredBy());
    }
}
