package com.LesMiserables.OneDrop.organization.dto;

import com.LesMiserables.OneDrop.organization.Organization;
import com.LesMiserables.OneDrop.organization.OrganizationType;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** What any signed-in user can see. The join code is never part of it. */
public record OrganizationSummary(
        Long id,
        OrganizationType type,
        String name,
        String address,
        String city,
        String phone,
        double latitude,
        double longitude,
        Map<String, Integer> stock,
        LocalDateTime stockUpdatedAt) {

    public static OrganizationSummary of(Organization o) {
        return new OrganizationSummary(o.getId(), o.getType(), o.getName(), o.getAddress(), o.getCity(), o.getPhone(),
                o.getLatitude(), o.getLongitude(), new LinkedHashMap<>(o.getStock()), o.getStockUpdatedAt());
    }
}
