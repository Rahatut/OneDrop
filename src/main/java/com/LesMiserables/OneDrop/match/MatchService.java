package com.LesMiserables.OneDrop.match;

import com.LesMiserables.OneDrop.common.ApiException;
import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.donor.DonorSummary;
import com.LesMiserables.OneDrop.recipient.RecipientRepository;
import com.LesMiserables.OneDrop.request.Request;
import com.LesMiserables.OneDrop.request.RequestRepository;
import com.LesMiserables.OneDrop.request.RequestResponse;
import com.LesMiserables.OneDrop.request.Status;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class MatchService {
    private static final List<Status> MATCH_STATUSES = List.of(Status.MATCHED, Status.FULFILLED);

    private final RequestRepository requests;
    private final DonorRepository donors;
    private final RecipientRepository recipients;

    public MatchService(RequestRepository requests, DonorRepository donors, RecipientRepository recipients) {
        this.requests = requests;
        this.donors = donors;
        this.recipients = recipients;
    }

    public List<RequestResponse> matches(String email, boolean asDonor) {
        if (asDonor) {
            Long donorId = donors.findByUser_EmailIgnoreCase(email)
                    .orElseThrow(() -> ApiException.notFound("Donor profile not found"))
                    .getId();
            return requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donorId, MATCH_STATUSES)
                    .stream()
                    .map(RequestResponse::forMatchedDonor)
                    .toList();
        }
        return requests.findByRecipient_IdAndStatusInOrderByRequiredByDesc(recipientId(email), MATCH_STATUSES)
                .stream()
                .map(RequestResponse::forRecipient)
                .toList();
    }

    public List<DonorSummary> compatibleDonors(String email, Long requestId) {
        Long recipientId = recipientId(email);
        Request request = requests.findById(requestId)
                .filter(r -> r.getRecipient().getId().equals(recipientId))
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        BloodType needed = BloodType.fromLabel(request.getBloodType())
                .orElseThrow(() -> ApiException.badRequest("Unknown blood type"));

        return donors.findAll().stream()
                .filter(Donor::isEligibleToDonate)
                .filter(d -> BloodType.fromLabel(d.getBloodType()).map(t -> t.canDonateTo(needed)).orElse(false))
                .map(DonorSummary::of)
                .toList();
    }

    private Long recipientId(String email) {
        return recipients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Recipient profile not found"))
                .getId();
    }
}
