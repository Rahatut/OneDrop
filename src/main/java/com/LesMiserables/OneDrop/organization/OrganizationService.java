package com.LesMiserables.OneDrop.organization;

import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Phone;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.organization.dto.AdminOrganization;
import com.LesMiserables.OneDrop.organization.dto.CreateOrganization;
import com.LesMiserables.OneDrop.organization.dto.OrganizationSummary;
import com.LesMiserables.OneDrop.request.RequestService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class OrganizationService {
    private static final int MAX_UNITS = 100_000;

    private final OrganizationRepository organizations;
    private final StaffRepository staff;
    private final StaffService staffService;
    private final RequestService requestService;
    private final Clock clock;

    public OrganizationService(OrganizationRepository organizations, StaffRepository staff,
                               StaffService staffService, RequestService requestService, Clock clock) {
        this.organizations = organizations;
        this.staff = staff;
        this.staffService = staffService;
        this.requestService = requestService;
        this.clock = clock;
    }

    // ----- everyone -----

    @Transactional(readOnly = true)
    public List<OrganizationSummary> directory() {
        return organizations.findByActiveTrueOrderByNameAsc().stream().map(OrganizationSummary::of).toList();
    }

    // ----- staff -----

    @Transactional(readOnly = true)
    public OrganizationSummary ownOrganization(String email) {
        return OrganizationSummary.of(staffService.getActiveByEmail(email).getOrganization());
    }

    public OrganizationSummary updateStock(String email, Map<String, Integer> units) {
        Organization organization = staffService.getActiveByEmail(email).getOrganization();
        if (organization.getType() != OrganizationType.BLOOD_BANK) {
            throw ApiException.badRequest("Only blood banks keep a stock list");
        }
        Map<String, Integer> clean = new LinkedHashMap<>();
        units.forEach((label, count) -> {
            BloodType type = BloodType.fromLabel(label)
                    .orElseThrow(() -> ApiException.badRequest("Unknown blood type"));
            if (count == null || count < 0 || count > MAX_UNITS) {
                throw ApiException.badRequest("Units must be between 0 and " + MAX_UNITS);
            }
            clean.put(type.label(), count);
        });
        organization.replaceStock(clean, LocalDateTime.now(clock));
        return OrganizationSummary.of(organization);
    }

    // ----- administrator -----

    @Transactional(readOnly = true)
    public List<AdminOrganization> all() {
        return organizations.findAllByOrderByNameAsc().stream().map(this::forAdmin).toList();
    }

    public AdminOrganization create(CreateOrganization dto) {
        String address = dto.address() == null ? "" : dto.address().trim();
        Organization organization = new Organization(dto.type(), dto.name().trim(), address, dto.city().trim(),
                Phone.normalize(dto.phone()), dto.latitude(), dto.longitude(), JoinCode.next());
        return forAdmin(organizations.save(organization));
    }

    /** Switching an organization off also cancels its open needs. */
    public AdminOrganization setActive(Long id, boolean active) {
        Organization organization = get(id);
        organization.setActive(active);
        if (!active) {
            requestService.cancelAllFor(organization);
        }
        return forAdmin(organization);
    }

    /** Use when a code has leaked: the old one stops working for new sign-ups. */
    public AdminOrganization newJoinCode(Long id) {
        Organization organization = get(id);
        organization.changeJoinCode(JoinCode.next());
        return forAdmin(organization);
    }

    public void removeStaff(Long staffId) {
        Staff member = staff.findById(staffId).orElseThrow(() -> ApiException.notFound("Staff member not found"));
        staff.delete(member);
    }

    private Organization get(Long id) {
        return organizations.findById(id).orElseThrow(() -> ApiException.notFound("Organization not found"));
    }

    private AdminOrganization forAdmin(Organization organization) {
        List<AdminOrganization.StaffMember> members = staff.findByOrganization_Id(organization.getId()).stream()
                .map(s -> new AdminOrganization.StaffMember(s.getId(), s.getUser().getFullName(),
                        s.getUser().getEmail(), s.getUser().getPhone()))
                .toList();
        return new AdminOrganization(OrganizationSummary.of(organization), organization.getJoinCode(),
                organization.isActive(), members);
    }
}
