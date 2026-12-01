package com.college.complainttracker.service;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.ComplaintStatus;
import com.college.complainttracker.model.Role;
import com.college.complainttracker.model.User;
import com.college.complainttracker.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides who should be emailed for each complaint event. Addresses are collected
 * here (on the request thread, where the database session is open) and the actual
 * sending is handed to MailService, which runs in the background.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MailService mailService;

    @Value("${app.base-url}")
    private String baseUrl;

    /** New complaint: confirm to the student, alert the department's HOD and staff. */
    public void complaintSubmitted(Complaint c) {
        try {
            String dept = c.getDepartment();

            send(emails(c.getStudent()),
                    subject(c, "We received your complaint"),
                    "Hello " + c.getStudent().getFullName() + ",\n\n"
                    + "Your complaint has been filed and sent to " + (dept != null ? dept : "the college") + ".\n\n"
                    + summary(c) + "\n"
                    + "Track it here: " + link("/student/complaints/" + c.getId()));

            if (dept != null) {
                send(emails(userRepository.findByRoleAndDepartment_Name(Role.HOD, dept)),
                        subject(c, "New complaint in your department"),
                        "A new complaint was filed in " + dept + ".\n\n"
                        + summary(c) + "\n"
                        + "Open your dashboard: " + link("/hod/dashboard"));

                send(emails(userRepository.findByRoleAndDepartment_Name(Role.STAFF, dept)),
                        subject(c, "New complaint waiting to be claimed"),
                        "A new complaint is available in " + dept + ".\n\n"
                        + summary(c) + "\n"
                        + "Claim it from your dashboard: " + link("/staff/dashboard"));
            }
        } catch (Exception e) {
            log.warn("Notification failed (complaint submitted): {}", e.getMessage());
        }
    }

    /** Claimed, assigned or reassigned: tell the staff member and the student. */
    public void complaintAssigned(Complaint c, User staff, User actor) {
        try {
            if (!sameUser(staff, actor)) {
                send(emails(staff),
                        subject(c, "A complaint was assigned to you"),
                        "Hello " + staff.getFullName() + ",\n\n"
                        + "A complaint has been assigned to you.\n\n"
                        + summary(c) + "\n"
                        + "Open your dashboard: " + link("/staff/dashboard"));
            }

            send(emails(c.getStudent()),
                    subject(c, "Your complaint has been picked up"),
                    "Hello " + c.getStudent().getFullName() + ",\n\n"
                    + staff.getFullName() + " is now handling your complaint.\n\n"
                    + summary(c) + "\n"
                    + "Track it here: " + link("/student/complaints/" + c.getId()));
        } catch (Exception e) {
            log.warn("Notification failed (assigned): {}", e.getMessage());
        }
    }

    /** Status change: tell the student, and Issue Pulse followers when it is fixed. */
    public void statusChanged(Complaint c, ComplaintStatus oldStatus, ComplaintStatus newStatus,
                              String remark, User actor) {
        try {
            String remarkLine = (remark != null && !remark.isBlank()) ? "Note: " + remark.trim() + "\n" : "";

            send(emails(c.getStudent()),
                    subject(c, "Status changed to " + label(newStatus)),
                    "Hello " + c.getStudent().getFullName() + ",\n\n"
                    + "Your complaint moved from " + label(oldStatus) + " to " + label(newStatus)
                    + " (updated by " + actor.getFullName() + ").\n"
                    + remarkLine + "\n"
                    + summary(c) + "\n"
                    + "Details: " + link("/student/complaints/" + c.getId()));

            if (newStatus == ComplaintStatus.RESOLVED || newStatus == ComplaintStatus.CLOSED) {
                notifyFollowers(c);
            }
        } catch (Exception e) {
            log.warn("Notification failed (status change): {}", e.getMessage());
        }
    }

    /** SLA missed: staff, HOD, admins and the student all need to know. */
    public void complaintEscalated(Complaint c) {
        try {
            String dept = c.getDepartment();
            Set<String> internal = new LinkedHashSet<>();
            internal.addAll(emails(c.getAssignedStaff()));
            if (dept != null) {
                internal.addAll(emails(userRepository.findByRoleAndDepartment_Name(Role.HOD, dept)));
            }
            internal.addAll(emails(userRepository.findByRole(Role.ADMIN)));

            send(internal,
                    subject(c, "ESCALATED: deadline missed"),
                    "This complaint missed its service deadline and has been escalated.\n\n"
                    + summary(c)
                    + "Assigned to: " + (c.getAssignedStaff() != null ? c.getAssignedStaff().getFullName() : "nobody yet") + "\n\n"
                    + "HOD dashboard: " + link("/hod/dashboard"));

            send(emails(c.getStudent()),
                    subject(c, "Your complaint has been escalated"),
                    "Hello " + c.getStudent().getFullName() + ",\n\n"
                    + "Your complaint took longer than the target time, so it has been escalated to senior staff.\n\n"
                    + summary(c) + "\n"
                    + "Track it here: " + link("/student/complaints/" + c.getId()));
        } catch (Exception e) {
            log.warn("Notification failed (escalated): {}", e.getMessage());
        }
    }

    private void notifyFollowers(Complaint c) {
        try {
            if (c.getIssuePulse() == null) {
                return;
            }
            Set<String> followers = new LinkedHashSet<>();
            for (User follower : c.getIssuePulse().getFollowers()) {
                if (!sameUser(follower, c.getStudent())) { // the reporter already got their own email
                    followers.addAll(emails(follower));
                }
            }
            send(followers,
                    "[Complaint Tracker] An issue you follow was resolved",
                    "An issue you are following has been resolved:\n\n"
                    + c.getTitle() + (c.getLocation() != null && !c.getLocation().isBlank() ? " (" + c.getLocation() + ")" : "") + "\n\n"
                    + "See all campus issues: " + link("/student/issue-pulse"));
        } catch (Exception e) {
            // The issue's follower list may not be loadable outside a web request; skip quietly.
            log.debug("Could not notify followers: {}", e.getMessage());
        }
    }

    // ---- helpers ----

    private void send(Set<String> recipients, String subject, String body) {
        if (!recipients.isEmpty()) {
            mailService.send(recipients, subject, body);
        }
    }

    private Set<String> emails(User user) {
        Set<String> result = new LinkedHashSet<>();
        if (user != null && user.isEmailVerified() && user.getEmail() != null && !user.getEmail().isBlank()) {
            result.add(user.getEmail());
        }
        return result;
    }

    private Set<String> emails(List<User> users) {
        Set<String> result = new LinkedHashSet<>();
        for (User user : users) {
            result.addAll(emails(user));
        }
        return result;
    }

    private boolean sameUser(User a, User b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    private String subject(Complaint c, String text) {
        return "[Complaint Tracker] #" + c.getId() + ": " + text;
    }

    private String summary(Complaint c) {
        return "Complaint #" + c.getId() + ": " + c.getTitle() + "\n"
                + "Category: " + c.getCategory() + "\n"
                + (c.getLocation() != null && !c.getLocation().isBlank() ? "Location: " + c.getLocation() + "\n" : "")
                + "Priority: " + c.getPriority() + "\n"
                + "Status: " + label(c.getStatus()) + "\n";
    }

    private String label(ComplaintStatus status) {
        return status == null ? "" : status.name().replace('_', ' ');
    }

    private String link(String path) {
        return baseUrl.replaceAll("/+$", "") + path;
    }
}
