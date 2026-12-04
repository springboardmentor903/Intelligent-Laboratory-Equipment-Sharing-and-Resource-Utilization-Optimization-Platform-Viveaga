package com.labresource.platform.dto;

import java.time.LocalDate;

public class TechnicianTasksSummaryDTO {

    private long totalActive;
    private long assignedCount;
    private long inProgressCount;
    private long completedCount;
    private long overdueCount;
    private long dueTodayCount;
    private long dueThisWeekCount;
    private long laterCount;
    private LocalDate nextDueDate;

    public long getTotalActive() { return totalActive; }
    public void setTotalActive(long totalActive) { this.totalActive = totalActive; }

    public long getAssignedCount() { return assignedCount; }
    public void setAssignedCount(long assignedCount) { this.assignedCount = assignedCount; }

    public long getInProgressCount() { return inProgressCount; }
    public void setInProgressCount(long inProgressCount) { this.inProgressCount = inProgressCount; }

    public long getCompletedCount() { return completedCount; }
    public void setCompletedCount(long completedCount) { this.completedCount = completedCount; }

    public long getOverdueCount() { return overdueCount; }
    public void setOverdueCount(long overdueCount) { this.overdueCount = overdueCount; }

    public long getDueTodayCount() { return dueTodayCount; }
    public void setDueTodayCount(long dueTodayCount) { this.dueTodayCount = dueTodayCount; }

    public long getDueThisWeekCount() { return dueThisWeekCount; }
    public void setDueThisWeekCount(long dueThisWeekCount) { this.dueThisWeekCount = dueThisWeekCount; }

    public long getLaterCount() { return laterCount; }
    public void setLaterCount(long laterCount) { this.laterCount = laterCount; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }
}
