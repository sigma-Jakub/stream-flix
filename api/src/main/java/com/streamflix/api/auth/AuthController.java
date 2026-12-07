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
}
