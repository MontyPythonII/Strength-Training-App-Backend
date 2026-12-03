package com.workout.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.auth.ChangePasswordRequest;
import com.workout.backend.dto.auth.LoginRequest;
import com.workout.backend.dto.auth.RegisterAthleteRequest;
import com.workout.backend.dto.auth.RegisterCoachRequest;
import com.workout.backend.dto.auth.TokenResponse;
import com.workout.backend.dto.auth.UserResponse;
import com.workout.backend.model.users.User;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.TokenService;
import com.workout.backend.service.UserService;

import jakarta.validation.Valid;

/*
 * Account creation, login, and the signed-in user's own profile. Only /me and its sub-routes need a token.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController
{
    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final TokenService tokenService;

    public AuthController(AuthenticationManager authenticationManager, UserService userService, TokenService tokenService)
    {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.tokenService = tokenService;
    }

    @PostMapping("/coach/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerCoach(
        @Valid @RequestBody RegisterCoachRequest request
    )
    {
        User user = this.userService.registerCoach(request.email(), request.displayName(), request.password());

        return UserResponse.from(user);
    }

    @PostMapping("/athlete/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerAthlete(
        @Valid @RequestBody RegisterAthleteRequest request
    )
    {
        User user = this.userService.registerAthlete(request.inviteCode(), request.email(), request.displayName(), request.password());

        return UserResponse.from(user);
    }

    @PostMapping("/login")
    public TokenResponse login(
        @Valid @RequestBody LoginRequest request
    )
    {
        // Throws on bad credentials, so getting past this means the user exists and the password matched
        this.authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        User user = this.userService.getByEmail(request.email());

        return new TokenResponse(this.tokenService.issueToken(user));
    }

    @GetMapping("/me")
    public UserResponse me(
        @CurrentUserId Long userId
    )
    {
        return UserResponse.from(this.userService.getAuthenticatedUser(userId));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
        @Valid @RequestBody ChangePasswordRequest request,
        @CurrentUserId Long userId
    )
    {
        this.userService.changePassword(userId, request.currentPassword(), request.newPassword());
    }

}
