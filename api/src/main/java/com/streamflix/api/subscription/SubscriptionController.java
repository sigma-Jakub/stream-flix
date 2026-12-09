package com.streamflix.api.subscription;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService)
    {
        this.subscriptionService = subscriptionService;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelSubscription(@PathVariable("id") int id, Authentication authentication)
    {
        // check if the user is logged in
        if (authentication == null)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        if (!authentication.isAuthenticated())
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        // check if the user is an account holder
        boolean accountHolder = false;

        for (GrantedAuthority authority : authentication.getAuthorities())
        {
            if ("ROLE_ACCOUNT_HOLDER".equals(authority.getAuthority()))
            {
                accountHolder = true;
            }
        }

        if (!accountHolder)
        {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        int accountId;

        try {
            accountId = Integer.parseInt(authentication.getName());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        if (accountId < 1)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        // subscription ids must be positive
        if (id < 1)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        this.subscriptionService.cancelSubscription(accountId, id);

        // return 204 with no response body
        return ResponseEntity.noContent().build();
    }

    @PutMapping(
            value = "/{id}",
            consumes = {"application/json", "application/xml"},
            produces = {"application/json", "application/xml"}
    )
    public ResponseEntity<SubscriptionResponse> changeSubscription(
            @PathVariable("id") int id,
            @Valid @RequestBody PlanRequest request,
            Authentication authentication
    )
    {
        // check if the user is logged in
        if (authentication == null)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        if (!authentication.isAuthenticated())
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        // only account holders can change their plan
        boolean accountHolder = false;

        for (GrantedAuthority authority : authentication.getAuthorities())
        {
            if ("ROLE_ACCOUNT_HOLDER".equals(authority.getAuthority()))
            {
                accountHolder = true;
            }
        }

        if (!accountHolder)
        {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        // get the account id from authentication
        int accountId;

        try
        {
            accountId = Integer.parseInt(authentication.getName());
        }
        catch (NumberFormatException exception)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        if (accountId < 1)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        if (id < 1)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        SubscriptionResponse subscription = this.subscriptionService.changeSubscription(accountId, id, request.getPlan());

        return ResponseEntity.ok(subscription);
    }
}