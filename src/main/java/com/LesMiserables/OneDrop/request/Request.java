package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.common.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.recipient.Recipient;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "requests")
public class Request {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Recipient recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "donor_id")
    private Donor matchedDonor;

    @Column(nullable = false)
    private String patientName;

    @Column(nullable = false)
    private String bloodType;

    // These are nullable so that Hibernate can add them to a table that already has rows.
    private String hospital;
    private String city;
    private String contactNumber;
    @Enumerated(EnumType.STRING)
    private Urgency urgency;
    private LocalDateTime fulfilledAt;

    private Double latitude;
    private Double longitude;

    @Column(nullable = false)
    private LocalDateTime requiredBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected Request() {
    }

    public Request(Recipient recipient, String patientName, String bloodType, String hospital, String city,
                   String contactNumber, Urgency urgency, double latitude, double longitude,
                   LocalDateTime requiredBy) {
        this.recipient = recipient;
        this.patientName = patientName;
        this.bloodType = bloodType;
        this.hospital = hospital;
        this.city = city;
        this.contactNumber = contactNumber;
        this.urgency = urgency;
        this.latitude = latitude;
        this.longitude = longitude;
        this.requiredBy = requiredBy;
        this.status = Status.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    // ----- state changes -----

    public void accept(Donor donor) {
        requireStatus(Status.PENDING, "Only pending requests can be accepted");
        matchedDonor = donor;
        status = Status.MATCHED;
    }

    public void withdraw() {
        requireStatus(Status.MATCHED, "Only matched requests can be withdrawn from");
        matchedDonor = null;
        status = Status.PENDING;
    }

    public void fulfil() {
        requireStatus(Status.MATCHED, "Only matched requests can be marked fulfilled");
        status = Status.FULFILLED;
        fulfilledAt = LocalDateTime.now();
        matchedDonor.setLastDonationDate(LocalDate.now());
    }

    public void cancel() {
        requireOpen();
        matchedDonor = null;
        status = Status.CANCELLED;
    }

    public void reschedule(LocalDateTime newRequiredBy) {
        requireOpen();
        requiredBy = newRequiredBy;
    }

    public void expire() {
        status = Status.EXPIRED;
    }

    private void requireStatus(Status expected, String message) {
        if (status != expected) {
            throw ApiException.badRequest(message);
        }
    }

    private void requireOpen() {
        if (status != Status.PENDING && status != Status.MATCHED) {
            throw ApiException.badRequest("This request is already closed");
        }
    }

    // ----- getters -----

    public Long getId() {
        return id;
    }

    public Recipient getRecipient() {
        return recipient;
    }

    public Donor getMatchedDonor() {
        return matchedDonor;
    }

    public String getPatientName() {
        return patientName;
    }

    public String getBloodType() {
        return bloodType;
    }

    public String getHospital() {
        return hospital;
    }

    public String getCity() {
        return city;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public Urgency getUrgency() {
        return urgency;
    }

    public LocalDateTime getFulfilledAt() {
        return fulfilledAt;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public LocalDateTime getRequiredBy() {
        return requiredBy;
    }

    public Status getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
