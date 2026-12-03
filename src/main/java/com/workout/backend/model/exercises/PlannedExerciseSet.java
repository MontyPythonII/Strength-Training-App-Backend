package com.workout.backend.model.exercises;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A set the coach had planned, copied into the athlete's log at the moment they record it so planned and actual can still be compared after the coach edits the exercise.
 */
@Entity
@Table(name = "completed_exercise_planned_set")
public class PlannedExerciseSet extends BaseExerciseSet
{
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "completed_exercise_id", nullable = false)
    private CompletedExercise completedExercise;

    protected PlannedExerciseSet() {}

    private PlannedExerciseSet(ExerciseSet set)
    {
        super(set.getSetNumber(), set.getWeight(), set.getReps(), set.getDistance(), set.getTimeSeconds());
    }

    public static PlannedExerciseSet copyOf(ExerciseSet set)
    {
        return new PlannedExerciseSet(set);
    }

    public CompletedExercise getCompletedExercise()
    {
        return this.completedExercise;
    }

    // Package-private so the link is only set through CompletedExercise, which keeps both sides in sync
    void setCompletedExercise(CompletedExercise completedExercise)
    {
        this.completedExercise = completedExercise;
    }
}
