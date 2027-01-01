package com.LesMiserables.OneDrop.organization.dto;

import java.util.List;

public record AdminOrganization(OrganizationSummary details, String joinCode, boolean active, List<StaffMember> staff) {

    public record StaffMember(Long id, String name, String email, String phone) {
    }
}
