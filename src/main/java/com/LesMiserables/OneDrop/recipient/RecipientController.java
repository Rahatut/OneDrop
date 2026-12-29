package com.LesMiserables.OneDrop.recipient;

import com.LesMiserables.OneDrop.recipient.dto.RecipientSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recipients")
public class RecipientController {
    private final RecipientService service;

    public RecipientController(RecipientService service) {
        this.service = service;
    }

    @GetMapping
    public List<RecipientSummary> list() {
        return service.list();
    }
}
