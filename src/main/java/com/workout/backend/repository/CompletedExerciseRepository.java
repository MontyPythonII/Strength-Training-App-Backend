package com.workout.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.workout.backend.model.exercises.CompletedExercise;

public interface CompletedExerciseRepository extends JpaRepository<CompletedExercise, Long>
{
    Optional<CompletedExercise> findByIdAndCompletedRoutineAthleteId(long id, long athleteId);

    List<CompletedExercise> findByCompletedRoutineAthleteId(long athleteId);

    @Query("""
    select ce from CompletedExercise ce
    where ce.completedRoutine.athlete.id = :athleteId and ce.name = :name
    order by ce.completedRoutine.completedAt asc
    """)
    List<CompletedExercise> findByOwnerIdAndName(@Param("athleteId") long athleteId, @Param("name") String name);

    // Only athletes currently in the group count, so history from someone who has left drops out of the group's numbers
    @Query("""
    select ce from CompletedExercise ce
    where ce.completedRoutine.athlete.athleteGroup.id = :groupId and ce.name = :name
    order by ce.completedRoutine.completedOn asc
    """)
    List<CompletedExercise> findByGroupIdAndName(@Param("groupId") long groupId, @Param("name") String name);
}