package com.college.complainttracker.service;

import com.college.complainttracker.model.Department;
import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public User registerUser(User user) {
        if (user.getFullName() == null || user.getFullName().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalStateException("Name and email are required.");
        }
        if (user.getDepartment() == null || !user.getDepartment().isActive()) {
            throw new IllegalStateException("Choose an available department.");
        }

        String password = user.getPassword();
        if (password == null || password.length() < 12) {
            throw new IllegalStateException("Use a password of at least 12 characters.");
        }
        // BCrypt supports at most 72 UTF-8 bytes.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("That password is too long; try a shorter passphrase.");
        }

        String email = user.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new IllegalStateException("This email may already be registered.");
        }

        user.setFullName(user.getFullName().trim());
        user.setEmail(email);
        user.setRole(Role.STUDENT); // Public registration can never assign a privileged role.
        user.setPassword(passwordEncoder.encode(password));
        user.setEmailVerified(false);
        return userRepository.save(user);
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("User not found: " + email));
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("User not found: " + id));
    }

    public List<User> findStaffByDepartment(String departmentName) {
        return userRepository.findByRoleAndDepartment_Name(Role.STAFF, departmentName);
    }

    public List<User> findAllByRole(Role role) {
        return userRepository.findByRole(role);
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    // Admin-only: create a Staff or HOD account directly.
    public User createStaffOrHod(String fullName, String email, String password, Role role, Department department) {
        if (role != Role.STAFF && role != Role.HOD) {
            throw new IllegalStateException("Only Staff or HOD accounts can be created here.");
        }
        if (department == null || !department.isActive()) {
            throw new IllegalStateException("Choose an active department.");
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (cleanEmail.isBlank() || userRepository.existsByEmail(cleanEmail)) {
            throw new IllegalStateException("That email may already be registered or is invalid.");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalStateException("Enter a name.");
        }
        if (password == null || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Use a password between 12 characters and 72 UTF-8 bytes.");
        }

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(cleanEmail);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        user.setDepartment(department);
        return userRepository.save(user);
    }

    public User updateUser(Long id, String fullName, Department department, Role role) {
        User user = findById(id);
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalStateException("Enter a name.");
        }
        if (role != Role.ADMIN && department == null) {
            throw new IllegalStateException("Choose a department.");
        }
        user.setFullName(fullName.trim());
        user.setDepartment(department);
        if (role != null) {
            user.setRole(role);
        }
        return userRepository.save(user);
    }

    public void resetPassword(Long id, String newPassword) {
        User user = findById(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }
}
