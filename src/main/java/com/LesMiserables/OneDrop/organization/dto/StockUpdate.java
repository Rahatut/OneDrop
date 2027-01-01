package com.LesMiserables.OneDrop.organization.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

/** Units per blood group, for example {"O-": 2, "A+": 10}. Groups left out count as zero. */
public record StockUpdate(@NotNull Map<String, Integer> units) {
}
