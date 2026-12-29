package com.LesMiserables.OneDrop.request;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import com.LesMiserables.OneDrop.request.dto.CreateRequest;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import com.LesMiserables.OneDrop.request.dto.RescheduleRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
    private final RequestService service;

    public RequestController(RequestService service) {
        this.service = service;
    }

    // ----- recipient -----

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse create(Authentication auth, @Valid @RequestBody CreateRequest dto) {
        return service.create(auth.getName(), dto);
    }

    @GetMapping("/mine")
    public List<RequestResponse> mine(Authentication auth) {
        return service.mine(auth.getName());
    }

    @PutMapping("/{id}")
    public RequestResponse reschedule(Authentication auth, @PathVariable Long id,
                                      @Valid @RequestBody RescheduleRequest dto) {
        return service.reschedule(auth.getName(), id, dto.requiredBy());
    }

    @PutMapping("/{id}/cancel")
    public RequestResponse cancel(Authentication auth, @PathVariable Long id) {
        return service.cancel(auth.getName(), id);
    }

    @PutMapping("/{id}/complete")
    public RequestResponse complete(Authentication auth, @PathVariable Long id) {
        return service.complete(auth.getName(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        service.delete(auth.getName(), id);
    }

    // ----- donor -----

    @GetMapping("/available")
    public List<RequestResponse> available(Authentication auth,
                                           @RequestParam(required = false) Double latitude,
                                           @RequestParam(required = false) Double longitude,
                                           @RequestParam(defaultValue = "50") double radiusKm) {
        return service.available(auth.getName(), latitude, longitude, radiusKm);
    }

    @GetMapping("/donor/upcoming")
    public List<RequestResponse> upcoming(Authentication auth) {
        return service.upcoming(auth.getName());
    }

    @GetMapping("/donor/history")
    public List<RequestResponse> history(Authentication auth) {
        return service.history(auth.getName());
    }

    @PutMapping("/{id}/accept")
    public RequestResponse accept(Authentication auth, @PathVariable Long id) {
        return service.accept(auth.getName(), id);
    }

    @PutMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(Authentication auth, @PathVariable Long id) {
        service.withdraw(auth.getName(), id);
    }
}
