package com.LesMiserables.OneDrop.user.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfile(@Size(max = 100) String city) {
}
