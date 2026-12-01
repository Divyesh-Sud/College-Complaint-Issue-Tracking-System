package com.college.complainttracker.controller;

import com.college.complainttracker.model.Department;
import com.college.complainttracker.model.RegistrationForm;
import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.DepartmentService;
import com.college.complainttracker.service.EmailVerificationService;
import com.college.complainttracker.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@Controller
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    @Autowired
    private EmailVerificationService emailVerificationService;

    @Autowired
    private UserService userService;

    @Autowired
    private DepartmentService departmentService;

    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:/redirect-by-role";
        }
        return "login";
    }

    // Only these fields may be filled from the public registration form.
    @InitBinder("registrationForm")
    public void restrictRegisterFields(WebDataBinder binder) {
        binder.setAllowedFields("fullName", "email", "password", "departmentId");
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("registrationForm", new RegistrationForm());
        addActiveDepartments(model);
        return "register";
    }

    @PostMapping("/register")
    public String registerStudent(
            @Valid @ModelAttribute("registrationForm") RegistrationForm form,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            addActiveDepartments(model);
            return "register";
        }

        Department department;
        try {
            department = departmentService.findActiveById(form.getDepartmentId());
        } catch (IllegalStateException e) {
            bindingResult.rejectValue("departmentId", "department.invalid", e.getMessage());
            addActiveDepartments(model);
            return "register";
        }

        User user = new User();
        user.setFullName(form.getFullName());
        user.setEmail(form.getEmail());
        user.setPassword(form.getPassword());
        user.setDepartment(department);

        try {
            User createdUser = userService.registerUser(user);
            try {
                emailVerificationService.sendVerificationEmail(createdUser);
            } catch (MailException e) {
                // The account remains unverified; the resend form can retry.
                log.error("Could not send verification email.", e);
            }
            return "redirect:/login?verificationSent";
        } catch (IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            addActiveDepartments(model);
            return "register";
        }
    }

    private void addActiveDepartments(Model model) {
        model.addAttribute("departments", departmentService.findActive());
    }

    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam(required = false) String token) {
        if (emailVerificationService.verifyEmail(token)) {
            return "redirect:/login?verified";
        }
        return "redirect:/login?invalidToken";
    }

    @PostMapping("/resend-verification")
    public String resendVerification(@RequestParam(value = "email", required = false) String email) {
        if (email != null && !email.isBlank()) {
            try {
                User user = userService.findByEmail(email.trim().toLowerCase(Locale.ROOT));
                if (!user.isEmailVerified()) {
                    emailVerificationService.sendVerificationEmail(user);
                }
            } catch (IllegalStateException ignored) {
                // Keep the response the same whether or not the address exists.
            } catch (MailException e) {
                log.error("Could not resend verification email.", e);
            }
        }
        return "redirect:/login?verificationSent";
    }

    @GetMapping("/redirect-by-role")
    public String redirectByRole(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        switch (user.getRole()) {
            case STUDENT: return "redirect:/student/dashboard";
            case STAFF: return "redirect:/staff/dashboard";
            case HOD: return "redirect:/hod/dashboard";
            case ADMIN: return "redirect:/admin/dashboard";
            default: return "redirect:/login";
        }
    }
}
