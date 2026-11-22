package com.workout.backend.service;

import java.util.List;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.workout.backend.dto.exercise.AthleteExerciseAveragedProgressResponse;
import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.dto.exercise.ExerciseRequest;
import com.workout.backend.dto.exercise.ExerciseResponse;
import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.Exercise;
import com.workout.backend.model.routines.Routine;
import com.workout.backend.model.users.User;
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

    public ExerciseService(
        UserRepository userRepository,
        UserService userService,
        ExerciseRepository exerciseRepository,
        CompletedExerciseRepository completedExerciseRepository
    )
    {
        this.userRepository = userRepository;
        this.userService = userService;
        this.exerciseRepository = exerciseRepository;
        this.completedExerciseRepository = completedExerciseRepository;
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

    @Transactional
    public List<AthleteExerciseAveragedProgressResponse> getAthleteExerciseProgressResponses(
        Long athleteId,
        String exerciseName,
        Long coachId
    )
    {
        // Check if the coach can access the athlete
        this.userService.getAthlete(athleteId, coachId);

        List<CompletedExercise> exercises = this.completedExerciseRepository.findByOwnerIdAndName(athleteId, exerciseName);

        return exercises
            .stream()
            .map(AthleteExerciseAveragedProgressResponse::from)
            .toList();
    }

    @Transactional
    public List<CompletedExerciseResponse> getCompletedExerciseResponses(
        Long athleteId,
        String exerciseName,
        Long coachId
    )
    {
        // Check if the coach can access the athlete
        this.userService.getAthlete(athleteId, coachId);

        List<CompletedExercise> exercises = this.completedExerciseRepository.findByOwnerIdAndName(athleteId, exerciseName);

        return exercises
            .stream()
            .map(CompletedExerciseResponse::from)
            .toList();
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
