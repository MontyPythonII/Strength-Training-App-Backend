package com.workout.backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.workout.backend.dto.athlete.AthleteResponse;
import com.workout.backend.dto.athleteGroup.AthleteGroupRequest;
import com.workout.backend.dto.athleteGroup.AthleteGroupResponse;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.schedules.Schedule;
import com.workout.backend.model.users.User;
import com.workout.backend.repository.AthleteGroupRepository;
import com.workout.backend.repository.ScheduleRepository;
import com.workout.backend.repository.UserRepository;
import com.workout.backend.service.exceptions.InvalidInviteCodeException;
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

    // Also how a coach moves an athlete between groups, since the athlete leaves their current group first
    @Transactional
    public AthleteResponse assignAthlete(
        Long athleteId,
        Long groupId,
        Long ownerId
    )
    {
        User athlete = this.userRepository.findByIdAndCoachId(athleteId, ownerId)
            .orElseThrow(() -> new ModelNotFoundException(User.class, athleteId));

        this.moveAthlete(athlete, this.findOwned(groupId, ownerId));

        return AthleteResponse.from(athlete);
    }

    @Transactional
    public AthleteGroupResponse join(
        Long athleteId,
        UUID inviteCode
    )
    {
        User athlete = this.userRepository.findById(athleteId)
            .orElseThrow(() -> new ModelNotFoundException(User.class, athleteId));

        // Codes from another coach's groups are rejected like unknown ones. Switching coach would hand the new coach this athlete's history, so it isn't allowed here
        AthleteGroup athleteGroup = this.athleteGroupRepository.findByInviteCode(inviteCode)
            .filter(group -> this.isCoachedBy(athlete, group.getOwner()))
            .orElseThrow(() -> new InvalidInviteCodeException());

        this.moveAthlete(athlete, athleteGroup);

        return AthleteGroupResponse.from(athleteGroup);
    }

    @Transactional
    public AthleteGroupResponse regenerateInviteCode(
        Long id,
        Long ownerId
    )
    {
        AthleteGroup athleteGroup = this.findOwned(id, ownerId);
        athleteGroup.regenerateInviteCode();

        return AthleteGroupResponse.from(athleteGroup);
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

    private void moveAthlete(
        User athlete,
        AthleteGroup athleteGroup
    )
    {
        AthleteGroup currentGroup = athlete.getAthleteGroup();

        if (currentGroup != null)
        {
            currentGroup.removeAthlete(athlete);
        }

        athleteGroup.addAthlete(athlete);
    }

    private boolean isCoachedBy(
        User athlete,
        User coach
    )
    {
        return athlete.getCoach() != null && athlete.getCoach().getId().equals(coach.getId());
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
