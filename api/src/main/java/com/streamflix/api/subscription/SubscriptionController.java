package com.streamflix.api.subscription;

import java.net.URI;
import org.springframework.web.bind.annotation.PostMapping;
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
import com.streamflix.api.common.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService)
    {
        this.subscriptionService = subscriptionService;
    }

    // U1: list available plans (public, no login needed)
    @GetMapping(value = "/plans", produces = {"application/json", "application/xml"})
    public ResponseEntity<Page<PlanResponse>> listPlans(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size
    )
    {
        Page<PlanResponse> plans = this.subscriptionService.listPlans(page, size);

        return ResponseEntity.ok(plans);
    }

    // U2: list the logged-in account's subscriptions (including trial)
    @GetMapping(produces = {"application/json", "application/xml"})
    public ResponseEntity<Page<SubscriptionResponse>> listSubscriptions(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication
    )
    {
        int accountId = this.getAccountId(authentication);

        Page<SubscriptionResponse> subscriptions = this.subscriptionService.listSubscriptions(accountId, page, size);

        return ResponseEntity.ok(subscriptions);
    }

    // U3: read one subscription belonging to the logged-in account
    @GetMapping(value = "/{id}", produces = {"application/json", "application/xml"})
    public ResponseEntity<SubscriptionResponse> getSubscription(
            @PathVariable("id") int id,
            Authentication authentication
    )
    {
        int accountId = this.getAccountId(authentication);

        if (id < 1)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        SubscriptionResponse subscription = this.subscriptionService.getSubscription(accountId, id);

        return ResponseEntity.ok(subscription);
    }

    // U4: take out a paid subscription (and apply invitation discount if eligible)
    @PostMapping(
            consumes = {"application/json", "application/xml"},
            produces = {"application/json", "application/xml"}
    )
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @Valid @RequestBody PlanRequest request,
            Authentication authentication
    )
    {
        int accountId = this.getAccountId(authentication);

        SubscriptionResponse subscription = this.subscriptionService.takeOutSubscription(accountId, request.getPlan());

        URI location = URI.create("/v1/subscriptions/" + subscription.getId());

        return ResponseEntity.created(location).body(subscription);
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

    // checks that the user is logged in as an account holder and returns their account id
    private int getAccountId(Authentication authentication)
    {
        if (authentication == null || !authentication.isAuthenticated())
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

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

        return accountId;
    }
}