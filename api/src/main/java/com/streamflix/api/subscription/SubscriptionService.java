package com.streamflix.api.subscription;

import org.springframework.stereotype.Service;

@Service
public class SubscriptionService
{
    private final SubscriptionRepository subscriptionRepository;

    public SubscriptionService(SubscriptionRepository subscriptionRepository)
    {
        this.subscriptionRepository = subscriptionRepository;
    }

    // asks the repository to cancel the subscription
    public void cancelSubscription(int accountId, int subscriptionId)
    {
        subscriptionRepository.cancelSubscription(accountId, subscriptionId);
    }
}
