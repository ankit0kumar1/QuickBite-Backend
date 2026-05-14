package com.quickbite.review.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "delivery-service")
public interface DeliveryServiceClient {

    @PutMapping("/api/v1/delivery/agents/{agentId}/rating")
    void updateAgentRating(
        @PathVariable Integer agentId,
        @RequestParam double rating
    );
}
