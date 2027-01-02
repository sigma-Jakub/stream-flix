package com.streamflix.api.subscription;

import com.streamflix.api.common.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class SubscriptionService
{
    private final SubscriptionRepository subscriptionRepository;

    public SubscriptionService(SubscriptionRepository subscriptionRepository)
    {
        this.subscriptionRepository = subscriptionRepository;
    }

    // lists the available subscription plans
    @Transactional(readOnly = true)
    public Page<PlanResponse> listPlans(int page, int size)
    {
        List<PlanResponse> plans = this.subscriptionRepository.findPlans(page, size);
        int total = this.subscriptionRepository.countPlans();

        return Page.of(plans, page, size, total);
    }

    // lists the logged-in account's subscriptions (including trial)
    @Transactional(readOnly = true)
    public Page<SubscriptionResponse> listSubscriptions(int accountId, int page, int size)
    {
        List<SubscriptionResponse> subscriptions = this.subscriptionRepository.findByAccountId(accountId, page, size);
        int total = this.subscriptionRepository.countByAccountId(accountId);

        return Page.of(subscriptions, page, size, total);
    }

    // reads one subscription belonging to the logged-in account
    public SubscriptionResponse getSubscription(int accountId, int subscriptionId)
    {
        Optional<SubscriptionResponse> subscription = this.subscriptionRepository.findById(accountId, subscriptionId);

        if (subscription.isEmpty())
        {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return subscription.get();
    }

    // asks the repository to cancel the subscription
    public void cancelSubscription(int accountId, int subscriptionId)
    {
        this.subscriptionRepository.cancelSubscription(accountId, subscriptionId);
    }

    // changes the plan and returns the new subscription
    public SubscriptionResponse changeSubscription(int accountId, int subscriptionId, String plan)
    {
        return this.subscriptionRepository.changeSubscription(accountId, subscriptionId, plan);
    }

    // takes out a paid subscription and returns the new subscription
    public SubscriptionResponse takeOutSubscription(int accountId, String plan)
    {
        return this.subscriptionRepository.takeOutSubscription(accountId, plan);
    }
}
