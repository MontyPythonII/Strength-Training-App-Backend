package com.workout.backend.model.schedules;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.HashMap;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for when a schedule counts as running. Kept apart from the integration tests because the exact first and last day can only be checked reliably with fixed dates, not today's.
 */
class ScheduleTests
{
    private static final LocalDate START = LocalDate.of(2026, 1, 5);
    private static final LocalDate END = LocalDate.of(2026, 3, 29);

    @Test
    void bothEndsOfTheRangeCountAsActive()
    {
        Schedule schedule = this.scheduleRunning(START, END);

        assertThat(schedule.isActiveOn(START)).isTrue();
        assertThat(schedule.isActiveOn(END)).isTrue();
        assertThat(schedule.isActiveOn(START.plusDays(30))).isTrue();
    }

    @Test
    void daysOutsideTheRangeAreNotActive()
    {
        Schedule schedule = this.scheduleRunning(START, END);

        assertThat(schedule.isActiveOn(START.minusDays(1))).isFalse();
        assertThat(schedule.isActiveOn(END.plusDays(1))).isFalse();
    }

    @Test
    void aMissingStartOrEndLeavesThatSideOpen()
    {
        assertThat(this.scheduleRunning(null, END).isActiveOn(LocalDate.of(2000, 1, 1))).isTrue();
        assertThat(this.scheduleRunning(START, null).isActiveOn(LocalDate.of(2100, 1, 1))).isTrue();
        assertThat(this.scheduleRunning(null, null).isActiveOn(START)).isTrue();
    }

    @Test
    void hasEndDateFollowsWhetherAnEndDateIsSet()
    {
        assertThat(this.scheduleRunning(START, END).getHasEndDate()).isTrue();
        assertThat(this.scheduleRunning(START, null).getHasEndDate()).isFalse();
    }

    private Schedule scheduleRunning(LocalDate startDate, LocalDate endDate)
    {
        Schedule schedule = new Schedule(null, "Test", "Test schedule", new HashMap<>());
        schedule.setDateRange(startDate, endDate);
        return schedule;
    }
}
