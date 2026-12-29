package com.LesMiserables.OneDrop.request;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class RequestExpiryService {
    private final RequestRepository requests;

    public RequestExpiryService(RequestRepository requests) {
        this.requests = requests;
    }

    // Open requests past their deadline become EXPIRED. Runs at startup, then hourly.
    @Scheduled(fixedRate = 60 * 60 * 1000)
    @Transactional
    public void markExpiredRequests() {
        requests.findByStatusInAndRequiredByBefore(List.of(Status.PENDING, Status.MATCHED), LocalDateTime.now())
                .forEach(Request::expire);
    }
}
