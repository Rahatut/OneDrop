package com.LesMiserables.OneDrop.notification;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.notification.dto.NotificationList;
import com.LesMiserables.OneDrop.user.User;
import com.LesMiserables.OneDrop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** In-app alerts. A message is saved in the same transaction as the change it reports. */
@Service
@Transactional
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserRepository users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    public void send(User user, String message) {
        notifications.save(new Notification(user, message, LocalDateTime.now(clock)));
    }

    @Transactional(readOnly = true)
    public NotificationList list(String email) {
        var items = notifications.findTop30ByUser_EmailIgnoreCaseOrderByIdDesc(email).stream()
                .map(n -> new NotificationList.Item(n.getId(), n.getMessage(), n.getCreatedAt(), n.isSeen()))
                .toList();
        return new NotificationList(notifications.countByUser_EmailIgnoreCaseAndSeenFalse(email), items);
    }

    /** Marks everything up to the newest one the user was shown, so later arrivals stay unread. */
    public void markSeen(String email, Long upTo) {
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Account not found"));
        notifications.markSeen(user.getId(), upTo);
    }
}
