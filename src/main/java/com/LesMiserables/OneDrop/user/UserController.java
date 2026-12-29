package com.LesMiserables.OneDrop.user;

import com.LesMiserables.OneDrop.common.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;
    private final DonorRepository donors;

    public UserController(UserRepository users, DonorRepository donors) {
        this.users = users;
        this.donors = donors;
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ProfileResponse me(Authentication auth) {
        User user = users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> ApiException.notFound("Account not found"));
        Donor donor = donors.findByUser_EmailIgnoreCase(user.getEmail()).orElse(null);

        return new ProfileResponse(
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                donor == null ? null : donor.getBloodType(),
                donor == null ? null : donor.getLastDonationDate(),
                donor == null ? null : donor.isEligibleToDonate(),
                donor == null ? null : donor.nextEligibleDate());
    }
}
