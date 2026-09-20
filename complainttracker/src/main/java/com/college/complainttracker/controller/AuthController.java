package com.college.complainttracker.controller;

import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {

    @Autowired
    private UserService userService;

    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("user", new User());
        return "register";
    }

    @PostMapping("/register")
    public String registerStudent(@ModelAttribute("user") User user, Model model) {
        user.setRole(Role.STUDENT); // only students can self-register
        try {
            userService.registerUser(user);
            return "redirect:/login?registered";
        } catch (IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    @GetMapping("/redirect-by-role")
    public String redirectByRole(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        switch (user.getRole()) {
            case STUDENT: return "redirect:/student/dashboard";
            case STAFF:   return "redirect:/staff/dashboard";
            case HOD:     return "redirect:/hod/dashboard";
            case ADMIN:   return "redirect:/admin/dashboard";
            default:      return "redirect:/login";
        }
    }
}