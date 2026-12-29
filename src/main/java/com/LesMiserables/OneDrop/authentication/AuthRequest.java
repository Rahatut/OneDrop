package com.LesMiserables.OneDrop.authentication;

import com.LesMiserables.OneDrop.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AuthRequest(
        @NotBlank String email,
        @NotBlank String password,
        @NotNull Role role) {
}
