package com.streamflix.api.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/auth")
public class AuthController
{
    private final AuthService authService;

    public AuthController(AuthService authService)
    {
        this.authService = authService;
    }

    @PostMapping("/tokens")
    public ResponseEntity<Token> login(@Valid @RequestBody LoginRequest request)
    {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(this.authService.login(request.email(), request.password()));
    }

    @DeleteMapping("/tokens/current")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authorizationHeader)
    {
        this.authService.logout(authorizationHeader);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PostMapping("/registrations")
    public ResponseEntity<Account> register(@Valid @RequestBody RegistrationRequest request)
    {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(this.authService.register(request.email(), request.password()));
    }
}
