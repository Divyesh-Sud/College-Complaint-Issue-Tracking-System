package com.college.complainttracker.controller;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.ComplaintAttachment;
import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.service.AttachmentService;
import com.college.complainttracker.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;

@Controller
public class AttachmentController {

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private UserService userService;

    @GetMapping("/attachments/{id}")
    public ResponseEntity<Resource> view(@PathVariable Long id, Authentication auth) {
        ComplaintAttachment attachment = attachmentService.findById(id);
        if (attachment == null) {
            return ResponseEntity.notFound().build();
        }

        User user = userService.findByEmail(auth.getName());
        if (!canView(user, attachment.getComplaint())) {
            return ResponseEntity.status(403).build();
        }

        Resource file = attachmentService.load(attachment);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(attachment.getOriginalFilename(), StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(file);
    }

    // Student: own complaint. Staff and HOD: complaints in their department. Admin: everything.
    private boolean canView(User user, Complaint complaint) {
        Role role = user.getRole();
        if (role == Role.ADMIN) {
            return true;
        }
        if (role == Role.STUDENT) {
            return complaint.getStudent().getId().equals(user.getId());
        }
        if ((role == Role.STAFF || role == Role.HOD) && user.getDepartment() != null) {
            return user.getDepartment().getName().equals(complaint.getDepartment());
        }
        return false;
    }
}
