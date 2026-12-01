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
import com.college.complainttracker.model.IssuePulse;
import com.college.complainttracker.service.IssuePulseService;

import com.college.complainttracker.service.AttachmentService;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Controller
@RequestMapping("/student")
public class StudentController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserService userService;
    
    @Autowired
    private IssuePulseService issuePulseService;

    @Autowired
    private AttachmentService attachmentService;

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
    public String submitComplaint(@ModelAttribute("complaint") Complaint complaint,
                                  @RequestParam(name = "files", required = false) List<MultipartFile> files,
                                  Authentication auth, Model model) {
        List<MultipartFile> photos = attachmentService.nonEmpty(files);
        try {
            attachmentService.validate(photos);
        } catch (IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            return "student/new-complaint"; // the typed text stays in the form
        }

        User student = userService.findByEmail(auth.getName());
        complaint.setStudent(student);
        complaint.setDepartment(student.getDepartment() == null ? null : student.getDepartment().getName());
        Complaint saved = complaintService.createComplaint(complaint);
        attachmentService.store(saved, photos);
        return "redirect:/student/dashboard";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String fileTooLarge(Model model) {
        model.addAttribute("complaint", new Complaint());
        model.addAttribute("error", "That upload is too large. Each photo must be 5 MB or smaller.");
        return "student/new-complaint";
    }

    @GetMapping("/complaints/{id}")
    public String viewComplaint(
            @PathVariable Long id, Authentication auth, Model model) {

        User student = userService.findByEmail(auth.getName());
        Complaint complaint = complaintService.getByStudent(student).stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Complaint not found"));

        model.addAttribute("complaint", complaint);
        model.addAttribute("history", complaintService.getHistory(complaint));
        return "student/complaint-detail";
    }
    
    @GetMapping("/issue-pulse")
    public String issuePulseBoard(Authentication auth, Model model) {
        User student = userService.findByEmail(auth.getName());
        List<IssuePulse> pulses = issuePulseService.getBoard();

        Set<Long> followingPulseIds = new HashSet<>();
        for (IssuePulse pulse : pulses) {
            boolean following = pulse.getFollowers().stream()
                .anyMatch(user -> user.getId().equals(student.getId()));

            if (following) {
                followingPulseIds.add(pulse.getId());
            }
        }

        model.addAttribute("pulses", pulses);
        model.addAttribute("followingPulseIds", followingPulseIds);
        return "student/issue-pulse";
    }

    @PostMapping("/issue-pulse/{id}/follow")
    public String followIssue(@PathVariable Long id, Authentication auth) {
        User student = userService.findByEmail(auth.getName());
        issuePulseService.follow(id, student);
        return "redirect:/student/issue-pulse";
    }

    @PostMapping("/issue-pulse/{id}/unfollow")
    public String unfollowIssue(@PathVariable Long id, Authentication auth) {
        User student = userService.findByEmail(auth.getName());
        issuePulseService.unfollow(id, student);
        return "redirect:/student/issue-pulse";
    }
}