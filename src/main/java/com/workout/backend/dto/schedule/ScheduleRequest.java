package com.workout.backend.dto.schedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// startDate and endDate are optional and inclusive. Leaving one out keeps that side of the schedule open
public record ScheduleRequest
(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 500) String description,
    @NotNull Map<@NotNull DayOfWeek, @NotNull Long> routineIdsByDay,
    LocalDate startDate,
    LocalDate endDate
)
{
    // A range that ends before it starts could never be active, which is almost certainly a typo
    @AssertTrue(message = "endDate must be on or after startDate")
    public boolean isDateRangeValid()
    {
        return this.startDate == null || this.endDate == null || !this.endDate.isBefore(this.startDate);
    }
}
