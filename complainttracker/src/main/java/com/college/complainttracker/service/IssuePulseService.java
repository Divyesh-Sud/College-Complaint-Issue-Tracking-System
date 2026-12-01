package com.college.complainttracker.service;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.IssuePulse;
import com.college.complainttracker.model.User;
import com.college.complainttracker.repository.IssuePulseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
public class IssuePulseService {

    @Autowired
    private IssuePulseRepository issuePulseRepository;

    @Transactional
    public IssuePulse attachToComplaint(Complaint complaint) {
        String matchKey = createMatchKey(
            complaint.getCategory(),
            complaint.getLocation(),
            complaint.getTitle()
        );

        IssuePulse pulse = issuePulseRepository.findByMatchKey(matchKey)
            .orElseGet(() -> {
                IssuePulse newPulse = new IssuePulse();
                newPulse.setTitle(complaint.getTitle().trim());
                newPulse.setCategory(complaint.getCategory().trim());
                newPulse.setLocation(complaint.getLocation() == null ? "" : complaint.getLocation().trim());
                newPulse.setMatchKey(matchKey);
                return newPulse;
            });

        pulse.setReportCount(pulse.getReportCount() + 1);
        pulse.setUpdatedAt(LocalDateTime.now());

        // The person who reports an issue follows it automatically.
        User reporter = complaint.getStudent();
        if (reporter != null && reporter.getId() != null) {
            boolean alreadyFollowing = pulse.getFollowers().stream()
                .anyMatch(user -> user.getId().equals(reporter.getId()));

            if (!alreadyFollowing) {
                pulse.getFollowers().add(reporter);
            }
        }

        return issuePulseRepository.save(pulse);
    }

    @Transactional(readOnly = true)
    public List<IssuePulse> getBoard() {
        return issuePulseRepository.findBoard();
    }

    @Transactional
    public void follow(Long pulseId, User student) {
        IssuePulse pulse = issuePulseRepository.findById(pulseId)
            .orElseThrow(() -> new IllegalStateException("Issue not found."));

        boolean alreadyFollowing = pulse.getFollowers().stream()
            .anyMatch(user -> user.getId().equals(student.getId()));

        if (!alreadyFollowing) {
            pulse.getFollowers().add(student);
            issuePulseRepository.save(pulse);
        }
    }

    @Transactional
    public void unfollow(Long pulseId, User student) {
        IssuePulse pulse = issuePulseRepository.findById(pulseId)
            .orElseThrow(() -> new IllegalStateException("Issue not found."));

        pulse.getFollowers().removeIf(user -> user.getId().equals(student.getId()));
        issuePulseRepository.save(pulse);
    }

    private String createMatchKey(String category, String location, String title) {
        String raw = normalize(category) + "|" + normalize(location) + "|" + normalize(title);

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Could not create issue match key.", e);
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }

        return value.toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}]+", " ")
            .trim()
            .replaceAll("\\s+", " ");
    }
}