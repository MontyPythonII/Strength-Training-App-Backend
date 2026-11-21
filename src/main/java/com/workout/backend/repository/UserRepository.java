package com.workout.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.workout.backend.model.users.User;

public interface UserRepository extends JpaRepository<User, Long>
{
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    // Scoped by coach so one coach can't act on another coach's athletes
    Optional<User> findByIdAndCoachId(Long id, Long coachId);
}

