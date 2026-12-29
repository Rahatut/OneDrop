package com.LesMiserables.OneDrop.authentication;

import com.LesMiserables.OneDrop.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String password,
        @NotBlank String fullName,
        @NotNull Role role,
        @NotBlank String phone,
        String bloodType,                       // required for donors only
        @PastOrPresent LocalDate lastDonationDate) {
}
