package com.LesMiserables.OneDrop.request.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record RescheduleRequest(@NotNull LocalDateTime requiredBy) {
}
