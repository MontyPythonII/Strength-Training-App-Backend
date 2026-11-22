package com.workout.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.workout.backend.model.users.User;

public interface UserRepository extends JpaRepository<User, Long>
{
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    // Scoped by coach so one coach can't act on another coach's athletes
    Optional<User> findByIdAndCoachId(long id, long coachId);

    List<User> findByCoachId(long coachId);

    List<User> findByCoachIdAndAthleteGroupId(long coachId, long athleteGroupId);
}

