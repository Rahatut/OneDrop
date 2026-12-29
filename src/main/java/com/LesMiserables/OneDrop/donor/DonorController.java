package com.LesMiserables.OneDrop.donor;

import com.LesMiserables.OneDrop.donor.dto.DonorSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/donors")
public class DonorController {
    private final DonorService service;

    public DonorController(DonorService service) {
        this.service = service;
    }

    @GetMapping
    public List<DonorSummary> list() {
        return service.list();
    }
}
