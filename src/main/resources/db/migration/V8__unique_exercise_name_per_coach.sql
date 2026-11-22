-- Earlier exercise creation allowed one coach to reuse a name. Rename the later duplicates instead of deleting them, since they may be in routines or athlete history.
UPDATE exercise e
SET name = LEFT(sub.name, 90) || ' (' || sub.rn || ')'
FROM (
    SELECT id, name, ROW_NUMBER() OVER (PARTITION BY owner_id, LOWER(name) ORDER BY id) AS rn
    FROM exercise
) sub
WHERE e.id = sub.id AND sub.rn > 1;

-- Case-insensitive so "Back Squat" and "back squat" can't both exist for one coach
CREATE UNIQUE INDEX uq_exercise_owner_name ON exercise (owner_id, LOWER(name));
