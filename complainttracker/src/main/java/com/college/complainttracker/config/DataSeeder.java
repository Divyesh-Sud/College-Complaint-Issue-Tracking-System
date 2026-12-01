package com.college.complainttracker.config;

import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class DataSeeder implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.admin-email}")
    private String adminEmail;

    @Value("${app.admin-password}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        String email = adminEmail.trim().toLowerCase(Locale.ROOT);
        List<User> admins = userRepository.findByRole(Role.ADMIN);

        if (admins.isEmpty()) {
            User admin = new User();
            admin.setFullName("System Administrator");
            admin.setEmail(email);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            System.out.println("Seeded default admin account: " + email);
            return;
        }

        // The admin account follows app.admin-email / app.admin-password on every start,
        // so editing application.properties and restarting is enough to change the login.
        User admin = admins.get(0);
        boolean changed = false;

        if (!email.equalsIgnoreCase(admin.getEmail())) {
            if (userRepository.existsByEmail(email)) {
                System.out.println("Admin email NOT changed: " + email + " already belongs to another account.");
            } else {
                admin.setEmail(email);
                changed = true;
            }
        }
        if (!passwordEncoder.matches(adminPassword, admin.getPassword())) {
            admin.setPassword(passwordEncoder.encode(adminPassword));
            changed = true;
        }
        if (admin.getFailedAttempts() != null && admin.getFailedAttempts() > 0 || admin.getLockedUntil() != null) {
            admin.setFailedAttempts(0);
            admin.setLockedUntil(null);
            changed = true;
        }
        if (!admin.isEmailVerified()) {
            admin.setEmailVerified(true);
            changed = true;
        }

        if (changed) {
            userRepository.save(admin);
            System.out.println("Admin account updated from application.properties: " + admin.getEmail());
        }
    }
}
