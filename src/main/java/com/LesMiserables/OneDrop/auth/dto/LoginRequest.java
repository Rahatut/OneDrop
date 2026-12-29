package com.LesMiserables.OneDrop.auth.dto;

import com.LesMiserables.OneDrop.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password,
        @NotNull Role role) {
}
