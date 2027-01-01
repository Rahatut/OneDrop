package com.LesMiserables.OneDrop.donor;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import com.LesMiserables.OneDrop.trust.TrustService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DonorService {
    private final DonorRepository donors;
    private final TrustService trust;
    private final Clock clock;

    public DonorService(DonorRepository donors, TrustService trust, Clock clock) {
        this.donors = donors;
        this.trust = trust;
        this.clock = clock;
    }

    public List<DonorSummary> list() {
        LocalDate today = LocalDate.now(clock);
        var scores = trust.scores();
        return donors.findAll().stream()
                .map(donor -> DonorSummary.of(donor, today, scores.apply(donor.getUser().getId())))
                .toList();
    }

    public Donor getByEmail(String email) {
        return donors.findByUser_EmailIgnoreCase(email).orElseThrow(DonorService::missing);
    }

    /** Must run inside the caller's transaction: the lock lasts until it commits. */
    @Transactional
    public Donor lockByEmail(String email) {
        return donors.findIdByEmail(email)
                .flatMap(donors::findByIdForUpdate)
                .orElseThrow(DonorService::missing);
    }

    private static ApiException missing() {
        return ApiException.notFound("Donor profile not found");
    }
}
