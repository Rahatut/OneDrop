package com.LesMiserables.OneDrop.user.dto;

import java.time.LocalDate;

public record ProfileResponse(
        String fullName,
        String email,
        String phone,
        String bloodType,
        LocalDate lastDonationDate,
        Boolean eligibleToDonate,
        LocalDate nextEligibleDate) {
}
