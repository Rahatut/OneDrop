package com.LesMiserables.OneDrop.user;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.user.dto.ProfileResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository users;
    private final DonorRepository donors;
    private final Clock clock;

    public UserService(UserRepository users, DonorRepository donors, Clock clock) {
        this.users = users;
        this.donors = donors;
        this.clock = clock;
    }

    public ProfileResponse profile(String email) {
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Account not found"));
        Donor donor = donors.findByUser_EmailIgnoreCase(user.getEmail()).orElse(null);
        if (donor == null) {
            return new ProfileResponse(user.getFullName(), user.getEmail(), user.getPhone(), null, null, null, null);
        }
        LocalDate today = LocalDate.now(clock);
        return new ProfileResponse(user.getFullName(), user.getEmail(), user.getPhone(), donor.getBloodType(),
                donor.getLastDonationDate(), donor.isEligibleOn(today), donor.nextEligibleDate(today));
    }
}
