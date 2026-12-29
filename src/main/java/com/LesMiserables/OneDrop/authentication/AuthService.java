package com.LesMiserables.OneDrop.authentication;

import com.LesMiserables.OneDrop.common.ApiException;
import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.recipient.Recipient;
import com.LesMiserables.OneDrop.recipient.RecipientRepository;
import com.LesMiserables.OneDrop.user.Role;
import com.LesMiserables.OneDrop.user.User;
import com.LesMiserables.OneDrop.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final DonorRepository donors;
    private final RecipientRepository recipients;
    private final PasswordEncoder passwordEncoder;
    private final JWTUtil jwtUtil;

    public AuthService(UserRepository users, DonorRepository donors, RecipientRepository recipients,
                       PasswordEncoder passwordEncoder, JWTUtil jwtUtil) {
        this.users = users;
        this.donors = donors;
        this.recipients = recipients;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // One transaction, so a failure never leaves a user without a donor/recipient row.
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Role role = request.role();
        if (role == Role.ADMIN) {
            throw ApiException.forbidden("Cannot register as ADMIN");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String phone = request.phone().trim();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        if (users.existsByPhone(phone)) {
            throw ApiException.conflict("An account with this phone number already exists");
        }

        User user = users.save(new User(
                email, passwordEncoder.encode(request.password()), role, request.fullName().trim(), phone));

        if (role == Role.DONOR || role == Role.BOTH) {
            BloodType bloodType = BloodType.fromLabel(request.bloodType())
                    .orElseThrow(() -> ApiException.badRequest("A valid blood type is required for donors"));
            donors.save(new Donor(user, bloodType.label(), request.lastDonationDate()));
        }
        if (role == Role.RECIPIENT || role == Role.BOTH) {
            recipients.save(new Recipient(user));
        }

        // A BOTH account starts as a donor; it can log in as either afterwards.
        Role sessionRole = role == Role.BOTH ? Role.DONOR : role;
        return new AuthResponse(jwtUtil.generateToken(user.getEmail(), sessionRole.name()));
    }

    public AuthResponse login(AuthRequest request) {
        // The same message for both failures, so the API does not reveal which emails exist.
        User user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        Role requested = request.role();
        boolean allowed = (requested == Role.DONOR || requested == Role.RECIPIENT)
                && (user.getRole() == requested || user.getRole() == Role.BOTH);
        if (!allowed) {
            throw ApiException.forbidden("This account is not registered as " + requested.name());
        }
        return new AuthResponse(jwtUtil.generateToken(user.getEmail(), requested.name()));
    }
}
