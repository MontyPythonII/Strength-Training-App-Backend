package com.workout.backend.repository;

import com.workout.backend.model.exercises.Exercise;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExerciseRepository extends JpaRepository<Exercise, Long>
{
    Optional<Exercise> findByIdAndOwnerId(long id, long ownerId);

    List<Exercise> findByOwnerId(long ownerId);


    List<Exercise> findByOwnerIdAndIdIn(long ownerId, Collection<Long> ids);

    boolean existsByOwnerIdAndNameIgnoreCase(long ownerId, String name);

    // Skips the exercise being edited so saving it without changing the name still works
    boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(long ownerId, String name, long id);

}
