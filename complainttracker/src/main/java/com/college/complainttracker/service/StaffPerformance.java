package com.college.complainttracker.service;

import com.college.complainttracker.model.User;

public class StaffPerformance {
    private User staff;
    private long totalAssigned;
    private long resolvedCount;
    private long escalatedCount;

    public StaffPerformance(User staff, long totalAssigned, long resolvedCount, long escalatedCount) {
        this.staff = staff;
        this.totalAssigned = totalAssigned;
        this.resolvedCount = resolvedCount;
        this.escalatedCount = escalatedCount;
    }

    public User getStaff() { return staff; }
    public long getTotalAssigned() { return totalAssigned; }
    public long getResolvedCount() { return resolvedCount; }
    public long getEscalatedCount() { return escalatedCount; }

    public long getScore() { return resolvedCount - escalatedCount; }
}