package com.LesMiserables.OneDrop.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record CreateRequest(
        @NotBlank String patientName,
        @NotBlank String bloodType,
        @NotBlank String hospital,
        @NotBlank String city,
        @NotBlank String contactNumber,
        @NotNull Urgency urgency,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull @Future LocalDateTime requiredBy) {
}
