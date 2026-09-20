package com.college.complainttracker.controller;

import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.ComplaintService;
import com.college.complainttracker.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("allComplaints", complaintService.getAll());
        model.addAttribute("students", userService.findAllByRole(Role.STUDENT));

        List<User> staffList = userService.findAllByRole(Role.STAFF);
        model.addAttribute("staff", staffList);
        model.addAttribute("hods", userService.findAllByRole(Role.HOD));
        model.addAttribute("leaderboard", complaintService.getStaffPerformance(staffList));

        return "admin/dashboard";
    }

    @PostMapping("/run-sla-check")
    public String runSlaCheckManually() {
        complaintService.runSlaEscalationCheck();
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/users")
    public String manageUsers(Model model) {
        model.addAttribute("users", userService.findAll());
        return "admin/users";
    }

    @GetMapping("/users/new")
    public String newUserForm(Model model) {
        return "admin/user-form";
    }

    @PostMapping("/users/new")
    public String createUser(@RequestParam String fullName,
                              @RequestParam String email,
                              @RequestParam String password,
                              @RequestParam Role role,
                              @RequestParam String department,
                              Model model) {
        if (role != Role.STAFF && role != Role.HOD) {
            model.addAttribute("error", "You can only create Staff or HOD accounts here.");
            return "admin/user-form";
        }
        try {
            userService.createStaffOrHod(fullName, email, password, role, department);
            return "redirect:/admin/users";
        } catch (IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            return "admin/user-form";
        }
    }

    @GetMapping("/users/{id}/edit")
    public String editUserForm(@PathVariable Long id, Model model) {
        model.addAttribute("editUser", userService.findById(id));
        return "admin/user-edit";
    }

    @PostMapping("/users/{id}/edit")
    public String editUser(@PathVariable Long id,
                            @RequestParam String fullName,
                            @RequestParam String department,
                            @RequestParam Role role,
                            Model model) {
        if (role == Role.ADMIN) {
            model.addAttribute("error", "You cannot promote a user to Admin.");
            model.addAttribute("editUser", userService.findById(id));
            return "admin/user-edit";
        }
        userService.updateUser(id, fullName, department, role);
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/reset-password")
    public String resetPassword(@PathVariable Long id, @RequestParam String newPassword) {
        userService.resetPassword(id, newPassword);
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        User target = userService.findById(id);
        if (target.getRole() == Role.ADMIN) {
            redirectAttributes.addFlashAttribute("error", "The Admin account cannot be deleted.");
            return "redirect:/admin/users";
        }
        try {
            userService.deleteUser(id);
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("error",
                "Cannot delete this user — they have complaint history linked to their account.");
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/users/{id}/activity")
    public String viewUserActivity(@PathVariable Long id, Model model) {
        User target = userService.findById(id);
        model.addAttribute("targetUser", target);

        if (target.getRole() == Role.STUDENT) {
            model.addAttribute("filedComplaints", complaintService.getByStudent(target));
        }
        if (target.getRole() == Role.STAFF) {
            model.addAttribute("assignedComplaints", complaintService.getByAssignedStaff(target));
        }
        if (target.getRole() == Role.HOD) {
            model.addAttribute("departmentComplaints", complaintService.getByDepartment(target.getDepartment()));
            model.addAttribute("hodActivity", complaintService.getUpdatesByUser(target));
        }

        return "admin/user-activity";
    }
}