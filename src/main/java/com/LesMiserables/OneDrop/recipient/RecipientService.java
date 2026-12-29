package com.LesMiserables.OneDrop.recipient;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.recipient.dto.RecipientSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RecipientService {
    private final RecipientRepository recipients;

    public RecipientService(RecipientRepository recipients) {
        this.recipients = recipients;
    }

    public List<RecipientSummary> list() {
        return recipients.findAll().stream()
                .map(r -> new RecipientSummary(r.getId(), r.getUser().getFullName()))
                .toList();
    }

    public Recipient getByEmail(String email) {
        return recipients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Recipient profile not found"));
    }
}
