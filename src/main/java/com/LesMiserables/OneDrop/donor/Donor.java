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
    private static final int DAYS_BETWEEN_DONATIONS = 90;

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

    public boolean isEligibleToDonate() {
        return !LocalDate.now().isBefore(nextEligibleDate());
    }

    /** First day on which more than 90 days have passed since the last donation. */
    public LocalDate nextEligibleDate() {
        return lastDonationDate == null ? LocalDate.now() : lastDonationDate.plusDays(DAYS_BETWEEN_DONATIONS + 1);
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

    public void setLastDonationDate(LocalDate lastDonationDate) {
        this.lastDonationDate = lastDonationDate;
    }

    public User getUser() {
        return user;
    }
}
