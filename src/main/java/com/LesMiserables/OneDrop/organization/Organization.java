package com.LesMiserables.OneDrop.organization;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** A hospital or blood bank. Only the administrator creates these. */
@Entity
@Table(name = "organizations")
public class Organization {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrganizationType type;

    @Column(nullable = false)
    private String name;

    private String address;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String phone;

    private double latitude;
    private double longitude;

    /** Staff sign up with this. */
    @Column(nullable = false, unique = true)
    private String joinCode;

    private boolean active;

    /** Units in stock per blood group. Only blood banks fill this in. */
    @ElementCollection
    @CollectionTable(name = "organization_stock", joinColumns = @JoinColumn(name = "organization_id"))
    @MapKeyColumn(name = "blood_type")
    @Column(name = "units")
    private Map<String, Integer> stock = new LinkedHashMap<>();

    private LocalDateTime stockUpdatedAt;

    protected Organization() {
    }

    public Organization(OrganizationType type, String name, String address, String city, String phone,
                        double latitude, double longitude, String joinCode) {
        this.type = type;
        this.name = name;
        this.address = address;
        this.city = city;
        this.phone = phone;
        this.latitude = latitude;
        this.longitude = longitude;
        this.joinCode = joinCode;
        this.active = true;
    }

    public void replaceStock(Map<String, Integer> units, LocalDateTime now) {
        stock.clear();
        stock.putAll(units);
        stockUpdatedAt = now;
    }

    public void changeJoinCode(String code) {
        joinCode = code;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public OrganizationType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public String getPhone() {
        return phone;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public String getJoinCode() {
        return joinCode;
    }

    public boolean isActive() {
        return active;
    }

    public Map<String, Integer> getStock() {
        return stock;
    }

    public LocalDateTime getStockUpdatedAt() {
        return stockUpdatedAt;
    }
}
