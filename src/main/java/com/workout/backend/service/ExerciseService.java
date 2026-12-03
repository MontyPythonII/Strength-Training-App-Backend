package com.workout.backend.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.workout.backend.dto.exercise.AthleteExerciseAveragedProgressResponse;
import com.workout.backend.dto.exercise.AthleteExerciseMaxProgressResponse;
import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.dto.exercise.ExerciseRequest;
import com.workout.backend.dto.exercise.ExerciseResponse;
import com.workout.backend.dto.exercise.GroupExerciseAveragedProgress;
import com.workout.backend.dto.exercise.GroupExerciseMaxProgress;
import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.Exercise;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.routines.Routine;
import com.workout.backend.model.users.User;
import com.workout.backend.repository.AthleteGroupRepository;
import com.workout.backend.repository.CompletedExerciseRepository;
import com.workout.backend.repository.ExerciseRepository;
import com.workout.backend.repository.UserRepository;
import com.workout.backend.service.exceptions.DuplicateExerciseNameException;
import com.workout.backend.service.exceptions.ModelInUseException;
import com.workout.backend.service.exceptions.ModelNotFoundException;

@Service
public class ExerciseService
{
    private final UserRepository userRepository;
    private final UserService userService;
    private final ExerciseRepository exerciseRepository;
    private final CompletedExerciseRepository completedExerciseRepository;
    private final AthleteGroupRepository athleteGroupRepository;

    public ExerciseService(
        UserRepository userRepository,
        UserService userService,
        ExerciseRepository exerciseRepository,
        CompletedExerciseRepository completedExerciseRepository,
        AthleteGroupRepository athleteGroupRepository
    )
    {
        this.userRepository = userRepository;
        this.userService = userService;
        this.exerciseRepository = exerciseRepository;
        this.completedExerciseRepository = completedExerciseRepository;
        this.athleteGroupRepository = athleteGroupRepository;
    }

    @Transactional
    public ExerciseResponse create(
        Long ownerId,
        ExerciseRequest request
    )
    {
        if (this.exerciseRepository.existsByOwnerIdAndNameIgnoreCase(ownerId, request.name()))
        {
            throw new DuplicateExerciseNameException(request.name());
        }

        User owner = this.userRepository.getReferenceById(ownerId);

        Exercise exercise = request.toEntity();
        exercise.setOwner(owner);

        return ExerciseResponse.from(this.saveUniquelyNamed(exercise));
    }

    @Transactional(readOnly = true)
    public ExerciseResponse get(
        Long ownerId,
        Long exerciseId
    )
    {
        return ExerciseResponse.from(this.findOwned(ownerId, exerciseId));
    }

    @Transactional(readOnly = true)
    public List<ExerciseResponse> get(
        Long ownerId
    )
    {
        List<Exercise> exercises = this.exerciseRepository.findByOwnerId(ownerId);

        return exercises
            .stream()
            .map(ExerciseResponse::from)
            .toList();
    }

    @Transactional
    public ExerciseResponse update(
        Long ownerId,
        Long exerciseId,
        ExerciseRequest request
    )
    {
        Exercise exercise = this.findOwned(ownerId, exerciseId);

        if (this.exerciseRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, request.name(), exerciseId))
        {
            throw new DuplicateExerciseNameException(request.name());
        }

        // IDENTITY ids make Hibernate insert new sets the moment they're cascaded, ahead of the orphan deletes, so the old sets have to be gone first or set_number collides
        exercise.getSets().clear();
        this.exerciseRepository.flush();

        request.applyTo(exercise);

        return ExerciseResponse.from(this.saveUniquelyNamed(exercise));
    }

    @Transactional
    public void delete(
        Long ownerId,
        Long exerciseId
    )
    {
        Exercise exercise = this.findOwned(ownerId, exerciseId);

        if (!exercise.getRoutines().isEmpty())
        {
            List<String> routineNames = exercise.getRoutines()
                .stream()
                .map(Routine::getName)
                .toList();

            throw new ModelInUseException(Exercise.class, exerciseId, "routines", routineNames);
        }

        this.exerciseRepository.delete(exercise);
    }

    @Transactional(readOnly = true)
    public List<AthleteExerciseAveragedProgressResponse> getAthleteExerciseAveragedProgressResponses(
        Long athleteId,
        String exerciseName,
        Long coachId
    )
    {
        this.ensureCoachesAthlete(athleteId, coachId);

        return this.getOwnExerciseAveragedProgressResponses(athleteId, exerciseName);
    }

    // The "own" methods are for athletes reading their own history. The id comes from their token, so there's no coach to check against
    @Transactional(readOnly = true)
    public List<AthleteExerciseAveragedProgressResponse> getOwnExerciseAveragedProgressResponses(
        Long athleteId,
        String exerciseName
    )
    {
        return this.mapLoggedExercises(athleteId, exerciseName, AthleteExerciseAveragedProgressResponse::from);
    }

    @Transactional(readOnly = true)
    public List<AthleteExerciseMaxProgressResponse> getAthleteExerciseMaxProgressResponses(
        Long athleteId,
        String exerciseName,
        Long coachId
    )
    {
        this.ensureCoachesAthlete(athleteId, coachId);

        return this.getOwnExerciseMaxProgressResponses(athleteId, exerciseName);
    }

    @Transactional(readOnly = true)
    public List<AthleteExerciseMaxProgressResponse> getOwnExerciseMaxProgressResponses(
        Long athleteId,
        String exerciseName
    )
    {
        return this.mapLoggedExercises(athleteId, exerciseName, AthleteExerciseMaxProgressResponse::from);
    }

    @Transactional(readOnly = true)
    public List<GroupExerciseAveragedProgress> getGroupExerciseAveragedProgressResponses(
        Long groupId,
        String exerciseName,
        Long coachId
    )
    {
        return this.groupExerciseProgressByDay(groupId, exerciseName, coachId, GroupExerciseAveragedProgress::from);
    }

    @Transactional(readOnly = true)
    public List<GroupExerciseMaxProgress> getGroupExerciseMaxProgressResponses(
        Long groupId,
        String exerciseName,
        Long coachId
    )
    {
        return this.groupExerciseProgressByDay(groupId, exerciseName, coachId, GroupExerciseMaxProgress::from);
    }

    @Transactional(readOnly = true)
    public List<CompletedExerciseResponse> getCompletedExerciseResponses(
        Long athleteId,
        String exerciseName,
        Long coachId
    )
    {
        this.ensureCoachesAthlete(athleteId, coachId);

        return this.getOwnCompletedExerciseResponses(athleteId, exerciseName);
    }

    @Transactional(readOnly = true)
    public List<CompletedExerciseResponse> getOwnCompletedExerciseResponses(
        Long athleteId,
        String exerciseName
    )
    {
        return this.mapLoggedExercises(athleteId, exerciseName, CompletedExerciseResponse::from);
    }

    @Transactional(readOnly = true)
    public List<String> getLoggedExerciseNames(
        Long athleteId,
        Long coachId
    )
    {
        this.ensureCoachesAthlete(athleteId, coachId);

        return this.getOwnLoggedExerciseNames(athleteId);
    }

    @Transactional(readOnly = true)
    public List<String> getOwnLoggedExerciseNames(
        Long athleteId
    )
    {
        return this.completedExerciseRepository.findLoggedNamesByAthleteId(athleteId);
    }

    @Transactional(readOnly = true)
    public List<String> getGroupLoggedExerciseNames(
        Long groupId,
        Long coachId
    )
    {
        this.ensureOwnsGroup(groupId, coachId);

        return this.completedExerciseRepository.findLoggedNamesByGroupId(groupId);
    }

    private <T> List<T> mapLoggedExercises(
        Long athleteId,
        String exerciseName,
        Function<CompletedExercise, T> toResponse
    )
    {
        return this.completedExerciseRepository.findByOwnerIdAndName(athleteId, exerciseName)
            .stream()
            .map(toResponse)
            .toList();
    }

    // Athletes finish at different times, so the group's logs are bucketed by calendar day and each day becomes one point. The TreeMap keeps the days in chronological order for charting
    private <T> List<T> groupExerciseProgressByDay(
        Long groupId,
        String exerciseName,
        Long coachId,
        BiFunction<LocalDate, List<CompletedExercise>, T> toProgress
    )
    {
        this.ensureOwnsGroup(groupId, coachId);

        Map<LocalDate, List<CompletedExercise>> exercisesByDay = this.completedExerciseRepository
            .findByGroupIdAndName(groupId, exerciseName)
            .stream()
            .collect(Collectors.groupingBy(
                exercise -> exercise.getCompletedRoutine().getCompletedOn(),
                TreeMap::new,
                Collectors.toList()
            ));

        return exercisesByDay.entrySet()
            .stream()
            .map(entry -> toProgress.apply(entry.getKey(), entry.getValue()))
            .toList();
    }

    // Both checks throw a 404 so a coach can't tell another coach's athlete or group apart from one that doesn't exist
    private void ensureCoachesAthlete(
        Long athleteId,
        Long coachId
    )
    {
        this.userService.getAthlete(athleteId, coachId);
    }

    private void ensureOwnsGroup(
        Long groupId,
        Long coachId
    )
    {
        this.athleteGroupRepository.findByIdAndOwnerId(groupId, coachId)
            .orElseThrow(() -> new ModelNotFoundException(AthleteGroup.class, groupId));
    }

    // Flushed so new sets get their ids before the response is built, and so a duplicate name from a concurrent request fails here where it can be turned into a 409
    private Exercise saveUniquelyNamed(Exercise exercise)
    {
        try
        {
            return this.exerciseRepository.saveAndFlush(exercise);
        }
        catch (DataIntegrityViolationException exception)
        {
            if (exception.getCause() instanceof ConstraintViolationException violation
                && "uq_exercise_owner_name".equals(violation.getConstraintName()))
            {
                throw new DuplicateExerciseNameException(exercise.getName());
            }

            throw exception;
        }
    }

    private Exercise findOwned(
        Long ownerId,
        Long exerciseId
    )
    {
        return this.exerciseRepository.findByIdAndOwnerId(exerciseId, ownerId)
            .orElseThrow(() -> new ModelNotFoundException(Exercise.class, exerciseId));
    }
}
