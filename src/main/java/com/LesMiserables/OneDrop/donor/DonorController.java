package com.LesMiserables.OneDrop.donor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/donors")
public class DonorController {
    private final DonorRepository donors;

    public DonorController(DonorRepository donors) {
        this.donors = donors;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<DonorSummary> list() {
        return donors.findAll().stream().map(DonorSummary::of).toList();
    }
}
