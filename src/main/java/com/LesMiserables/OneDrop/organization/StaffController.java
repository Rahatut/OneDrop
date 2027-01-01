package com.LesMiserables.OneDrop.organization;

import com.LesMiserables.OneDrop.organization.dto.OrganizationSummary;
import com.LesMiserables.OneDrop.organization.dto.StockUpdate;
import com.LesMiserables.OneDrop.request.RequestService;
import com.LesMiserables.OneDrop.request.dto.OrganizationNeed;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Everything hospital and blood bank staff do, always for their own organization. */
@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final OrganizationService organizations;
    private final RequestService requests;

    public StaffController(OrganizationService organizations, RequestService requests) {
        this.organizations = organizations;
        this.requests = requests;
    }

    @GetMapping("/organization")
    public OrganizationSummary organization(Authentication auth) {
        return organizations.ownOrganization(auth.getName());
    }

    @PutMapping("/stock")
    public OrganizationSummary stock(Authentication auth, @Valid @RequestBody StockUpdate dto) {
        return organizations.updateStock(auth.getName(), dto.units());
    }

    @GetMapping("/requests")
    public List<RequestResponse> needs(Authentication auth) {
        return requests.organizationRequests(auth.getName());
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public List<RequestResponse> post(Authentication auth, @Valid @RequestBody OrganizationNeed dto) {
        return requests.createForOrganization(auth.getName(), dto);
    }

    @PutMapping("/requests/{id}/cancel")
    public RequestResponse cancel(Authentication auth, @PathVariable Long id) {
        return requests.cancelForOrganization(auth.getName(), id);
    }

    @PutMapping("/requests/{id}/complete")
    public RequestResponse complete(Authentication auth, @PathVariable Long id) {
        return requests.completeForOrganization(auth.getName(), id);
    }
}
