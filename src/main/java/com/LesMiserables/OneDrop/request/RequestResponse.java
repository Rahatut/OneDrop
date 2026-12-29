package com.LesMiserables.OneDrop.request;

import java.time.LocalDateTime;

/**
 * What the API returns for a request. Phone numbers are filled in only for the two people in a
 * match (and the recipient who owns the request).
 */
public record RequestResponse(
        Long id,
        String recipientName,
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
        Double distanceKm) {

    /** For the recipient who owns the request. */
    public static RequestResponse forRecipient(Request r) {
        String donorPhone = r.getMatchedDonor() == null ? null : r.getMatchedDonor().getUser().getPhone();
        return build(r, donorPhone, r.getContactNumber(), null);
    }

    /** For the donor matched to the request. */
    public static RequestResponse forMatchedDonor(Request r) {
        return build(r, null, r.getContactNumber(), null);
    }

    /** For donors browsing open requests: no phone numbers. */
    public static RequestResponse forBrowsing(Request r, Double distanceKm) {
        return build(r, null, null, distanceKm);
    }

    private static RequestResponse build(Request r, String donorPhone, String contactNumber, Double distanceKm) {
        return new RequestResponse(
                r.getId(),
                r.getRecipient().getUser().getFullName(),
                r.getPatientName(),
                r.getBloodType(),
                r.getHospital(),
                r.getCity(),
                r.getUrgency(),
                r.getLatitude(),
                r.getLongitude(),
                r.getRequiredBy(),
                r.getCreatedAt(),
                r.getFulfilledAt(),
                r.getStatus(),
                r.getMatchedDonor() == null ? null : r.getMatchedDonor().getUser().getFullName(),
                donorPhone,
                contactNumber,
                distanceKm);
    }
}
