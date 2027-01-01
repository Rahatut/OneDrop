package com.LesMiserables.OneDrop.donor.dto;

import com.LesMiserables.OneDrop.donor.Donor;

import com.LesMiserables.OneDrop.trust.TrustScore;

import java.time.LocalDate;

public record DonorSummary(Long id, String name, String bloodType, LocalDate lastDonationDate, boolean eligibleToDonate,
                          TrustScore trust) {
    public static DonorSummary of(Donor donor, LocalDate today, TrustScore trust) {
        return new DonorSummary(
                donor.getId(),
                donor.getUser().getFullName(),
                donor.getBloodType(),
                donor.getLastDonationDate(),
                donor.isEligibleOn(today),
                trust);
    }
}
