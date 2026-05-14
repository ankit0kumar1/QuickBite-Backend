// service/DeliveryService.java
package com.quickbite.delivery.service;

import com.quickbite.delivery.dto.*;
import com.quickbite.delivery.entity.DeliveryAgent.AgentStatus;
import java.util.List;
import java.util.Map;

public interface DeliveryService {

    // Agent management
    AgentResponse registerAgent(AgentRequest request);

    AgentResponse getAgentById(Integer agentId);

    AgentResponse getAgentByUserId(Integer userId);

    List<AgentResponse> getAvailableAgents();

    List<AgentResponse> getAllAgents();

    AgentResponse updateAgentStatus(
            Integer agentId, AgentStatus status);

    AgentResponse updateLocation(
            Integer agentId,
            LocationUpdateRequest request);

    // Assignment management
    List<Map<String, Object>> getAvailableOrders(
            Integer agentId);

    AssignmentResponse claimOrder(
            Integer agentId, Integer orderId);

    AssignmentResponse assignAgent(
            Integer agentId,
            AssignRequest request);

    AssignmentResponse getAssignmentByOrder(
            Integer orderId);

    List<AssignmentResponse> getMyAssignments(
            Integer agentId);

    AssignmentResponse markPickedUp(Integer assignmentId);

    AssignmentResponse markDelivered(Integer assignmentId);

    AssignmentResponse markFailed(Integer assignmentId);

    // Live tracking
    AssignmentResponse getLiveTracking(Integer orderId);

    // Admin: verify/reject agent
    AgentResponse verifyAgent(Integer agentId);

    AgentResponse rejectAgent(Integer agentId);

    AgentResponse updateAgentRating(Integer agentId, Double rating);

    // Agent earnings summary
    EarningsSummary getEarningsSummary(Integer agentId);
}
