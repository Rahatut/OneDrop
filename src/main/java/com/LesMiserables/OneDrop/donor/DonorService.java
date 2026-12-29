package com.LesMiserables.OneDrop.donor;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DonorService {
    private final DonorRepository donors;
    private final Clock clock;

    public DonorService(DonorRepository donors, Clock clock) {
        this.donors = donors;
        this.clock = clock;
    }

    public List<DonorSummary> list() {
        LocalDate today = LocalDate.now(clock);
        return donors.findAll().stream().map(donor -> DonorSummary.of(donor, today)).toList();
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
