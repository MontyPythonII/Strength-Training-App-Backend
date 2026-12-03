-- The coach's planned sets as they were when the athlete logged the exercise, so planned vs actual still lines up after the template is edited. Workouts logged before this migration have no rows here.
CREATE TABLE completed_exercise_planned_set (
    id                    BIGSERIAL PRIMARY KEY,
    completed_exercise_id BIGINT  NOT NULL REFERENCES completed_exercise(id) ON DELETE CASCADE,
    set_number            INTEGER NOT NULL,
    weight                NUMERIC(6,2),
    reps                  INTEGER,
    distance              INTEGER,
    time_seconds          INTEGER,
    UNIQUE (completed_exercise_id, set_number)
);
