package com.LesMiserables.OneDrop.donor;

import com.LesMiserables.OneDrop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "donors")
public class Donor {
    private static final int REST_DAYS = 90;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String bloodType;

    private LocalDate lastDonationDate;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    protected Donor() {
    }

    public Donor(User user, String bloodType, LocalDate lastDonationDate) {
        this.user = user;
        this.bloodType = bloodType;
        this.lastDonationDate = lastDonationDate;
    }

    /** A donor may give again once more than 90 days have passed. */
    public boolean isEligibleOn(LocalDate day) {
        return lastDonationDate == null || day.isAfter(lastDonationDate.plusDays(REST_DAYS));
    }

    /** The first day this donor may give, or today if that has already arrived. */
    public LocalDate nextEligibleDate(LocalDate today) {
        return isEligibleOn(today) ? today : lastDonationDate.plusDays(REST_DAYS + 1);
    }

    public void recordDonation(LocalDate day) {
        lastDonationDate = day;
    }

    public Long getId() {
        return id;
    }

    public String getBloodType() {
        return bloodType;
    }

    public LocalDate getLastDonationDate() {
        return lastDonationDate;
    }

    public User getUser() {
        return user;
    }
}
