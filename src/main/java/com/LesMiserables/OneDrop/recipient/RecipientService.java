package com.LesMiserables.OneDrop.recipient;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.recipient.dto.RecipientSummary;
import com.LesMiserables.OneDrop.trust.TrustService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RecipientService {
    private final RecipientRepository recipients;

    private final TrustService trust;

    public RecipientService(RecipientRepository recipients, TrustService trust) {
        this.trust = trust;
        this.recipients = recipients;
    }

    public List<RecipientSummary> list() {
        var scores = trust.scores();
        return recipients.findAll().stream()
                .map(r -> new RecipientSummary(r.getId(), r.getUser().getFullName(), scores.apply(r.getUser().getId())))
                .toList();
    }

    public Recipient getByEmail(String email) {
        return recipients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Recipient profile not found"));
    }
}
