package com.LesMiserables.OneDrop.request.dto;

import com.LesMiserables.OneDrop.health.dto.HealthSummary;
import com.LesMiserables.OneDrop.request.RequesterType;
import com.LesMiserables.OneDrop.request.Status;
import com.LesMiserables.OneDrop.request.Urgency;
import com.LesMiserables.OneDrop.trust.TrustScore;

import java.time.LocalDateTime;

/** What the API returns for a request. What is filled in depends on who is looking. */
public record RequestResponse(
        Long id,
        RequesterType requesterType,
        String requesterName,
        String patientName,
        String bloodType,
        String hospital,
        String city,
        Urgency urgency,
        Double latitude,
        Double longitude,
        LocalDateTime requiredBy,
        LocalDateTime createdAt,
        LocalDateTime fulfilledAt,
        Status status,
        String donorName,
        String donorPhone,
        String contactNumber,
        Double distanceKm,
        TrustScore requesterTrust,
        TrustScore donorTrust,
        HealthSummary requesterHealth,
        HealthSummary donorHealth) {
}
