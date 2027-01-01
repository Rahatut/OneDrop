package com.LesMiserables.OneDrop.health.dto;

import java.time.LocalDate;
import java.time.Period;

/** What the other side of an active match may see: age instead of birth date, and no files. */
public record HealthSummary(
        Integer age,
        Double weightKg,
        Double hemoglobin,
        String bloodPressure,
        LocalDate lastCheckup,
        String conditions,
        String medications,
        String allergies) {

    /** Returns null when nothing has been filled in. */
    public static HealthSummary of(HealthProfileData d, LocalDate today) {
        HealthSummary summary = new HealthSummary(
                d.dateOfBirth() == null ? null : Period.between(d.dateOfBirth(), today).getYears(),
                d.weightKg(), d.hemoglobin(), d.bloodPressure(), d.lastCheckup(),
                d.conditions(), d.medications(), d.allergies());
        boolean empty = summary.age == null && d.weightKg() == null && d.hemoglobin() == null
                && d.bloodPressure() == null && d.lastCheckup() == null && d.conditions() == null
                && d.medications() == null && d.allergies() == null;
        return empty ? null : summary;
    }
}
