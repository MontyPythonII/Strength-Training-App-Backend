package com.workout.backend.service;


import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.workout.backend.dto.athlete.AthleteResponse;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.users.User;
import com.workout.backend.repository.AthleteGroupRepository;
import com.workout.backend.repository.UserRepository;
import com.workout.backend.service.exceptions.EmailAlreadyRegisteredException;
import com.workout.backend.service.exceptions.IncorrectPasswordException;
import com.workout.backend.service.exceptions.InvalidInviteCodeException;
import com.workout.backend.service.exceptions.ModelNotFoundException;

import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService
{
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AthleteGroupRepository athleteGroupRepository;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AthleteGroupRepository athleteGroupRepository
    )
    {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.athleteGroupRepository = athleteGroupRepository;
    }

    @Transactional
    public User getAthlete(
        Long athleteId,
        Long coachId
    )
    {
        return this.userRepository.findByIdAndCoachId(athleteId, coachId)
            .orElseThrow(() -> new ModelNotFoundException(User.class, athleteId));
    }

    @Transactional
    public List<User> getAthlete(
        Long coachId
    )
    {
        return this.userRepository.findByCoachId(coachId);
    }

    @Transactional 
    public AthleteResponse getAthleteResponse(
        Long athleteId,
        Long coachId
    )
    {
        return AthleteResponse.from(
            this.userRepository.findByIdAndCoachId(athleteId, coachId)
                .orElseThrow(() -> new ModelNotFoundException(User.class, athleteId))
        );
    }

    @Transactional
    public List<AthleteResponse> getAthleteResponses(
        Long coachId
    )
    {
        return this.userRepository.findByCoachId(coachId)
            .stream()
            .map(AthleteResponse::from)
            .toList();
    }

    @Transactional
    public List<AthleteResponse> getAthleteResponses(
        Long coachId,
        Long groupId
    )
    {
        return this.userRepository.findByCoachIdAndAthleteGroupId(coachId, groupId)
            .stream()
            .map(AthleteResponse::from)
            .toList();
    }

    @Transactional
    public User registerCoach(
        String email,
        String displayName,
        String rawPassword
    )
    {
        this.ensureEmailAvailable(email);

        String hash = this.passwordEncoder.encode(rawPassword);

        return this.userRepository.save(User.coach(email, displayName, hash));
    }

    public boolean passwordMatched(User user, String rawPassword)
    {
        return this.passwordEncoder.matches(rawPassword, user.getPasswordHash());
    }

    public User getByEmail(String email)
    {
        // Only called after the login already authenticated, so a missing user here means something is actually broken
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalStateException("Authenticated user missing: " + email));
    }

    @Transactional
    public User registerAthlete(
        UUID code,
        String email,
        String displayName,
        String rawPassword
    )
    {
        AthleteGroup athleteGroup = this.athleteGroupRepository.findByInviteCode(code)
            .orElseThrow(() -> new InvalidInviteCodeException());

        this.ensureEmailAvailable(email);

        String hash = this.passwordEncoder.encode(rawPassword);

        return this.userRepository.save(User.athlete(athleteGroup, email, displayName, hash));
    }

    @Transactional(readOnly = true)
    public User getAuthenticatedUser(Long id)
    {
        // A token can outlive its account (deleted user, reset dev database). 401 sends the app back to login, where a 404 would leave it stuck.
        return this.userRepository.findById(id)
            .orElseThrow(() -> new BadCredentialsException("No account for token subject " + id));
    }


    // Tokens issued before the change stay valid until they expire, since they're stateless and nothing tracks them
    @Transactional
    public void changePassword(
        Long userId,
        String currentPassword,
        String newPassword
    )
    {
        User user = this.getAuthenticatedUser(userId);

        if (!this.passwordMatched(user, currentPassword))
        {
            throw new IncorrectPasswordException();
        }

        user.setPasswordHash(this.passwordEncoder.encode(newPassword));
    }

    private void ensureEmailAvailable(String email)
    {
        if (this.userRepository.existsByEmail(email))
        {
            throw new EmailAlreadyRegisteredException(email);
        }
    }
}
