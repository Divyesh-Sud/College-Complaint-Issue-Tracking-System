package com.college.complainttracker.controller;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.ComplaintService;
import com.college.complainttracker.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/student")
public class StudentController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        User student = userService.findByEmail(auth.getName());
        model.addAttribute("complaints", complaintService.getByStudent(student));
        return "student/dashboard";
    }

    @GetMapping("/complaints/new")
    public String newComplaintForm(Model model) {
        model.addAttribute("complaint", new Complaint());
        return "student/new-complaint";
    }

    @PostMapping("/complaints/new")
    public String submitComplaint(@ModelAttribute("complaint") Complaint complaint, Authentication auth) {
        User student = userService.findByEmail(auth.getName());
        complaint.setStudent(student);
        complaint.setDepartment(student.getDepartment());
        complaintService.createComplaint(complaint);
        return "redirect:/student/dashboard";
    }

    @GetMapping("/complaints/{id}")
    public String viewComplaint(@PathVariable Long id, Model model) {
        Complaint complaint = complaintService.getAll().stream()
                .filter(c -> c.getId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Complaint not found"));
        model.addAttribute("complaint", complaint);
        model.addAttribute("history", complaintService.getHistory(complaint));
        return "student/complaint-detail";
    }
}