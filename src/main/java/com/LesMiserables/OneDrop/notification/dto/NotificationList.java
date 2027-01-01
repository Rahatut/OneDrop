package com.LesMiserables.OneDrop.notification.dto;

import java.time.LocalDateTime;
import java.util.List;

public record NotificationList(long unread, List<Item> items) {

    public record Item(Long id, String message, LocalDateTime createdAt, boolean seen) {
    }
}
