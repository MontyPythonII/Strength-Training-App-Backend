package com.workout.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.workout.backend.dto.athleteGroup.AthleteGroupRequest;
import com.workout.backend.dto.athleteGroup.AthleteGroupResponse;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.schedules.Schedule;
import com.workout.backend.model.users.User;
import com.workout.backend.repository.AthleteGroupRepository;
import com.workout.backend.repository.ScheduleRepository;
import com.workout.backend.repository.UserRepository;
import com.workout.backend.service.exceptions.ModelInUseException;
import com.workout.backend.service.exceptions.ModelNotFoundException;

import org.springframework.transaction.annotation.Transactional;

@Service
public class AthleteGroupService
{
    private final UserRepository userRepository;
    private final AthleteGroupRepository athleteGroupRepository;
    private final ScheduleRepository scheduleRepository;

    public AthleteGroupService(
        UserRepository userRepository,
        AthleteGroupRepository athleteGroupRepository,
        ScheduleRepository scheduleRepository
    )
    {
        this.userRepository = userRepository;
        this.athleteGroupRepository = athleteGroupRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Transactional
    public AthleteGroupResponse create(
        Long ownerId,
        AthleteGroupRequest request
    )
    {
        User owner = this.userRepository.getReferenceById(ownerId);

        Schedule schedule = this.resolveSchedule(request.scheduleId(), ownerId);
        
        AthleteGroup athleteGroup = new AthleteGroup(
            owner,
            request.name(),
            request.description(),
            schedule
        );

        return AthleteGroupResponse.from(this.athleteGroupRepository.save(athleteGroup));
    }

    @Transactional
    public AthleteGroupResponse get(
        Long id,
        Long ownerId
    )
    {
        return AthleteGroupResponse.from(this.findOwned(id, ownerId));
    }

    @Transactional
    public AthleteGroupResponse update(
        Long id,
        Long ownerId,
        AthleteGroupRequest request
    )
    {
        AthleteGroup athleteGroup = this.findOwned(id, ownerId);

        athleteGroup.setName(request.name());
        athleteGroup.setDescription(request.description());
        athleteGroup.setActiveSchedule(this.resolveSchedule(request.scheduleId(), ownerId));

        return AthleteGroupResponse.from(athleteGroup);
    }

    @Transactional
    public void delete(
        Long id,
        Long ownerId
    )
    {
        AthleteGroup athleteGroup = this.findOwned(id, ownerId);

        if (!athleteGroup.getAthletes().isEmpty())
        {
            List<String> athleteNames = athleteGroup.getAthletes()
                .stream()
                .map(User::getDisplayName)
                .toList();

            throw new ModelInUseException(AthleteGroup.class, id, "athletes", athleteNames);
        }

        this.athleteGroupRepository.delete(athleteGroup);
    }

    // The athlete keeps their coach and history, they just stop getting a schedule until they're placed in a group again
    @Transactional
    public void removeAthlete(
        Long athleteId,
        Long ownerId
    )
    {
        User athlete = this.userRepository.findByIdAndCoachId(athleteId, ownerId)
            .orElseThrow(() -> new ModelNotFoundException(User.class, athleteId));

        AthleteGroup athleteGroup = athlete.getAthleteGroup();

        if (athleteGroup != null)
        {
            athleteGroup.removeAthlete(athlete);
        }
    }

    @Transactional
    public List<AthleteGroupResponse> get(
        Long ownerId
    )
    {
        List<AthleteGroup> groups = this.athleteGroupRepository.findByOwnerId(ownerId);

        return groups
            .stream()
            .map(AthleteGroupResponse::from)
            .toList();
    }

    private AthleteGroup findOwned(
        Long id,
        Long ownerId
    )
    {
        return this.athleteGroupRepository.findByIdAndOwnerId(id, ownerId)
            .orElseThrow(() -> new ModelNotFoundException(AthleteGroup.class, id));
    }

    private Schedule resolveSchedule(
        Long scheduleId,
        Long ownerId
    )
    {
        // A group can be created before the coach has built a schedule for it
        if (scheduleId == null)
        {
            return null;
        }

        return this.scheduleRepository.findByIdAndOwnerId(scheduleId, ownerId)
            .orElseThrow(() -> new ModelNotFoundException(Schedule.class, scheduleId));
    }
}
