package com.LesMiserables.OneDrop.request.dto;

import com.LesMiserables.OneDrop.request.Urgency;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateRequest(
        @NotBlank @Size(max = 200) String patientName,
        @NotBlank String bloodType,
        @NotBlank @Size(max = 200) String hospital,
        @NotBlank @Size(max = 200) String city,
        @NotBlank String contactNumber,
        @NotNull Urgency urgency,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull LocalDateTime requiredBy) {
}
