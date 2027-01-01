package com.LesMiserables.OneDrop.auth;

import com.LesMiserables.OneDrop.auth.dto.AuthResponse;
import com.LesMiserables.OneDrop.auth.dto.LoginRequest;
import com.LesMiserables.OneDrop.auth.dto.RegisterRequest;
import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Phone;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.organization.Organization;
import com.LesMiserables.OneDrop.organization.OrganizationRepository;
import com.LesMiserables.OneDrop.organization.Staff;
import com.LesMiserables.OneDrop.organization.StaffRepository;
import com.LesMiserables.OneDrop.recipient.Recipient;
import com.LesMiserables.OneDrop.recipient.RecipientRepository;
import com.LesMiserables.OneDrop.security.JwtService;
import com.LesMiserables.OneDrop.user.Role;
import com.LesMiserables.OneDrop.user.User;
import com.LesMiserables.OneDrop.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

@Service
public class AuthService {
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final DonorRepository donors;
    private final RecipientRepository recipients;
    private final OrganizationRepository organizations;
    private final StaffRepository staff;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(UserRepository users, DonorRepository donors, RecipientRepository recipients,
                       OrganizationRepository organizations, StaffRepository staff,
                       PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock) {
        this.organizations = organizations;
        this.staff = staff;
        this.users = users;
        this.donors = donors;
        this.recipients = recipients;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    // One transaction, so a failure never leaves a user without a donor or recipient row.
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Role role = request.role();
        if (role == Role.ADMIN) {
            throw ApiException.forbidden("Cannot register as ADMIN");
        }
        // The limit is in bytes: Bangla and emoji take several each.
        if (tooLong(request.password())) {
            throw ApiException.badRequest("That password is too long");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String phone = Phone.normalize(request.phone());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        if (users.existsByPhone(phone)) {
            throw ApiException.conflict("An account with this phone number already exists");
        }

        Organization organization = null;
        if (role == Role.STAFF) {
            String code = request.joinCode() == null ? "" : request.joinCode().trim();
            organization = organizations.findByJoinCodeIgnoreCase(code)
                    .filter(Organization::isActive)
                    .orElseThrow(() -> ApiException.badRequest("That staff code is not valid"));
        }

        boolean donates = role == Role.DONOR || role == Role.BOTH;
        BloodType bloodType = null;
        if (donates) {
            bloodType = BloodType.fromLabel(request.bloodType())
                    .orElseThrow(() -> ApiException.badRequest("A valid blood type is required for donors"));
            LocalDate last = request.lastDonationDate();
            if (last != null && last.isAfter(LocalDate.now(clock))) {
                throw ApiException.badRequest("The last donation date cannot be in the future");
            }
        }

        User user = users.save(new User(
                email, passwordEncoder.encode(request.password()), role, request.fullName().trim(), phone));
        if (donates) {
            donors.save(new Donor(user, bloodType.label(), request.lastDonationDate()));
        }
        if (role == Role.RECIPIENT || role == Role.BOTH) {
            recipients.save(new Recipient(user));
        }
        if (role == Role.STAFF) {
            staff.save(new Staff(user, organization));
        }

        // A BOTH account starts as a donor; it can log in as either afterwards.
        Role sessionRole = role == Role.BOTH ? Role.DONOR : role;
        return new AuthResponse(jwtService.generateToken(user.getEmail(), sessionRole.name()));
    }

    public AuthResponse login(LoginRequest request) {
        // The same message for every failure, so the API does not reveal which emails exist.
        User user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> !tooLong(request.password())
                        && passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        Role requested = request.role();
        // A BOTH account may act as donor or recipient; every other account only as itself.
        boolean allowed = requested == user.getRole() && requested != Role.BOTH
                || user.getRole() == Role.BOTH && (requested == Role.DONOR || requested == Role.RECIPIENT);
        if (!allowed) {
            throw ApiException.forbidden("This account is not registered as " + requested.name());
        }
        return new AuthResponse(jwtService.generateToken(user.getEmail(), requested.name()));
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }
}
