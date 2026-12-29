package com.LesMiserables.OneDrop.donor.dto;

import com.LesMiserables.OneDrop.donor.Donor;

import java.time.LocalDate;

public record DonorSummary(Long id, String name, String bloodType, LocalDate lastDonationDate, boolean eligibleToDonate) {
    public static DonorSummary of(Donor donor, LocalDate today) {
        return new DonorSummary(
                donor.getId(),
                donor.getUser().getFullName(),
                donor.getBloodType(),
                donor.getLastDonationDate(),
                donor.isEligibleOn(today));
    }
}
