package com.LesMiserables.OneDrop.organization;

import com.LesMiserables.OneDrop.organization.dto.ActiveUpdate;
import com.LesMiserables.OneDrop.organization.dto.AdminOrganization;
import com.LesMiserables.OneDrop.organization.dto.CreateOrganization;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final OrganizationService service;

    public AdminController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping("/organizations")
    public List<AdminOrganization> all() {
        return service.all();
    }

    @PostMapping("/organizations")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminOrganization create(@Valid @RequestBody CreateOrganization dto) {
        return service.create(dto);
    }

    @PutMapping("/organizations/{id}/active")
    public AdminOrganization setActive(@PathVariable Long id, @Valid @RequestBody ActiveUpdate dto) {
        return service.setActive(id, dto.active());
    }

    @PutMapping("/organizations/{id}/code")
    public AdminOrganization newJoinCode(@PathVariable Long id) {
        return service.newJoinCode(id);
    }

    @DeleteMapping("/staff/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStaff(@PathVariable Long id) {
        service.removeStaff(id);
    }
}
