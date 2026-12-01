package com.college.complainttracker.repository;

import com.college.complainttracker.model.ComplaintAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintAttachmentRepository extends JpaRepository<ComplaintAttachment, Long> {
}
