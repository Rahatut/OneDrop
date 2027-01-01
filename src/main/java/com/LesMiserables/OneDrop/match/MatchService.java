package com.LesMiserables.OneDrop.match;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.donor.DonorService;
import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import com.LesMiserables.OneDrop.recipient.RecipientService;
import com.LesMiserables.OneDrop.request.Request;
import com.LesMiserables.OneDrop.request.RequestRepository;
import com.LesMiserables.OneDrop.request.RequestViews;
import com.LesMiserables.OneDrop.request.Status;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import com.LesMiserables.OneDrop.trust.TrustScore;
import com.LesMiserables.OneDrop.trust.TrustService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

@Service
@Transactional(readOnly = true)
public class MatchService {
    private final RequestRepository requests;
    private final DonorRepository donorRepository;
    private final DonorService donors;
    private final RecipientService recipients;
    private final RequestViews views;
    private final TrustService trust;
    private final Clock clock;

    public MatchService(RequestRepository requests, DonorRepository donorRepository, DonorService donors,
                        RecipientService recipients, RequestViews views, TrustService trust, Clock clock) {
        this.views = views;
        this.trust = trust;
        this.requests = requests;
        this.donorRepository = donorRepository;
        this.donors = donors;
        this.recipients = recipients;
        this.clock = clock;
    }

    public List<RequestResponse> matches(String email, boolean asDonor) {
        if (asDonor) {
            Long donorId = donors.getByEmail(email).getId();
            // A matched request can later be cancelled or expire; the donor still sees it.
            return views.forMatchedDonor(
                    requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donorId, Arrays.asList(Status.values())));
        }
        Long recipientId = recipients.getByEmail(email).getId();
        return views.forRequester(
                requests.findByRecipient_IdAndMatchedDonorIsNotNullOrderByRequiredByDesc(recipientId));
    }

    public List<DonorSummary> compatibleDonors(String email, Long requestId) {
        Long recipientId = recipients.getByEmail(email).getId();
        Request request = requests.findById(requestId)
                .filter(r -> r.getRecipient() != null && r.getRecipient().getId().equals(recipientId))
                .orElseThrow(() -> ApiException.notFound("Request not found"));

        if (!request.isOpenForDonors(LocalDateTime.now(clock))) {
            throw ApiException.badRequest("This request is not looking for a donor");
        }

        LocalDate today = LocalDate.now(clock);
        Set<Long> busy = requests.findDonorIdsByStatus(Status.MATCHED);
        Function<Long, TrustScore> scores = trust.scores();
        return donorRepository.findAll().stream()
                .filter(donor -> donor.isEligibleOn(today) && !busy.contains(donor.getId()))
                .filter(donor -> request.canBeServedBy(donor) && !request.isOwnedBy(donor))
                .map(donor -> DonorSummary.of(donor, today, scores.apply(donor.getUser().getId())))
                .toList();
    }
}
