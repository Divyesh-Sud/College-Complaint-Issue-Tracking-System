package com.college.complainttracker.service;

import com.college.complainttracker.model.*;

import com.college.complainttracker.repository.ComplaintRepository;
import com.college.complainttracker.repository.ComplaintUpdateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComplaintService {

    @Autowired
    private ComplaintRepository complaintRepository;
    
    @Autowired
    private IssuePulseService issuePulseService;

    @Autowired
    private ComplaintUpdateRepository complaintUpdateRepository;

    @Autowired
    private NotificationService notificationService;

    @Transactional
    public Complaint createComplaint(Complaint complaint) {
        LocalDateTime now = LocalDateTime.now();

        complaint.setSlaDeadline(calculateSlaDeadline(complaint.getPriority()));
        complaint.setCreatedAt(now);
        complaint.setUpdatedAt(now);
        complaint.setIssuePulse(issuePulseService.attachToComplaint(complaint));

        Complaint saved = complaintRepository.save(complaint);
        notificationService.complaintSubmitted(saved);
        return saved;
    }

    private LocalDateTime calculateSlaDeadline(String priority) {
        LocalDateTime now = LocalDateTime.now();
        if (priority == null) return now.plusDays(5);

        switch (priority.toUpperCase()) {
            case "HIGH":   return now.plusSeconds(20);
            case "MEDIUM": return now.plusDays(3);
            case "LOW":    return now.plusDays(7);
            default:       return now.plusDays(5);
        }
    }

    public Complaint updateStatus(Long complaintId, ComplaintStatus newStatus, String remark, User updatedBy) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalStateException("Complaint not found: " + complaintId));

        ComplaintStatus oldStatus = complaint.getStatus();

        ComplaintUpdate log = new ComplaintUpdate();
        log.setComplaint(complaint);
        log.setUpdatedBy(updatedBy);
        log.setOldStatus(oldStatus);
        log.setNewStatus(newStatus);
        log.setRemark(remark);
        complaintUpdateRepository.save(log);

        complaint.setStatus(newStatus);
        complaint.setUpdatedAt(LocalDateTime.now());
        // Note: escalated flag is intentionally NOT reset here — a complaint that breached
        // its SLA keeps that mark permanently, even once resolved/closed.
        Complaint saved = complaintRepository.save(complaint);
        notificationService.statusChanged(saved, oldStatus, newStatus, remark, updatedBy);
        return saved;
    }

    public Complaint assignStaff(Long complaintId, User staff, User assignedBy) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalStateException("Complaint not found: " + complaintId));
        complaint.setAssignedStaff(staff);
        complaint.setUpdatedAt(LocalDateTime.now());

        ComplaintUpdate log = new ComplaintUpdate();
        log.setComplaint(complaint);
        log.setUpdatedBy(assignedBy);
        log.setOldStatus(complaint.getStatus());
        log.setNewStatus(complaint.getStatus());
        log.setRemark("Assigned to " + staff.getFullName());
        complaintUpdateRepository.save(log);

        Complaint saved = complaintRepository.save(complaint);
        notificationService.complaintAssigned(saved, staff, assignedBy);
        return saved;
    }

    public Complaint claimComplaint(Long complaintId, User staff) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalStateException("Complaint not found: " + complaintId));
        if (complaint.getAssignedStaff() != null) {
            throw new IllegalStateException("This complaint has already been claimed by someone else.");
        }
        complaint.setAssignedStaff(staff);
        complaint.setUpdatedAt(LocalDateTime.now());
        Complaint saved = complaintRepository.save(complaint);
        notificationService.complaintAssigned(saved, staff, staff);
        return saved;
    }

    public Complaint reassignComplaint(Long complaintId, User newStaff, String newPriority, User reassignedBy, String remark) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalStateException("Complaint not found: " + complaintId));

        ComplaintStatus oldStatus = complaint.getStatus();

        complaint.setAssignedStaff(newStaff);
        complaint.setPriority(newPriority);
        complaint.setSlaDeadline(calculateSlaDeadline(newPriority));
        complaint.setStatus(ComplaintStatus.OPEN);
        complaint.setEscalated(false); // fresh start for the NEW staff member's copy of this complaint
        complaint.setUpdatedAt(LocalDateTime.now());

        ComplaintUpdate log = new ComplaintUpdate();
        log.setComplaint(complaint);
        log.setUpdatedBy(reassignedBy);
        log.setOldStatus(oldStatus);
        log.setNewStatus(ComplaintStatus.OPEN);
        String defaultRemark = "Reassigned to " + newStaff.getFullName() + " with " + newPriority + " priority";
        log.setRemark((remark != null && !remark.isBlank()) ? remark : defaultRemark);
        complaintUpdateRepository.save(log);

        Complaint saved = complaintRepository.save(complaint);
        notificationService.complaintAssigned(saved, newStaff, reassignedBy);
        return saved;
    }

    public List<Complaint> getUnclaimedByDepartment(String department) {
        return complaintRepository.findByDepartmentAndAssignedStaffIsNull(department);
    }

    public List<ComplaintUpdate> getHistory(Complaint complaint) {
        return complaintUpdateRepository.findByComplaintOrderByTimestampDesc(complaint);
    }

    public List<ComplaintUpdate> getUpdatesByUser(User user) {
        return complaintUpdateRepository.findByUpdatedByOrderByTimestampDesc(user);
    }

    public List<Complaint> getByStudent(User student) {
        return complaintRepository.findByStudent(student);
    }

    public List<Complaint> getByAssignedStaff(User staff) {
        return complaintRepository.findByAssignedStaff(staff);
    }

    public List<Complaint> getByDepartment(String department) {
        return complaintRepository.findByDepartment(department);
    }

    public List<Complaint> getAll() {
        return complaintRepository.findAll();
    }

    // escalatedCount is read from the permanent ComplaintUpdate log, NOT from the live
    // complaint's assignedStaff — so a staff member's escalation stays on their record
    // even after the complaint gets reassigned to someone else.
    public List<StaffPerformance> getStaffPerformance(List<User> staffList) {
        List<StaffPerformance> result = new ArrayList<>();
        for (User staff : staffList) {
            List<Complaint> assigned = complaintRepository.findByAssignedStaff(staff);
            long resolved = assigned.stream()
                    .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED || c.getStatus() == ComplaintStatus.CLOSED)
                    .count();
            long escalated = complaintUpdateRepository.countByUpdatedByAndNewStatus(staff, ComplaintStatus.ESCALATED);
            result.add(new StaffPerformance(staff, assigned.size(), resolved, escalated));
        }
        result.sort((a, b) -> Long.compare(b.getScore(), a.getScore()));
        return result;
    }

    @Scheduled(fixedRate = 15 * 15 * 100)
    public void runSlaEscalationCheck() {
        List<ComplaintStatus> excluded = Arrays.asList(ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED, ComplaintStatus.REJECTED);
        List<Complaint> overdue = complaintRepository
                .findByEscalatedFalseAndSlaDeadlineBeforeAndStatusNotIn(LocalDateTime.now(), excluded);

        for (Complaint complaint : overdue) {
            ComplaintStatus oldStatus = complaint.getStatus();

            complaint.setEscalated(true);
            complaint.setStatus(ComplaintStatus.ESCALATED);
            complaint.setUpdatedAt(LocalDateTime.now());
            complaintRepository.save(complaint);

            // Permanently attribute this breach to whoever was holding the complaint at the time.
            // This log entry is what the leaderboard counts — reassigning later does NOT erase it.
            if (complaint.getAssignedStaff() != null) {
                ComplaintUpdate log = new ComplaintUpdate();
                log.setComplaint(complaint);
                log.setUpdatedBy(complaint.getAssignedStaff());
                log.setOldStatus(oldStatus);
                log.setNewStatus(ComplaintStatus.ESCALATED);
                log.setRemark("Automatically escalated — SLA deadline missed while assigned to "
                        + complaint.getAssignedStaff().getFullName());
                complaintUpdateRepository.save(log);
            }

            notificationService.complaintEscalated(complaint);
        }
    }
}