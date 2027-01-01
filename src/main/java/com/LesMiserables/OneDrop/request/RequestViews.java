package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.health.HealthService;
import com.LesMiserables.OneDrop.health.dto.HealthSummary;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import com.LesMiserables.OneDrop.trust.TrustScore;
import com.LesMiserables.OneDrop.trust.TrustService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/**
 * Turns requests into responses. The privacy rules live here: phone numbers appear only for a match
 * that stands or succeeded, and medical summaries only while the match is active.
 */
@Component
public class RequestViews {
    private final TrustService trust;
    private final HealthService health;

    public RequestViews(TrustService trust, HealthService health) {
        this.trust = trust;
        this.health = health;
    }

    /** For whoever posted the requests: the recipient, or the organization's staff. */
    public List<RequestResponse> forRequester(List<Request> requests) {
        Function<Long, TrustScore> scores = trust.scores();
        return requests.stream().map(r -> {
            String donorPhone = r.sharesContacts() ? r.getMatchedDonor().getUser().getPhone() : null;
            TrustScore donorTrust = r.getMatchedDonor() == null
                    ? null : scores.apply(r.getMatchedDonor().getUser().getId());
            HealthSummary donorHealth = r.getStatus() == Status.MATCHED
                    ? health.summary(r.getMatchedDonor().getUser().getId()) : null;
            return build(r, donorPhone, r.getContactNumber(), null, null, donorTrust, null, donorHealth);
        }).toList();
    }

    public RequestResponse forRequester(Request request) {
        return forRequester(List.of(request)).get(0);
    }

    /** For a donor who is, or was, matched to the requests. */
    public List<RequestResponse> forMatchedDonor(List<Request> requests) {
        Function<Long, TrustScore> scores = trust.scores();
        return requests.stream().map(r -> {
            HealthSummary requesterHealth = r.getStatus() == Status.MATCHED && r.getRecipient() != null
                    ? health.summary(r.getRecipient().getUser().getId()) : null;
            return build(r, null, r.sharesContacts() ? r.getContactNumber() : null, null,
                    requesterTrust(r, scores), null, requesterHealth, null);
        }).toList();
    }

    public RequestResponse forMatchedDonor(Request request) {
        return forMatchedDonor(List.of(request)).get(0);
    }

    /** For donors browsing open requests: no phone numbers and no medical data. */
    public RequestResponse forBrowsing(Request r, Double distanceKm, Function<Long, TrustScore> scores) {
        return build(r, null, null, distanceKm, requesterTrust(r, scores), null, null, null);
    }

    // Organizations are vetted by the administrator, so only people carry a score.
    private static TrustScore requesterTrust(Request r, Function<Long, TrustScore> scores) {
        return r.getRecipient() == null ? null : scores.apply(r.getRecipient().getUser().getId());
    }

    private static RequestResponse build(Request r, String donorPhone, String contactNumber, Double distanceKm,
                                         TrustScore requesterTrust, TrustScore donorTrust,
                                         HealthSummary requesterHealth, HealthSummary donorHealth) {
        return new RequestResponse(
                r.getId(),
                r.getRequesterType(),
                r.getRequesterName(),
                r.getPatientName(),
                r.getBloodType(),
                r.getHospital(),
                r.getCity(),
                r.getUrgency(),
                r.getLatitude(),
                r.getLongitude(),
                r.getRequiredBy(),
                r.getCreatedAt(),
                r.getFulfilledAt(),
                r.getStatus(),
                r.getMatchedDonor() == null ? null : r.getMatchedDonor().getUser().getFullName(),
                donorPhone,
                contactNumber,
                distanceKm,
                requesterTrust,
                donorTrust,
                requesterHealth,
                donorHealth);
    }
}
