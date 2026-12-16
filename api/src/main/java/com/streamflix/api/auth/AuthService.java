package com.streamflix.api.auth;

import com.streamflix.api.common.FieldValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

@Service
public class AuthService
{
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_DEACTIVATED = "deactivated";
    private static final int TOKEN_EXPIRY_IN_SECONDS = 28800;
    private static final int ACTIVATION_EXPIRY_IN_SECONDS = 86400;
    private static final String TOKEN_TYPE = "Bearer";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String WRONG_CREDENTIALS = "Wrong email or password";
    private final AuthRepository authRepository;
    private final TokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final PwnedPasswordsClient pwnedPasswordsClient;
    private final ActivationMailer activationMailer;

    public AuthService(AuthRepository authRepository,
                       TokenGenerator tokenGenerator,
                       PasswordEncoder passwordEncoder,
                       PwnedPasswordsClient pwnedPasswordsClient,
                       ActivationMailer activationMailer)
    {
        this.authRepository = authRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.pwnedPasswordsClient = pwnedPasswordsClient;
        this.activationMailer = activationMailer;
    }

    public Token login(String email, String password)
    {
        LoginAccount account = this.authRepository.findLoginAccount(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, WRONG_CREDENTIALS));

        if (account.blockedUntil() != null && account.blockedUntil().isAfter(LocalDateTime.now(ZoneOffset.UTC)))
        {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is temporarily blocked after too many failed login attempts. Try again later.");
        }

        if (!this.passwordEncoder.matches(password, account.passwordHash()))
        {
            this.authRepository.recordFailedLogin(account.id());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, WRONG_CREDENTIALS);
        }

        if (Objects.equals(account.status(), STATUS_PENDING) || Objects.equals(account.status(), STATUS_DEACTIVATED))
        {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not active");
        }

        String token = this.tokenGenerator.newToken();

        this.authRepository.createAccessToken(account.id(), this.tokenGenerator.hash(token), LocalDateTime.now(ZoneOffset.UTC).plusSeconds(TOKEN_EXPIRY_IN_SECONDS));

        return new Token(token, TOKEN_TYPE, TOKEN_EXPIRY_IN_SECONDS, account.applicationRole().toUpperCase());
    }

    public void logout(String authorizationHeader)
    {
        this.authRepository.revokeAccessToken(this.tokenGenerator.hash(authorizationHeader.substring(BEARER_PREFIX.length())));
    }

    public Account register(String email, String password)
    {
        if (this.pwnedPasswordsClient.isLeaked(password))
        {
            throw new FieldValidationException("password", "leaked", "This password has appeared in a known data breach. Choose another one.");
        }

        String passwordHash = this.passwordEncoder.encode(password);
        String token = this.tokenGenerator.newToken();
        String tokenHash = this.tokenGenerator.hash(token);
        LocalDateTime expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusSeconds(ACTIVATION_EXPIRY_IN_SECONDS);

        int accountId = this.authRepository.registerAccount(email, passwordHash, tokenHash, expiresAt);

        this.activationMailer.sendActivationMail(email, token);

        return new Account(accountId, email, false);
    }
}
