package com.LesMiserables.OneDrop.health.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Every field is optional. */
public record HealthProfileData(
        LocalDate dateOfBirth,
        @DecimalMin("20") @DecimalMax("300") Double weightKg,
        @DecimalMin("3") @DecimalMax("25") Double hemoglobin,
        @Pattern(regexp = "|\\d{2,3}/\\d{2,3}", message = "write it like 120/80") String bloodPressure,
        LocalDate lastCheckup,
        @Size(max = 500) String conditions,
        @Size(max = 500) String medications,
        @Size(max = 500) String allergies) {
}
