package com.LesMiserables.OneDrop.match;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.donor.DonorService;
import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import com.LesMiserables.OneDrop.recipient.RecipientService;
import com.LesMiserables.OneDrop.request.Request;
import com.LesMiserables.OneDrop.request.RequestRepository;
import com.LesMiserables.OneDrop.request.Status;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class MatchService {
    private final RequestRepository requests;
    private final DonorRepository donorRepository;
    private final DonorService donors;
    private final RecipientService recipients;
    private final Clock clock;

    public MatchService(RequestRepository requests, DonorRepository donorRepository, DonorService donors,
                        RecipientService recipients, Clock clock) {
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
            return requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donorId, Arrays.asList(Status.values()))
                    .stream()
                    .map(RequestResponse::forMatchedDonor)
                    .toList();
        }
        Long recipientId = recipients.getByEmail(email).getId();
        return requests.findByRecipient_IdAndMatchedDonorIsNotNullOrderByRequiredByDesc(recipientId)
                .stream()
                .map(RequestResponse::forRecipient)
                .toList();
    }

    public List<DonorSummary> compatibleDonors(String email, Long requestId) {
        Long recipientId = recipients.getByEmail(email).getId();
        Request request = requests.findById(requestId)
                .filter(r -> r.getRecipient().getId().equals(recipientId))
                .orElseThrow(() -> ApiException.notFound("Request not found"));

        if (!request.isOpenForDonors(LocalDateTime.now(clock))) {
            throw ApiException.badRequest("This request is not looking for a donor");
        }

        LocalDate today = LocalDate.now(clock);
        Set<Long> busy = requests.findDonorIdsByStatus(Status.MATCHED);
        return donorRepository.findAll().stream()
                .filter(donor -> donor.isEligibleOn(today) && !busy.contains(donor.getId()))
                .filter(donor -> request.canBeServedBy(donor) && !request.isOwnedBy(donor))
                .map(donor -> DonorSummary.of(donor, today))
                .toList();
    }
}
