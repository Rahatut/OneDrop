package com.LesMiserables.OneDrop.config;

import com.LesMiserables.OneDrop.user.Role;
import com.LesMiserables.OneDrop.user.User;
import com.LesMiserables.OneDrop.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Creates the administrator from ADMIN_EMAIL and ADMIN_PASSWORD. There is no other way to become one. */
@Component
@Order(2)
public class AdminAccount implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminAccount.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminAccount(UserRepository users, PasswordEncoder passwordEncoder,
                        @Value("${app.admin.email}") String email,
                        @Value("${app.admin.password}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty()) {
            log.info("No ADMIN_EMAIL set, so there is no administrator account");
            return;
        }
        if (password.length() < 8) {
            log.warn("ADMIN_PASSWORD must be at least 8 characters; administrator not set up");
            return;
        }
        User existing = users.findByEmailIgnoreCase(email).orElse(null);
        if (existing == null) {
            // The phone column must be unique and filled; this value cannot clash with a real number.
            users.save(new User(email, passwordEncoder.encode(password), Role.ADMIN, "Administrator",
                    "admin:" + email));
        } else if (existing.getRole() != Role.ADMIN) {
            // Never turn someone's ordinary account into an administrator.
            log.warn("ADMIN_EMAIL already belongs to an ordinary account; choose another address");
        } else if (!passwordEncoder.matches(password, existing.getPassword())) {
            existing.changePassword(passwordEncoder.encode(password));
        }
    }
}
