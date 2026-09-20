package com.college.complainttracker.controller;

import com.college.complainttracker.model.ComplaintStatus;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.ComplaintService;
import com.college.complainttracker.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff")
public class StaffController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        User staff = userService.findByEmail(auth.getName());
        model.addAttribute("assigned", complaintService.getByAssignedStaff(staff));
        model.addAttribute("unclaimed", complaintService.getUnclaimedByDepartment(staff.getDepartment()));
        return "staff/dashboard";
    }

    @PostMapping("/complaints/{id}/claim")
    public String claimComplaint(@PathVariable Long id, Authentication auth, RedirectAttributes redirectAttributes) {
        User staff = userService.findByEmail(auth.getName());
        try {
            complaintService.claimComplaint(id, staff);
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/staff/dashboard";
    }

    @PostMapping("/complaints/{id}/update-status")
    public String updateStatus(@PathVariable Long id,
                                @RequestParam ComplaintStatus newStatus,
                                @RequestParam(required = false) String remark,
                                Authentication auth) {
        User staff = userService.findByEmail(auth.getName());
        complaintService.updateStatus(id, newStatus, remark, staff);
        return "redirect:/staff/dashboard";
    }
}