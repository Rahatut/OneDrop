package com.LesMiserables.OneDrop.request.dto;

import com.LesMiserables.OneDrop.request.Urgency;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** What staff post. The place is the organization's own, and the contact number defaults to its phone. */
public record OrganizationNeed(
        @NotBlank String bloodType,
        @NotNull Urgency urgency,
        @NotNull LocalDateTime requiredBy,
        @Size(max = 200) String patientName,
        String contactNumber,
        @Min(1) @Max(10) Integer donorsNeeded) {
}
