// controller/DeliveryController.java
package com.quickbite.delivery.controller;

import com.quickbite.delivery.dto.*;
import com.quickbite.delivery.dto.EarningsSummary;
import com.quickbite.delivery.entity.DeliveryAgent
        .AgentStatus;
import com.quickbite.delivery.service.DeliveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/delivery")
@RequiredArgsConstructor
@Slf4j
public class DeliveryController {

    private final DeliveryService deliveryService;

    // ─── Agent Registration ───────────────────────────

    // POST /api/v1/delivery/agents/register
    @PostMapping("/agents/register")
    public ResponseEntity<AgentResponse> registerAgent(
            @Valid @RequestBody AgentRequest request,
            @RequestHeader("X-User-Id") Integer userId) {

        // Set userId from gateway header
        request.setUserId(userId);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(deliveryService.registerAgent(request));
    }

    // GET /api/v1/delivery/agents/me
    @GetMapping("/agents/me")
    public ResponseEntity<AgentResponse> getMyProfile(
            @RequestHeader("X-User-Id") Integer userId) {

        return ResponseEntity.ok(
            deliveryService.getAgentByUserId(userId));
    }

    // GET /api/v1/delivery/agents/{agentId}
    @GetMapping("/agents/{agentId}")
    public ResponseEntity<AgentResponse> getAgentById(
            @PathVariable Integer agentId) {

        return ResponseEntity.ok(
            deliveryService.getAgentById(agentId));
    }

    // GET /api/v1/delivery/agents/available
    @GetMapping("/agents/available")
    public ResponseEntity<List<AgentResponse>>
            getAvailableAgents(
                @RequestHeader("X-User-Role")
                    String role) {

        // Only admin/restaurant can see available agents
        if (!"ADMIN".equals(role)
                && !"OWNER".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity.ok(
            deliveryService.getAvailableAgents());
    }

    // GET /api/v1/delivery/agents
    @GetMapping("/agents")
    public ResponseEntity<List<AgentResponse>> getAllAgents(
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity.ok(
            deliveryService.getAllAgents());
    }

    // ─── Agent Status & Location ──────────────────────

    // PUT /api/v1/delivery/agents/status?status=ONLINE
    @PutMapping("/agents/status")
    public ResponseEntity<AgentResponse> updateStatus(
            @RequestParam AgentStatus status,
            @RequestHeader("X-User-Id") Integer userId) {

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);

        return ResponseEntity.ok(
            deliveryService.updateAgentStatus(
                agent.getAgentId(), status));
    }

    // PUT /api/v1/delivery/agents/location
    @PutMapping("/agents/location")
    public ResponseEntity<AgentResponse> updateLocation(
            @Valid @RequestBody LocationUpdateRequest req,
            @RequestHeader("X-User-Id") Integer userId) {

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);

        return ResponseEntity.ok(
            deliveryService.updateLocation(
                agent.getAgentId(), req));
    }

    // ─── Assignment Management ────────────────────────

    // GET /api/v1/delivery/assignments/available
    // Online verified agents see prepared, unassigned orders.
    @GetMapping("/assignments/available")
    public ResponseEntity<List<Map<String, Object>>>
            getAvailableOrders(
                @RequestHeader("X-User-Id")
                    Integer userId,
                @RequestHeader("X-User-Role")
                    String role) {

        if (!"AGENT".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);

        return ResponseEntity.ok(
            deliveryService.getAvailableOrders(
                agent.getAgentId()));
    }

    // POST /api/v1/delivery/assignments/claim/{orderId}
    @PostMapping("/assignments/claim/{orderId}")
    public ResponseEntity<AssignmentResponse> claimOrder(
            @PathVariable Integer orderId,
            @RequestHeader("X-User-Id") Integer userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"AGENT".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(deliveryService.claimOrder(
                agent.getAgentId(), orderId));
    }

    // POST /api/v1/delivery/assignments/assign/{agentId}
    // Called by admin/restaurant to assign an agent
    @PostMapping("/assignments/assign/{agentId}")
    public ResponseEntity<AssignmentResponse> assignAgent(
            @PathVariable Integer agentId,
            @Valid @RequestBody AssignRequest request,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equals(role)
                && !"OWNER".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(deliveryService.assignAgent(
                agentId, request));
    }

    // GET /api/v1/delivery/assignments/order/{orderId}
    @GetMapping("/assignments/order/{orderId}")
    public ResponseEntity<AssignmentResponse>
            getByOrder(@PathVariable Integer orderId) {

        return ResponseEntity.ok(
            deliveryService.getAssignmentByOrder(orderId));
    }

    // GET /api/v1/delivery/assignments/my
    // Agent sees their own assignments
    @GetMapping("/assignments/my")
    public ResponseEntity<List<AssignmentResponse>>
            getMyAssignments(
                @RequestHeader("X-User-Id")
                    Integer userId) {

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);

        return ResponseEntity.ok(
            deliveryService.getMyAssignments(
                agent.getAgentId()));
    }

    // ─── Delivery Status Updates (Agent actions) ──────

    // PUT /api/v1/delivery/assignments/{id}/pickup
    @PutMapping("/assignments/{id}/pickup")
    public ResponseEntity<AssignmentResponse> markPickedUp(
            @PathVariable Integer id,
            @RequestHeader("X-User-Role") String role) {

        if (!"AGENT".equals(role)
                && !"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity.ok(
            deliveryService.markPickedUp(id));
    }

    // PUT /api/v1/delivery/assignments/{id}/deliver
    @PutMapping("/assignments/{id}/deliver")
    public ResponseEntity<AssignmentResponse> markDelivered(
            @PathVariable Integer id,
            @RequestHeader("X-User-Role") String role) {

        if (!"AGENT".equals(role)
                && !"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity.ok(
            deliveryService.markDelivered(id));
    }

    // PUT /api/v1/delivery/assignments/{id}/fail
    @PutMapping("/assignments/{id}/fail")
    public ResponseEntity<AssignmentResponse> markFailed(
            @PathVariable Integer id,
            @RequestHeader("X-User-Role") String role) {

        if (!"AGENT".equals(role)
                && !"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }

        return ResponseEntity.ok(
            deliveryService.markFailed(id));
    }

    // ─── Live Tracking ────────────────────────────────

    // GET /api/v1/delivery/track/{orderId}
    // Customer tracks their order in real time
    @GetMapping("/track/{orderId}")
    public ResponseEntity<AssignmentResponse> trackOrder(
            @PathVariable Integer orderId) {

        return ResponseEntity.ok(
            deliveryService.getLiveTracking(orderId));
    }

    // ─── Admin: Agent Verification ────────────────────

    // PUT /api/v1/delivery/agents/{agentId}/verify
    @PutMapping("/agents/{agentId}/verify")
    public ResponseEntity<AgentResponse> verifyAgent(
            @PathVariable Integer agentId,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }
        return ResponseEntity.ok(
            deliveryService.verifyAgent(agentId));
    }

    // PUT /api/v1/delivery/agents/{agentId}/reject
    @PutMapping("/agents/{agentId}/reject")
    public ResponseEntity<AgentResponse> rejectAgent(
            @PathVariable Integer agentId,
            @RequestHeader("X-User-Role") String role) {

        return rejectAgentForAdmin(agentId, role);
    }

    // PUT /api/v1/delivery/agents/{agentId}/deactivate
    @PutMapping("/agents/{agentId}/deactivate")
    public ResponseEntity<AgentResponse> deactivateAgent(
            @PathVariable Integer agentId,
            @RequestHeader("X-User-Role") String role) {

        return rejectAgentForAdmin(agentId, role);
    }

    // DELETE /api/v1/delivery/agents/{agentId}
    @DeleteMapping("/agents/{agentId}")
    public ResponseEntity<AgentResponse> deleteAgent(
            @PathVariable Integer agentId,
            @RequestHeader("X-User-Role") String role) {

        return rejectAgentForAdmin(agentId, role);
    }

    // PUT /api/v1/delivery/agents/{agentId}/rating?rating=4.5
    @PutMapping("/agents/{agentId}/rating")
    public ResponseEntity<AgentResponse> updateAgentRating(
            @PathVariable Integer agentId,
            @RequestParam Double rating) {

        return ResponseEntity.ok(
            deliveryService.updateAgentRating(agentId, rating));
    }

    // ─── Agent Earnings ───────────────────────────────

    // GET /api/v1/delivery/agents/me/earnings
    @GetMapping("/agents/me/earnings")
    public ResponseEntity<EarningsSummary> getMyEarnings(
            @RequestHeader("X-User-Id") Integer userId) {

        AgentResponse agent =
            deliveryService.getAgentByUserId(userId);
        return ResponseEntity.ok(
            deliveryService.getEarningsSummary(
                agent.getAgentId()));
    }

    private ResponseEntity<AgentResponse> rejectAgentForAdmin(
            Integer agentId, String role) {

        if (!"ADMIN".equals(role)) {
            return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .build();
        }
        return ResponseEntity.ok(
            deliveryService.rejectAgent(agentId));
    }
}
