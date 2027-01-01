package com.LesMiserables.OneDrop.health;

import com.LesMiserables.OneDrop.health.dto.HealthProfileData;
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

/** Self-reported medical details. Nobody checks them. */
@Entity
@Table(name = "health_profiles")
public class HealthProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    private LocalDate dateOfBirth;
    private Double weightKg;
    private Double hemoglobin;
    private String bloodPressure;
    private LocalDate lastCheckup;

    @Column(length = 500)
    private String conditions;
    @Column(length = 500)
    private String medications;
    @Column(length = 500)
    private String allergies;

    protected HealthProfile() {
    }

    public HealthProfile(User user) {
        this.user = user;
    }

    public void update(HealthProfileData data) {
        dateOfBirth = data.dateOfBirth();
        weightKg = data.weightKg();
        hemoglobin = data.hemoglobin();
        bloodPressure = blankToNull(data.bloodPressure());
        lastCheckup = data.lastCheckup();
        conditions = blankToNull(data.conditions());
        medications = blankToNull(data.medications());
        allergies = blankToNull(data.allergies());
    }

    public HealthProfileData data() {
        return new HealthProfileData(dateOfBirth, weightKg, hemoglobin, bloodPressure, lastCheckup,
                conditions, medications, allergies);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
