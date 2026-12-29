package com.LesMiserables.OneDrop.request;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** Closes requests whose time has passed. Runs at startup, then every 15 minutes. */
@Service
public class RequestExpiryService {
    /** A matched request stays open this long, so the recipient can still confirm the donation. */
    static final int CONFIRMATION_DAYS = 3;

    private final RequestRepository requests;
    private final Clock clock;

    public RequestExpiryService(RequestRepository requests, Clock clock) {
        this.requests = requests;
        this.clock = clock;
    }

    @Scheduled(fixedRate = 15 * 60 * 1000)
    @Transactional
    public void expireOverdueRequests() {
        LocalDateTime now = LocalDateTime.now(clock);
        requests.moveOverdue(Status.PENDING, Status.EXPIRED, now);
        requests.moveOverdue(Status.MATCHED, Status.EXPIRED, now.minusDays(CONFIRMATION_DAYS));
    }
}
