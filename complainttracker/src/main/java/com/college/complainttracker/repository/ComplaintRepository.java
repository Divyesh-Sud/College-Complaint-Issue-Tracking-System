package com.college.complainttracker.repository;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.ComplaintStatus;
import com.college.complainttracker.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByStudent(User student);
    List<Complaint> findByAssignedStaff(User staff);
    List<Complaint> findByDepartment(String department);
    List<Complaint> findByStatus(ComplaintStatus status);
    List<Complaint> findByDepartmentAndStatus(String department, ComplaintStatus status);
    List<Complaint> findByDepartmentAndAssignedStaffIsNull(String department);

    List<Complaint> findByEscalatedFalseAndSlaDeadlineBeforeAndStatusNotIn(
        LocalDateTime now, List<ComplaintStatus> excludedStatuses
    );
}