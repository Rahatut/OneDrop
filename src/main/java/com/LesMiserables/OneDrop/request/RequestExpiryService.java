package com.LesMiserables.OneDrop.request;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Closes requests, and any match on them, once the needed day is over. */
@Service
public class RequestExpiryService {
    private final RequestRepository requests;
    private final RequestAlerts alerts;
    private final Clock clock;

    public RequestExpiryService(RequestRepository requests, RequestAlerts alerts, Clock clock) {
        this.requests = requests;
        this.alerts = alerts;
        this.clock = clock;
    }

    // Also runs at startup, which catches up after a free Render service has been asleep.
    @Scheduled(fixedRate = 5 * 60 * 1000)
    @Transactional
    public void expireOverdueRequests() {
        LocalDateTime now = LocalDateTime.now(clock);
        for (Request request : requests.lockOverdue(List.of(Status.PENDING, Status.MATCHED), now)) {
            boolean matched = request.getStatus() == Status.MATCHED;
            request.expire();
            if (matched) {
                alerts.matchExpired(request);
            } else {
                alerts.unmatchedExpired(request);
            }
        }
    }
}
