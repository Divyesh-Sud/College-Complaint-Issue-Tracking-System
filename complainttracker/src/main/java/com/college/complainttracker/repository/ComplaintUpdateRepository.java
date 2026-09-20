package com.college.complainttracker.repository;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.ComplaintStatus;
import com.college.complainttracker.model.ComplaintUpdate;
import com.college.complainttracker.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintUpdateRepository extends JpaRepository<ComplaintUpdate, Long> {
    List<ComplaintUpdate> findByComplaintOrderByTimestampDesc(Complaint complaint);
    List<ComplaintUpdate> findByUpdatedByOrderByTimestampDesc(User updatedBy);
    long countByUpdatedByAndNewStatus(User updatedBy, ComplaintStatus newStatus);
}