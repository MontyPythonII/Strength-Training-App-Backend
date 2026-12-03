package com.workout.backend.model.schedules;

import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.routines.Routine;
import com.workout.backend.model.users.User;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;

@Entity
@Table(name = "schedule")
public class Schedule
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    private LocalDate startDate;

    private LocalDate endDate;

    @Column(nullable = false)
    private boolean hasEndDate;

    @OneToMany(mappedBy = "activeSchedule")
    private List<AthleteGroup> groups = new ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "schedule_routine",
        joinColumns = @JoinColumn(name = "schedule_id"),
        inverseJoinColumns = @JoinColumn(name = "routine_id")
    )
    @MapKeyColumn(name = "day_of_week", nullable = false, length = 9)
    @MapKeyEnumerated(EnumType.STRING)
    private Map<DayOfWeek, Routine> routinesByDay = new HashMap<>();

    protected Schedule() {}

    public Schedule(
        User owner,
        String name,
        String description,
        Map<DayOfWeek, Routine> routinesByDay
    )
    {
        this.owner = owner;
        this.name = name;
        this.description = description;
        this.routinesByDay = routinesByDay;
    }

    public Long getId()
    {
        return this.id;
    }

    public User getOwner()
    {
        return this.owner;
    }

    public String getName()
    {
        return this.name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getDescription()
    {
        return this.description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public LocalDate getStartDate()
    {
        return this.startDate;
    }

    public void setStartDate(LocalDate date)
    {
        this.startDate = date;
    }

    public LocalDate getEndDate()
    {
        return this.endDate;
    }

    public void setEndDate(LocalDate date)
    {
        this.endDate = date;
    }

    // Sets both ends together so hasEndDate can never disagree with whether an end date exists
    public void setDateRange(LocalDate startDate, LocalDate endDate)
    {
        this.startDate = startDate;
        this.endDate = endDate;
        this.hasEndDate = endDate != null;
    }

    // A missing start or end leaves that side open, so a schedule with no dates runs forever
    public boolean isActiveOn(LocalDate day)
    {
        boolean started = this.startDate == null || !day.isBefore(this.startDate);
        boolean notEnded = this.endDate == null || !day.isAfter(this.endDate);

        return started && notEnded;
    }

    public void assignRoutine(DayOfWeek day, Routine routine)
    {
        this.routinesByDay.put(day, routine);
    }

    public void clearDay(DayOfWeek day)
    {
        this.routinesByDay.remove(day);
    }

    // Changed in place rather than swapping the map so Hibernate only rewrites the days that actually changed
    public void replaceRoutines(Map<DayOfWeek, Routine> routinesByDay)
    {
        this.routinesByDay.clear();
        this.routinesByDay.putAll(routinesByDay);
    }

    public Optional<Routine> getRoutineFor(DayOfWeek day)
    {
        return Optional.ofNullable(this.routinesByDay.get(day));
    }

    public Map<DayOfWeek, Routine> getRoutinesByDay()
    {
        return Collections.unmodifiableMap(this.routinesByDay);
    }

    // Read-only because a group is attached through AthleteGroup.setActiveSchedule, which owns the foreign key
    public List<AthleteGroup> getGroups()
    {
        return Collections.unmodifiableList(this.groups);
    }

    public boolean getHasEndDate()
    {
        return this.hasEndDate;
    }

    public void setHasEndDate(boolean hasEndDate)
    {
        this.hasEndDate = hasEndDate;
    }
}
