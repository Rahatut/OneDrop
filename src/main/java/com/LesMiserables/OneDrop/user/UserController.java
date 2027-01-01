package com.LesMiserables.OneDrop.user;

import com.LesMiserables.OneDrop.user.dto.ProfileResponse;
import com.LesMiserables.OneDrop.user.dto.UpdateProfile;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public ProfileResponse me(Authentication auth) {
        return service.profile(auth.getName());
    }

    @PutMapping("/me")
    public ProfileResponse update(Authentication auth, @Valid @RequestBody UpdateProfile dto) {
        return service.updateCity(auth.getName(), dto.city());
    }
}
