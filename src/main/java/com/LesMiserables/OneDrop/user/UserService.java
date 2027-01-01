package com.LesMiserables.OneDrop.user;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.trust.TrustScore;
import com.LesMiserables.OneDrop.trust.TrustService;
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
    private final TrustService trust;
    private final Clock clock;

    public UserService(UserRepository users, DonorRepository donors, TrustService trust, Clock clock) {
        this.trust = trust;
        this.users = users;
        this.donors = donors;
        this.clock = clock;
    }

    public ProfileResponse profile(String email) {
        return describe(find(email));
    }

    @Transactional
    public ProfileResponse updateCity(String email, String city) {
        User user = find(email);
        user.moveTo(city == null || city.isBlank() ? null : city.trim());
        return describe(user);
    }

    private User find(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Account not found"));
    }

    private ProfileResponse describe(User user) {
        Donor donor = donors.findByUser_EmailIgnoreCase(user.getEmail()).orElse(null);
        TrustScore score = trust.forUser(user.getId());
        if (donor == null) {
            return new ProfileResponse(user.getFullName(), user.getEmail(), user.getPhone(), null, null, null, null,
                    user.getCity(), score);
        }
        LocalDate today = LocalDate.now(clock);
        return new ProfileResponse(user.getFullName(), user.getEmail(), user.getPhone(), donor.getBloodType(),
                donor.getLastDonationDate(), donor.isEligibleOn(today), donor.nextEligibleDate(today),
                user.getCity(), score);
    }
}
