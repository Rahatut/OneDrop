package com.LesMiserables.OneDrop.recipient.dto;

import com.LesMiserables.OneDrop.trust.TrustScore;

public record RecipientSummary(Long id, String name, TrustScore trust) {
}
