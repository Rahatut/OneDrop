package com.LesMiserables.OneDrop.recipient;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recipients")
public class RecipientController {

    public record RecipientSummary(Long id, String name) {
    }

    private final RecipientRepository recipients;

    public RecipientController(RecipientRepository recipients) {
        this.recipients = recipients;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<RecipientSummary> list() {
        return recipients.findAll().stream()
                .map(r -> new RecipientSummary(r.getId(), r.getUser().getFullName()))
                .toList();
    }
}
