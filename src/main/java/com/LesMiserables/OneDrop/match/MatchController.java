package com.LesMiserables.OneDrop.match;

import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService service;

    public MatchController(MatchService service) {
        this.service = service;
    }

    /** Every request the signed-in user has been matched on, including closed ones. */
    @GetMapping
    public List<RequestResponse> mine(Authentication auth) {
        boolean asDonor = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_DONOR"));
        return service.matches(auth.getName(), asDonor);
    }

    /** Donors who could accept one of the signed-in recipient's requests today. */
    @GetMapping("/request/{requestId}")
    public List<DonorSummary> compatibleDonors(Authentication auth, @PathVariable Long requestId) {
        return service.compatibleDonors(auth.getName(), requestId);
    }
}
