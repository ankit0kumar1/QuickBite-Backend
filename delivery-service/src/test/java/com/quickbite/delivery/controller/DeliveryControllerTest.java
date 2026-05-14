package com.quickbite.delivery.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.delivery.dto.AgentRequest;
import com.quickbite.delivery.dto.AgentResponse;
import com.quickbite.delivery.dto.AssignRequest;
import com.quickbite.delivery.dto.AssignmentResponse;
import com.quickbite.delivery.dto.EarningsSummary;
import com.quickbite.delivery.dto.LocationUpdateRequest;
import com.quickbite.delivery.entity.DeliveryAgent.AgentStatus;
import com.quickbite.delivery.service.DeliveryService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class DeliveryControllerTest {

    @Mock
    private DeliveryService deliveryService;

    @InjectMocks
    private DeliveryController controller;

    @Test
    void registerAgentUsesHeaderUserIdAndReturnsCreated() {
        AgentRequest request = new AgentRequest();
        AgentResponse response = AgentResponse.builder().agentId(7).userId(99).build();
        when(deliveryService.registerAgent(request)).thenReturn(response);

        ResponseEntity<AgentResponse> entity = controller.registerAgent(request, 99);

        assertEquals(HttpStatus.CREATED, entity.getStatusCode());
        assertEquals(99, request.getUserId());
        assertEquals(7, entity.getBody().getAgentId());
    }

    @Test
    void getAvailableAgentsForbidsNonAdminAndNonOwner() {
        ResponseEntity<List<AgentResponse>> entity = controller.getAvailableAgents("CUSTOMER");

        assertEquals(HttpStatus.FORBIDDEN, entity.getStatusCode());
    }

    @Test
    void updateStatusResolvesAgentIdFromCurrentUser() {
        AgentResponse me = AgentResponse.builder().agentId(12).userId(50).build();
        AgentResponse updated = AgentResponse.builder().agentId(12).status(AgentStatus.ONLINE).build();
        when(deliveryService.getAgentByUserId(50)).thenReturn(me);
        when(deliveryService.updateAgentStatus(12, AgentStatus.ONLINE)).thenReturn(updated);

        ResponseEntity<AgentResponse> entity = controller.updateStatus(AgentStatus.ONLINE, 50);

        assertEquals(HttpStatus.OK, entity.getStatusCode());
        assertEquals(AgentStatus.ONLINE, entity.getBody().getStatus());
        verify(deliveryService).updateAgentStatus(12, AgentStatus.ONLINE);
    }

    @Test
    void claimOrderForbidsNonAgentRole() {
        ResponseEntity<AssignmentResponse> entity = controller.claimOrder(55, 50, "CUSTOMER");

        assertEquals(HttpStatus.FORBIDDEN, entity.getStatusCode());
    }

    @Test
    void assignAgentAllowsOwnerAndReturnsCreated() {
        AssignRequest request = new AssignRequest();
        request.setOrderId(88);
        AssignmentResponse response = AssignmentResponse.builder().assignmentId(5).orderId(88).build();
        when(deliveryService.assignAgent(12, request)).thenReturn(response);

        ResponseEntity<AssignmentResponse> entity = controller.assignAgent(12, request, "OWNER");

        assertEquals(HttpStatus.CREATED, entity.getStatusCode());
        assertEquals(5, entity.getBody().getAssignmentId());
    }

    @Test
    void updateLocationUsesCurrentAgentProfile() {
        AgentResponse me = AgentResponse.builder().agentId(12).userId(50).build();
        AgentResponse updated = AgentResponse.builder().agentId(12).currentLatitude(23.2).currentLongitude(77.4).build();
        LocationUpdateRequest request = new LocationUpdateRequest();
        request.setLatitude(23.2);
        request.setLongitude(77.4);

        when(deliveryService.getAgentByUserId(50)).thenReturn(me);
        when(deliveryService.updateLocation(12, request)).thenReturn(updated);

        ResponseEntity<AgentResponse> entity = controller.updateLocation(request, 50);

        assertEquals(23.2, entity.getBody().getCurrentLatitude());
        verify(deliveryService).updateLocation(12, request);
    }

    @Test
    void getMyEarningsUsesResolvedAgentId() {
        AgentResponse me = AgentResponse.builder().agentId(12).userId(50).build();
        EarningsSummary summary = EarningsSummary.builder().agentId(12).estimatedEarnings(100.0).build();
        when(deliveryService.getAgentByUserId(50)).thenReturn(me);
        when(deliveryService.getEarningsSummary(12)).thenReturn(summary);

        ResponseEntity<EarningsSummary> entity = controller.getMyEarnings(50);

        assertEquals(100.0, entity.getBody().getEstimatedEarnings());
    }

    @Test
    void remainingAgentEndpointsDelegateAndAuthorize() {
        AgentResponse agent = AgentResponse.builder().agentId(12).userId(50).build();
        List<AgentResponse> agents = List.of(agent);

        when(deliveryService.getAgentByUserId(50)).thenReturn(agent);
        when(deliveryService.getAgentById(12)).thenReturn(agent);
        when(deliveryService.getAvailableAgents()).thenReturn(agents);
        when(deliveryService.getAllAgents()).thenReturn(agents);
        when(deliveryService.verifyAgent(12)).thenReturn(agent);
        when(deliveryService.rejectAgent(12)).thenReturn(agent);
        when(deliveryService.updateAgentRating(12, 4.5)).thenReturn(agent);

        assertEquals(agent, controller.getMyProfile(50).getBody());
        assertEquals(agent, controller.getAgentById(12).getBody());
        assertEquals(agents, controller.getAvailableAgents("ADMIN").getBody());
        assertEquals(agents, controller.getAllAgents("ADMIN").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.getAllAgents("OWNER").getStatusCode());
        assertEquals(agent, controller.verifyAgent(12, "ADMIN").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.verifyAgent(12, "OWNER").getStatusCode());
        assertEquals(agent, controller.rejectAgent(12, "ADMIN").getBody());
        assertEquals(agent, controller.deactivateAgent(12, "ADMIN").getBody());
        assertEquals(agent, controller.deleteAgent(12, "ADMIN").getBody());
        assertEquals(agent, controller.updateAgentRating(12, 4.5).getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.rejectAgent(12, "OWNER").getStatusCode());
    }

    @Test
    void assignmentQueryAndClaimEndpointsDelegate() {
        AgentResponse agent = AgentResponse.builder().agentId(12).userId(50).build();
        AssignmentResponse assignment = AssignmentResponse.builder().assignmentId(5).orderId(88).agentId(12).build();
        List<Map<String, Object>> orders = List.of(Map.of("orderId", 88));
        List<AssignmentResponse> assignments = List.of(assignment);

        when(deliveryService.getAgentByUserId(50)).thenReturn(agent);
        when(deliveryService.getAvailableOrders(12)).thenReturn(orders);
        when(deliveryService.claimOrder(12, 88)).thenReturn(assignment);
        when(deliveryService.getAssignmentByOrder(88)).thenReturn(assignment);
        when(deliveryService.getMyAssignments(12)).thenReturn(assignments);
        when(deliveryService.getLiveTracking(88)).thenReturn(assignment);

        assertEquals(orders, controller.getAvailableOrders(50, "AGENT").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.getAvailableOrders(50, "CUSTOMER").getStatusCode());
        assertEquals(HttpStatus.CREATED, controller.claimOrder(88, 50, "AGENT").getStatusCode());
        assertEquals(assignment, controller.getByOrder(88).getBody());
        assertEquals(assignments, controller.getMyAssignments(50).getBody());
        assertEquals(assignment, controller.trackOrder(88).getBody());
    }

    @Test
    void statusTransitionEndpointsAuthorizeAndDelegate() {
        AssignmentResponse assignment = AssignmentResponse.builder().assignmentId(5).build();

        when(deliveryService.markPickedUp(5)).thenReturn(assignment);
        when(deliveryService.markDelivered(5)).thenReturn(assignment);
        when(deliveryService.markFailed(5)).thenReturn(assignment);

        assertEquals(assignment, controller.markPickedUp(5, "AGENT").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.markPickedUp(5, "CUSTOMER").getStatusCode());
        assertEquals(assignment, controller.markDelivered(5, "ADMIN").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.markDelivered(5, "OWNER").getStatusCode());
        assertEquals(assignment, controller.markFailed(5, "AGENT").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.markFailed(5, "CUSTOMER").getStatusCode());
    }
}
