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

@Controller
@RequestMapping("/hod")
public class HodController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        User hod = userService.findByEmail(auth.getName());
        model.addAttribute("departmentComplaints", complaintService.getByDepartment(hod.getDepartment()));
        model.addAttribute("staffList", userService.findStaffByDepartment(hod.getDepartment()));
        return "hod/dashboard";
    }

    @PostMapping("/complaints/{id}/assign")
    public String assignStaff(@PathVariable Long id, @RequestParam Long staffId, Authentication auth) {
        User hod = userService.findByEmail(auth.getName());
        User staff = userService.findById(staffId);
        complaintService.assignStaff(id, staff, hod);
        return "redirect:/hod/dashboard";
    }

    @PostMapping("/complaints/{id}/update-status")
    public String updateStatus(@PathVariable Long id,
                                @RequestParam ComplaintStatus newStatus,
                                @RequestParam(required = false) String remark,
                                Authentication auth) {
        User hod = userService.findByEmail(auth.getName());
        complaintService.updateStatus(id, newStatus, remark, hod);
        return "redirect:/hod/dashboard";
    }

    @PostMapping("/complaints/{id}/reassign")
    public String reassignComplaint(@PathVariable Long id,
                                     @RequestParam Long staffId,
                                     @RequestParam String priority,
                                     @RequestParam(required = false) String remark,
                                     Authentication auth) {
        User hod = userService.findByEmail(auth.getName());
        User newStaff = userService.findById(staffId);
        complaintService.reassignComplaint(id, newStaff, priority, hod, remark);
        return "redirect:/hod/dashboard";
    }
}