package com.LesMiserables.OneDrop.trust;

import com.LesMiserables.OneDrop.request.RequestRepository;
import com.LesMiserables.OneDrop.request.Status;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Service
@Transactional(readOnly = true)
public class TrustService {
    private final RequestRepository requests;

    public TrustService(RequestRepository requests) {
        this.requests = requests;
    }

    /** Scores by user id, for lists. Look ids up with the returned function. */
    public Function<Long, TrustScore> scores() {
        Map<Long, Long> donations = byUser(requests.countByDonorUser(Status.FULFILLED));
        Map<Long, Long> received = byUser(requests.countByRecipientUser(Status.FULFILLED));
        return userId -> TrustScore.of(donations.getOrDefault(userId, 0L), received.getOrDefault(userId, 0L));
    }

    public TrustScore forUser(Long userId) {
        return scores().apply(userId);
    }

    private static Map<Long, Long> byUser(List<Object[]> rows) {
        Map<Long, Long> counts = new HashMap<>();
        rows.forEach(row -> counts.put((Long) row[0], (Long) row[1]));
        return counts;
    }
}
