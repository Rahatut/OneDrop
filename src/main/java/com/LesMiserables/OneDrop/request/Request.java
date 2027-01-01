package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.organization.Organization;
import com.LesMiserables.OneDrop.organization.OrganizationType;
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

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * A request for blood, from a person or an organization. All changes of state go through the methods below:
 * PENDING -> MATCHED -> FULFILLED, with CANCELLED and EXPIRED as the other ways to close.
 */
@Entity
@Table(name = "requests")
public class Request {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Exactly one of recipient and organization is set: who is asking for the blood.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id")
    private Recipient recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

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

    /** A need posted by a person. */
    public Request(Recipient recipient, String patientName, BloodType bloodType, String hospital, String city,
                   String contactNumber, Urgency urgency, double latitude, double longitude,
                   LocalDateTime requiredBy, LocalDateTime now) {
        this(patientName, bloodType, hospital, city, contactNumber, urgency, latitude, longitude, requiredBy, now);
        this.recipient = recipient;
    }

    /** A need posted by a hospital or blood bank, at its own address. */
    public Request(Organization organization, String patientName, BloodType bloodType, String contactNumber,
                   Urgency urgency, LocalDateTime requiredBy, LocalDateTime now) {
        this(patientName, bloodType, organization.getName(), organization.getCity(), contactNumber, urgency,
                organization.getLatitude(), organization.getLongitude(), requiredBy, now);
        this.organization = organization;
    }

    private Request(String patientName, BloodType bloodType, String hospital, String city, String contactNumber,
                    Urgency urgency, double latitude, double longitude, LocalDateTime requiredBy, LocalDateTime now) {
        checkDeadline(urgency, requiredBy, now);
        this.patientName = patientName;
        this.bloodType = bloodType.label();
        this.hospital = hospital;
        this.city = city;
        this.contactNumber = contactNumber;
        this.urgency = urgency;
        this.latitude = latitude;
        this.longitude = longitude;
        this.requiredBy = requiredBy;
        this.status = Status.PENDING;
        this.createdAt = now;
    }

    // ----- state changes -----

    public void accept(Donor donor, LocalDateTime now) {
        requireStatus(Status.PENDING, "This request is no longer open");
        if (requiredBy.isBefore(now)) {
            throw ApiException.badRequest("This request has expired");
        }
        if (!donor.isEligibleOn(now.toLocalDate())) {
            throw ApiException.badRequest("You can donate again from " + donor.nextEligibleDate(now.toLocalDate()));
        }
        if (!canBeServedBy(donor)) {
            throw ApiException.badRequest("Your blood type is not compatible with this request");
        }
        if (isOwnedBy(donor)) {
            throw ApiException.badRequest("You cannot accept your own request");
        }
        matchedDonor = donor;
        status = Status.MATCHED;
    }

    /** The matched donor steps back and the request opens up again. */
    public void withdraw(Donor donor) {
        if (matchedDonor == null || !Objects.equals(matchedDonor.getId(), donor.getId())) {
            throw ApiException.forbidden("You are not matched to this request");
        }
        requireStatus(Status.MATCHED, "Only matched requests can be withdrawn from");
        matchedDonor = null;
        status = Status.PENDING;
    }

    public void fulfil(LocalDateTime now) {
        requireStatus(Status.MATCHED, "Only matched requests can be marked as donated");
        if (requiredBy.isBefore(now)) {
            throw ApiException.badRequest("The day the blood was needed has passed, so this match has expired");
        }
        status = Status.FULFILLED;
        fulfilledAt = now;
        matchedDonor.recordDonation(now.toLocalDate());
    }

    /** Called once the needed day is over: an unconfirmed match ends along with the request. */
    public void expire() {
        requireOpen();
        status = Status.EXPIRED;
    }

    // The donor stays on a cancelled request, so they can see what happened to it.
    public void cancel() {
        requireOpen();
        status = Status.CANCELLED;
    }

    public void reschedule(LocalDateTime newRequiredBy, LocalDateTime now) {
        requireOpen();
        if (status == Status.MATCHED && requiredBy.isBefore(now)) {
            throw ApiException.badRequest("This match has expired");
        }
        checkDeadline(urgency, newRequiredBy, now);
        requiredBy = newRequiredBy;
    }

    // ----- questions -----

    public boolean isOpenForDonors(LocalDateTime now) {
        return status == Status.PENDING && !requiredBy.isBefore(now);
    }

    public boolean canBeServedBy(Donor donor) {
        var from = BloodType.fromLabel(donor.getBloodType());
        var to = BloodType.fromLabel(bloodType);
        return from.isPresent() && to.isPresent() && from.get().canDonateTo(to.get());
    }

    /** True when the donor and the recipient are the same person (a BOTH account). */
    public boolean isOwnedBy(Donor donor) {
        return recipient != null && recipient.getUser().getEmail().equalsIgnoreCase(donor.getUser().getEmail());
    }

    /** Phone numbers are shared only while a match stands or after it succeeded. */
    public boolean sharesContacts() {
        return matchedDonor != null && (status == Status.MATCHED || status == Status.FULFILLED);
    }

    private static void checkDeadline(Urgency urgency, LocalDateTime requiredBy, LocalDateTime now) {
        if (!requiredBy.isAfter(now)) {
            throw ApiException.badRequest("The required date must be in the future");
        }
        long daysAhead = ChronoUnit.DAYS.between(now.toLocalDate(), requiredBy.toLocalDate());
        if (urgency != null && daysAhead > urgency.maxDaysAhead()) {
            throw ApiException.badRequest("That date is too far off for " + urgency.name().toLowerCase() + " urgency");
        }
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

    public Organization getOrganization() {
        return organization;
    }

    public RequesterType getRequesterType() {
        if (organization == null) {
            return RequesterType.INDIVIDUAL;
        }
        return organization.getType() == OrganizationType.HOSPITAL ? RequesterType.HOSPITAL : RequesterType.BLOOD_BANK;
    }

    public String getRequesterName() {
        return organization != null ? organization.getName() : recipient.getUser().getFullName();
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
