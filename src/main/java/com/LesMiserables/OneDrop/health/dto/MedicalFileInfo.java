package com.LesMiserables.OneDrop.health.dto;

import java.time.LocalDateTime;

public record MedicalFileInfo(Long id, String filename, String contentType, long size, LocalDateTime uploadedAt) {
}
