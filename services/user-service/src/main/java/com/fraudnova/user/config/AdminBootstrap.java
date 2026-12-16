package com.fraudnova.user.config;

import com.fraudnova.user.entity.User;
import com.fraudnova.user.repository.RoleRepository;
import com.fraudnova.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Creates the first ADMIN (and optionally a FRAUD_ANALYST) from environment variables, only if that
 * email does not exist yet. No credentials live in the code or in the migrations.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String analystEmail;
    private final String analystPassword;

    public AdminBootstrap(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap.admin.email:}") String adminEmail,
                          @Value("${app.bootstrap.admin.password:}") String adminPassword,
                          @Value("${app.bootstrap.analyst.email:}") String analystEmail,
                          @Value("${app.bootstrap.analyst.password:}") String analystPassword) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.analystEmail = analystEmail;
        this.analystPassword = analystPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        create(adminEmail, adminPassword, "Platform Admin", "ADMIN");
        create(analystEmail, analystPassword, "Fraud Analyst", "FRAUD_ANALYST");
    }

    private void create(String email, String password, String fullName, String roleName) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        String normalised = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalised)) {
            return;
        }
        if (password.length() < 8) {
            log.warn("Bootstrap password for {} is shorter than 8 characters; skipping", normalised);
            return;
        }
        User user = new User();
        user.setEmail(normalised);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName);
        user.setAccountRef("ACC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT));
        user.setRoles(Set.of(roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Role " + roleName + " missing; run the Flyway migrations"))));
        userRepository.save(user);
        log.info("Bootstrapped {} account {}", roleName, normalised);
    }
}
