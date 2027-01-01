package com.LesMiserables.OneDrop.organization.dto;

import com.LesMiserables.OneDrop.organization.OrganizationType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrganization(
        @NotNull OrganizationType type,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 200) String address,
        @NotBlank @Size(max = 200) String city,
        @NotBlank String phone,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {
}
