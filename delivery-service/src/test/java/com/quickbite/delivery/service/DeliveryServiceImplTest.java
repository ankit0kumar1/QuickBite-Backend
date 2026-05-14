package com.quickbite.delivery.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.delivery.client.NotificationServiceClient;
import com.quickbite.delivery.client.OrderServiceClient;
import com.quickbite.delivery.client.PaymentServiceClient;
import com.quickbite.delivery.client.RestaurantServiceClient;
import com.quickbite.delivery.dto.AgentRequest;
import com.quickbite.delivery.dto.AgentResponse;
import com.quickbite.delivery.dto.AssignmentResponse;
import com.quickbite.delivery.dto.EarningsSummary;
import com.quickbite.delivery.dto.LocationUpdateRequest;
import com.quickbite.delivery.dto.NotificationRequest;
import com.quickbite.delivery.dto.RestaurantResponse;
import com.quickbite.delivery.entity.DeliveryAgent;
import com.quickbite.delivery.entity.DeliveryAgent.AgentStatus;
import com.quickbite.delivery.entity.DeliveryAssignment;
import com.quickbite.delivery.entity.DeliveryAssignment.DeliveryStatus;
import com.quickbite.delivery.repository.DeliveryAgentRepository;
import com.quickbite.delivery.repository.DeliveryAssignmentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceImplTest {

    @Mock
    private DeliveryAgentRepository agentRepo;

    @Mock
    private DeliveryAssignmentRepository assignmentRepo;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private OrderServiceClient orderClient;

    @Mock
    private PaymentServiceClient paymentClient;

    @Mock
    private NotificationServiceClient notificationClient;

    @Mock
    private RestaurantServiceClient restaurantClient;

    @Mock
    private TrackingBroadcastService trackingBroadcastService;

    @InjectMocks
    private DeliveryServiceImpl deliveryService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(deliveryService, "exchange", "quickbite.exchange");
        ReflectionTestUtils.setField(deliveryService, "routingKey", "delivery.notification");
        ReflectionTestUtils.setField(deliveryService, "adminUserId", 15);
    }

    @Test
    void registerAgentCreatesProfileAndNotifiesAdmin() {
        AgentRequest request = new AgentRequest();
        request.setUserId(40);
        request.setFullName("Riya Agent");
        request.setPhone("9999999999");
        request.setVehicleType("BIKE");
        request.setVehicleNumber("MP04AB1234");
        request.setLicenseNumber("LIC123");

        when(agentRepo.existsByUserId(40)).thenReturn(false);
        when(agentRepo.existsByPhone("9999999999")).thenReturn(false);
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> {
            DeliveryAgent agent = invocation.getArgument(0);
            agent.setAgentId(8);
            return agent;
        });

        AgentResponse response = deliveryService.registerAgent(request);

        assertEquals(8, response.getAgentId());
        assertEquals("Riya Agent", response.getFullName());
        assertEquals(AgentStatus.OFFLINE, response.getStatus());

        ArgumentCaptor<NotificationRequest> requestCaptor =
            ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient).send(requestCaptor.capture(), eq("ADMIN"));
        assertThat(requestCaptor.getValue().getMessage()).contains("Riya Agent");
    }

    @Test
    void agentQueryAndStatusMethodsMapRepositoryResults() {
        DeliveryAgent agent = agent(4, 101, AgentStatus.OFFLINE, true, true);
        DeliveryAgent online = agent(5, 102, AgentStatus.ONLINE, true, true);

        when(agentRepo.findById(4)).thenReturn(Optional.of(agent));
        when(agentRepo.findByUserId(101)).thenReturn(Optional.of(agent));
        when(agentRepo.findByStatus(AgentStatus.ONLINE)).thenReturn(List.of(online));
        when(agentRepo.findAll()).thenReturn(List.of(agent, online));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(4, deliveryService.getAgentById(4).getAgentId());
        assertEquals(101, deliveryService.getAgentByUserId(101).getUserId());
        assertEquals(1, deliveryService.getAvailableAgents().size());
        assertEquals(2, deliveryService.getAllAgents().size());
        assertEquals(AgentStatus.ONLINE, deliveryService.updateAgentStatus(4, AgentStatus.ONLINE).getStatus());
    }

    @Test
    void registerAgentRejectsDuplicateUserOrPhone() {
        AgentRequest request = new AgentRequest();
        request.setUserId(40);
        request.setPhone("9999999999");

        when(agentRepo.existsByUserId(40)).thenReturn(true);
        assertThrows(RuntimeException.class, () -> deliveryService.registerAgent(request));

        when(agentRepo.existsByUserId(40)).thenReturn(false);
        when(agentRepo.existsByPhone("9999999999")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> deliveryService.registerAgent(request));
    }

    @Test
    void getAvailableOrdersReturnsOnlyPreparedUnassignedOrdersForVerifiedOnlineAgent() {
        DeliveryAgent agent = agent(4, 101, AgentStatus.ONLINE, true, true);

        when(agentRepo.findById(4)).thenReturn(Optional.of(agent));
        when(orderClient.getAvailableForDelivery()).thenReturn(List.of(
            Map.of("orderId", 21, "deliveryAddress", "A"),
            Map.of("orderId", 22, "deliveryAddress", "B")
        ));
        when(assignmentRepo.existsByOrderId(21)).thenReturn(false);
        when(assignmentRepo.existsByOrderId(22)).thenReturn(true);

        List<Map<String, Object>> result = deliveryService.getAvailableOrders(4);

        assertEquals(1, result.size());
        assertEquals(21, result.get(0).get("orderId"));
    }

    @Test
    void claimOrderRejectsOrdersThatAreNotPreparing() {
        DeliveryAgent agent = agent(4, 101, AgentStatus.ONLINE, true, true);

        when(agentRepo.findById(4)).thenReturn(Optional.of(agent));
        when(assignmentRepo.existsByOrderId(33)).thenReturn(false);
        when(orderClient.getById(33)).thenReturn(Map.of(
            "orderId", 33,
            "orderStatus", "CONFIRMED",
            "customerId", 7,
            "restaurantId", 11,
            "deliveryAddress", "Bhopal"
        ));

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> deliveryService.claimOrder(4, 33));

        assertThat(error.getMessage()).contains("not ready for pickup");
    }

    @Test
    void getAvailableOrdersHandlesBusyInactiveUnverifiedAndOfflineAgents() {
        when(agentRepo.findById(1)).thenReturn(Optional.of(agent(1, 101, AgentStatus.BUSY, true, true)));
        assertEquals(0, deliveryService.getAvailableOrders(1).size());

        when(agentRepo.findById(2)).thenReturn(Optional.of(agent(2, 102, AgentStatus.ONLINE, false, true)));
        assertThrows(RuntimeException.class, () -> deliveryService.getAvailableOrders(2));

        when(agentRepo.findById(3)).thenReturn(Optional.of(agent(3, 103, AgentStatus.ONLINE, true, false)));
        assertThrows(RuntimeException.class, () -> deliveryService.getAvailableOrders(3));

        when(agentRepo.findById(4)).thenReturn(Optional.of(agent(4, 104, AgentStatus.OFFLINE, true, true)));
        assertThrows(RuntimeException.class, () -> deliveryService.getAvailableOrders(4));
    }

    @Test
    void claimOrderAssignsPreparingOrder() {
        DeliveryAgent agent = agent(4, 101, AgentStatus.ONLINE, true, true);
        when(agentRepo.findById(4)).thenReturn(Optional.of(agent));
        when(assignmentRepo.existsByOrderId(33)).thenReturn(false);
        when(orderClient.getById(33)).thenReturn(orderMap(33, "PREPARING"));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(invocation -> {
            DeliveryAssignment assignment = invocation.getArgument(0);
            assignment.setAssignmentId(99);
            return assignment;
        });
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());

        AssignmentResponse response = deliveryService.claimOrder(4, 33);

        assertEquals(99, response.getAssignmentId());
        assertEquals(AgentStatus.BUSY, agent.getStatus());
        verify(orderClient).assignDeliveryAgent(33, 4);
    }

    @Test
    void assignAgentRejectsDuplicateOrderAndUnavailableAgent() {
        com.quickbite.delivery.dto.AssignRequest request = new com.quickbite.delivery.dto.AssignRequest();
        request.setOrderId(33);
        request.setCustomerId(14);
        request.setRestaurantId(41);
        request.setDeliveryAddress("Bhopal");

        when(assignmentRepo.existsByOrderId(33)).thenReturn(true);
        assertThrows(RuntimeException.class, () -> deliveryService.assignAgent(4, request));

        when(assignmentRepo.existsByOrderId(33)).thenReturn(false);
        when(agentRepo.findById(4)).thenReturn(Optional.of(agent(4, 101, AgentStatus.OFFLINE, true, true)));
        assertThrows(RuntimeException.class, () -> deliveryService.assignAgent(4, request));
    }

    @Test
    void updateLocationBroadcastsTrackingForActiveAssignments() {
        DeliveryAgent agent = agent(5, 105, AgentStatus.BUSY, true, true);
        DeliveryAssignment activeAssignment = assignment(88, 501, 5, DeliveryStatus.ASSIGNED);
        DeliveryAssignment closedAssignment = assignment(89, 502, 5, DeliveryStatus.DELIVERED);

        when(agentRepo.findById(5)).thenReturn(Optional.of(agent));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(assignmentRepo.findByAgentId(5)).thenReturn(List.of(activeAssignment, closedAssignment));
        when(orderClient.getById(501)).thenReturn(orderMap(501, "PICKED_UP"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());

        LocationUpdateRequest request = new LocationUpdateRequest();
        request.setLatitude(23.2599);
        request.setLongitude(77.4126);

        AgentResponse response = deliveryService.updateLocation(5, request);

        assertEquals(23.2599, response.getCurrentLatitude());
        assertEquals(77.4126, response.getCurrentLongitude());

        ArgumentCaptor<AssignmentResponse> captor =
            ArgumentCaptor.forClass(AssignmentResponse.class);
        verify(trackingBroadcastService).publishOrderTracking(captor.capture());
        assertEquals(501, captor.getValue().getOrderId());
        assertEquals(23.2599, captor.getValue().getAgentLatitude());
    }

    @Test
    void markPickedUpUpdatesStatusAndBroadcastsTracking() {
        DeliveryAgent agent = agent(5, 105, AgentStatus.BUSY, true, true);
        DeliveryAssignment assignment = assignment(90, 601, 5, DeliveryStatus.ASSIGNED);

        when(assignmentRepo.findById(90)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(5)).thenReturn(Optional.of(agent));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderClient.updateStatus(601, "PICKED_UP")).thenReturn(Map.of("ok", true));
        when(orderClient.getById(601)).thenReturn(orderMap(601, "PICKED_UP"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());

        AssignmentResponse response = deliveryService.markPickedUp(90);

        assertEquals(DeliveryStatus.PICKED_UP, response.getStatus());
        assertNotNull(response.getPickedUpAt());
        verify(trackingBroadcastService).publishOrderTracking(any(AssignmentResponse.class));
        verify(rabbitTemplate).convertAndSend(eq("quickbite.exchange"), eq("delivery.notification"), org.mockito.ArgumentMatchers.<Object>any());
    }

    @Test
    void assignmentQueriesAndMarkFailedReturnTrackingResponses() {
        DeliveryAgent agent = agent(5, 105, AgentStatus.BUSY, true, true);
        DeliveryAssignment assignment = assignment(90, 601, 5, DeliveryStatus.ASSIGNED);

        when(assignmentRepo.findByOrderId(601)).thenReturn(Optional.of(assignment));
        when(assignmentRepo.findByAgentId(5)).thenReturn(List.of(assignment));
        when(assignmentRepo.findById(90)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(5)).thenReturn(Optional.of(agent));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderClient.getById(601)).thenReturn(orderMap(601, "ASSIGNED"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());

        assertEquals(601, deliveryService.getAssignmentByOrder(601).getOrderId());
        assertEquals(1, deliveryService.getMyAssignments(5).size());
        assertEquals(DeliveryStatus.FAILED, deliveryService.markFailed(90).getStatus());
        assertEquals(AgentStatus.ONLINE, agent.getStatus());
    }

    @Test
    void markPickedUpRejectsInvalidStatus() {
        DeliveryAssignment assignment = assignment(90, 601, 5, DeliveryStatus.PICKED_UP);
        when(assignmentRepo.findById(90)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(5)).thenReturn(Optional.of(agent(5, 105, AgentStatus.BUSY, true, true)));

        assertThrows(RuntimeException.class, () -> deliveryService.markPickedUp(90));
    }

    @Test
    void markDeliveredCompletesDeliveryConfirmsCodAndFreesAgent() {
        DeliveryAgent agent = agent(7, 107, AgentStatus.BUSY, true, true);
        agent.setTotalDeliveries(3);
        DeliveryAssignment assignment = assignment(91, 701, 7, DeliveryStatus.PICKED_UP);

        when(assignmentRepo.findById(91)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(7)).thenReturn(Optional.of(agent));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderClient.updateStatus(701, "DELIVERED")).thenReturn(Map.of("ok", true));
        when(orderClient.getById(701)).thenReturn(orderMap(701, "DELIVERED"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());
        when(paymentClient.getByOrder(701)).thenReturn(Map.of(
            "data", Map.of("mode", "COD", "paymentId", 55)
        ));
        when(paymentClient.confirmCod(55)).thenReturn(Map.of("ok", true));

        AssignmentResponse response = deliveryService.markDelivered(91);

        assertEquals(DeliveryStatus.DELIVERED, response.getStatus());
        assertEquals(AgentStatus.ONLINE, agent.getStatus());
        assertEquals(4, agent.getTotalDeliveries());
        verify(paymentClient).confirmCod(55);
        verify(trackingBroadcastService).publishOrderTracking(any(AssignmentResponse.class));
    }

    @Test
    void getLiveTrackingEnrichesAssignmentWithRouteCoordinates() {
        DeliveryAgent agent = agent(9, 109, AgentStatus.BUSY, true, true);
        DeliveryAssignment assignment = assignment(92, 801, 9, DeliveryStatus.PICKED_UP);

        when(assignmentRepo.findByOrderId(801)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(9)).thenReturn(Optional.of(agent));
        when(orderClient.getById(801)).thenReturn(orderMap(801, "PICKED_UP"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());

        AssignmentResponse response = deliveryService.getLiveTracking(801);

        assertEquals(23.2312, response.getDeliveryLatitude());
        assertEquals(77.4321, response.getDeliveryLongitude());
        assertEquals("Spice Hub", response.getRestaurantName());
        assertEquals(23.2455, response.getRestaurantLatitude());
    }

    @Test
    void verifyAgentMarksAgentVerified() {
        DeliveryAgent agent = agent(12, 112, AgentStatus.OFFLINE, true, false);

        when(agentRepo.findById(12)).thenReturn(Optional.of(agent));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AgentResponse response = deliveryService.verifyAgent(12);

        assertEquals(Boolean.TRUE, response.getIsVerified());
    }

    @Test
    void updateAgentRatingRoundsAndClampsRating() {
        DeliveryAgent agent = agent(12, 112, AgentStatus.ONLINE, true, true);

        when(agentRepo.findById(12)).thenReturn(Optional.of(agent));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AgentResponse response = deliveryService.updateAgentRating(12, 4.76);

        assertEquals(4.8, response.getAvgRating());
    }

    @Test
    void markDeliveredSkipsCodConfirmationForNonCodPayments() {
        DeliveryAgent agent = agent(7, 107, AgentStatus.BUSY, true, true);
        DeliveryAssignment assignment = assignment(99, 901, 7, DeliveryStatus.PICKED_UP);

        when(assignmentRepo.findById(99)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(7)).thenReturn(Optional.of(agent));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(agentRepo.save(any(DeliveryAgent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderClient.updateStatus(901, "DELIVERED")).thenReturn(Map.of("ok", true));
        when(orderClient.getById(901)).thenReturn(orderMap(901, "DELIVERED"));
        when(restaurantClient.getById(41)).thenReturn(restaurantResponse());
        when(paymentClient.getByOrder(901)).thenReturn(Map.of(
            "data", Map.of("mode", "UPI", "paymentId", 66)
        ));

        assertDoesNotThrow(() -> deliveryService.markDelivered(99));
        verify(paymentClient, never()).confirmCod(anyInt());
    }

    @Test
    void markDeliveredRejectsInvalidStatusAndEarningsSummaryUsesAgentStats() {
        DeliveryAgent agent = agent(7, 107, AgentStatus.ONLINE, true, true);
        agent.setTotalDeliveries(6);
        DeliveryAssignment assignment = assignment(99, 901, 7, DeliveryStatus.ASSIGNED);

        when(assignmentRepo.findById(99)).thenReturn(Optional.of(assignment));
        when(agentRepo.findById(7)).thenReturn(Optional.of(agent));
        assertThrows(RuntimeException.class, () -> deliveryService.markDelivered(99));

        EarningsSummary summary = deliveryService.getEarningsSummary(7);
        assertEquals(6, summary.getTotalDeliveries());
    assertEquals(120.0, summary.getEstimatedEarnings());
    }

    @Test
    void missingAgentAndAssignmentThrow() {
        when(agentRepo.findById(404)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> deliveryService.getAgentById(404));

        when(assignmentRepo.findById(404)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> deliveryService.markFailed(404));
    }

    private DeliveryAgent agent(Integer agentId, Integer userId, AgentStatus status,
            boolean active, boolean verified) {
        DeliveryAgent agent = DeliveryAgent.builder()
            .agentId(agentId)
            .userId(userId)
            .fullName("Agent " + agentId)
            .phone("99999999" + agentId)
            .status(status)
            .isActive(active)
            .isVerified(verified)
            .avgRating(4.6)
            .totalDeliveries(0)
            .currentLatitude(23.2500)
            .currentLongitude(77.4100)
            .locationUpdatedAt(LocalDateTime.now())
            .build();
        return agent;
    }

    private DeliveryAssignment assignment(Integer assignmentId, Integer orderId,
            Integer agentId, DeliveryStatus status) {
        return DeliveryAssignment.builder()
            .assignmentId(assignmentId)
            .orderId(orderId)
            .agentId(agentId)
            .customerId(14)
            .restaurantId(41)
            .deliveryAddress("Church Road, Bhopal")
            .status(status)
            .assignedAt(LocalDateTime.now().minusMinutes(10))
            .createdAt(LocalDateTime.now().minusMinutes(10))
            .build();
    }

    private Map<String, Object> orderMap(Integer orderId, String status) {
        return Map.of(
            "orderId", orderId,
            "orderStatus", status,
            "customerId", 14,
            "restaurantId", 41,
            "deliveryAddress", "Church Road, Bhopal",
            "deliveryLatitude", 23.2312,
            "deliveryLongitude", 77.4321
        );
    }

    private RestaurantResponse restaurantResponse() {
        RestaurantResponse response = new RestaurantResponse();
        response.setRestaurantId(41);
        response.setName("Spice Hub");
        response.setLatitude(23.2455);
        response.setLongitude(77.4011);
        return response;
    }
}
