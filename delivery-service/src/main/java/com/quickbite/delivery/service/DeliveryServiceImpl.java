package com.quickbite.delivery.service;

import com.quickbite.delivery.client.NotificationServiceClient;
import com.quickbite.delivery.client.OrderServiceClient;
import com.quickbite.delivery.client.PaymentServiceClient;
import com.quickbite.delivery.client.RestaurantServiceClient;
import com.quickbite.delivery.dto.AgentRequest;
import com.quickbite.delivery.dto.AgentResponse;
import com.quickbite.delivery.dto.AssignRequest;
import com.quickbite.delivery.dto.AssignmentResponse;
import com.quickbite.delivery.dto.DeliveryEvent;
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
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class DeliveryServiceImpl implements DeliveryService {

    private static final double DELIVERY_PAYOUT = 20.0;

    private final DeliveryAgentRepository agentRepo;
    private final DeliveryAssignmentRepository assignmentRepo;
    private final RabbitTemplate rabbitTemplate;
    private final OrderServiceClient orderClient;
    private final PaymentServiceClient paymentClient;
    private final NotificationServiceClient notificationClient;
    private final RestaurantServiceClient restaurantClient;
    private final TrackingBroadcastService trackingBroadcastService;

    @Value("${rabbitmq.exchange}")
    private String exchange;

    @Value("${rabbitmq.routing-key}")
    private String routingKey;

    @Value("${quickbite.admin.user-id:15}")
    private Integer adminUserId;

    @Override
    public AgentResponse registerAgent(AgentRequest request) {
        if (agentRepo.existsByUserId(request.getUserId())) {
            throw new RuntimeException("Agent already registered for userId: " + request.getUserId());
        }
        if (agentRepo.existsByPhone(request.getPhone())) {
            throw new RuntimeException("Phone already registered: " + request.getPhone());
        }

        DeliveryAgent agent = DeliveryAgent.builder()
            .userId(request.getUserId())
            .fullName(request.getFullName())
            .phone(request.getPhone())
            .vehicleType(request.getVehicleType())
            .vehicleNumber(request.getVehicleNumber())
            .licenseNumber(request.getLicenseNumber())
            .status(AgentStatus.OFFLINE)
            .isActive(true)
            .isVerified(false)
            .avgRating(0.0)
            .totalDeliveries(0)
            .build();

        DeliveryAgent saved = agentRepo.save(agent);
        log.info("Agent registered: agentId={}, userId={}", saved.getAgentId(), saved.getUserId());
        notifyAdminAgentRegistered(saved);
        return toAgentResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AgentResponse getAgentById(Integer agentId) {
        return toAgentResponse(findAgentById(agentId));
    }

    @Override
    @Transactional(readOnly = true)
    public AgentResponse getAgentByUserId(Integer userId) {
        return toAgentResponse(agentRepo.findByUserId(userId)
            .orElseThrow(() -> new RuntimeException("Agent not found for userId: " + userId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentResponse> getAvailableAgents() {
        return agentRepo.findByStatus(AgentStatus.ONLINE).stream()
            .filter(agent -> Boolean.TRUE.equals(agent.getIsActive()))
            .filter(agent -> Boolean.TRUE.equals(agent.getIsVerified()))
            .map(this::toAgentResponse)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentResponse> getAllAgents() {
        return agentRepo.findAll().stream()
            .map(this::toAgentResponse)
            .collect(Collectors.toList());
    }

    @Override
    public AgentResponse updateAgentStatus(Integer agentId, AgentStatus status) {
        DeliveryAgent agent = findAgentById(agentId);
        agent.setStatus(status);
        log.info("Agent status updated: agentId={}, status={}", agentId, status);
        return toAgentResponse(agentRepo.save(agent));
    }

    @Override
    public AgentResponse updateLocation(Integer agentId, LocationUpdateRequest request) {
        DeliveryAgent agent = findAgentById(agentId);
        agent.setCurrentLatitude(request.getLatitude());
        agent.setCurrentLongitude(request.getLongitude());
        agent.setLocationUpdatedAt(LocalDateTime.now());

        DeliveryAgent saved = agentRepo.save(agent);
        log.info("Location updated: agentId={}, lat={}, lng={}",
            agentId, request.getLatitude(), request.getLongitude());

        publishTrackingForActiveAssignments(saved);
        return toAgentResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAvailableOrders(Integer agentId) {
        DeliveryAgent agent = findAgentById(agentId);
        if (!Boolean.TRUE.equals(agent.getIsActive())) {
            throw new RuntimeException("Agent account is inactive");
        }
        if (!Boolean.TRUE.equals(agent.getIsVerified())) {
            throw new RuntimeException("Agent must be verified before accepting orders");
        }
        if (agent.getStatus() == AgentStatus.BUSY) {
            return List.of();
        }
        if (agent.getStatus() != AgentStatus.ONLINE) {
            throw new RuntimeException("Go online before accepting orders");
        }

        return orderClient.getAvailableForDelivery().stream()
            .filter(order -> {
                Integer orderId = asInteger(order.get("orderId"));
                return orderId != null && !assignmentRepo.existsByOrderId(orderId);
            })
            .collect(Collectors.toList());
    }

    @Override
    public AssignmentResponse claimOrder(Integer agentId, Integer orderId) {
        DeliveryAgent agent = findAgentById(agentId);
        ensureCanClaimOrders(agent);

        if (assignmentRepo.existsByOrderId(orderId)) {
            throw new RuntimeException("Order #" + orderId + " is already assigned");
        }

        Map<String, Object> order = orderClient.getById(orderId);
        String orderStatus = String.valueOf(order.get("orderStatus"));
        if (!"PREPARING".equals(orderStatus)) {
            throw new RuntimeException("Order #" + orderId + " is not ready for pickup");
        }

        AssignRequest request = new AssignRequest();
        request.setOrderId(orderId);
        request.setCustomerId(asInteger(order.get("customerId")));
        request.setRestaurantId(asInteger(order.get("restaurantId")));
        request.setDeliveryAddress(String.valueOf(order.get("deliveryAddress")));

        orderClient.assignDeliveryAgent(orderId, agentId);
        return assignAgent(agentId, request);
    }

    @Override
    public AssignmentResponse assignAgent(Integer agentId, AssignRequest request) {
        if (assignmentRepo.existsByOrderId(request.getOrderId())) {
            throw new RuntimeException("Order #" + request.getOrderId() + " already has a delivery agent assigned");
        }

        DeliveryAgent agent = findAgentById(agentId);
        if (agent.getStatus() != AgentStatus.ONLINE) {
            throw new RuntimeException("Agent #" + agentId + " is not available (status=" + agent.getStatus() + ")");
        }

        DeliveryAssignment assignment = DeliveryAssignment.builder()
            .orderId(request.getOrderId())
            .agentId(agentId)
            .customerId(request.getCustomerId())
            .restaurantId(request.getRestaurantId())
            .deliveryAddress(request.getDeliveryAddress())
            .status(DeliveryStatus.ASSIGNED)
            .build();

        DeliveryAssignment saved = assignmentRepo.save(assignment);

        agent.setStatus(AgentStatus.BUSY);
        agentRepo.save(agent);

        publishDeliveryEvent(saved, agent, "ASSIGNED",
            "Your delivery agent " + agent.getFullName() + " has been assigned to your order!");
        publishTrackingUpdate(saved, agent);

        log.info("Agent assigned: agentId={}, orderId={}", agentId, request.getOrderId());
        return buildTrackingResponse(saved, agent);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentResponse getAssignmentByOrder(Integer orderId) {
        DeliveryAssignment assignment = findAssignmentByOrderId(orderId);
        DeliveryAgent agent = findAgentById(assignment.getAgentId());
        return buildTrackingResponse(assignment, agent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentResponse> getMyAssignments(Integer agentId) {
        DeliveryAgent agent = findAgentById(agentId);
        return assignmentRepo.findByAgentId(agentId).stream()
            .map(assignment -> buildTrackingResponse(assignment, agent))
            .collect(Collectors.toList());
    }

    @Override
    public AssignmentResponse markPickedUp(Integer assignmentId) {
        DeliveryAssignment assignment = findAssignmentById(assignmentId);
        DeliveryAgent agent = findAgentById(assignment.getAgentId());

        if (assignment.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new RuntimeException(
                "Assignment #" + assignmentId + " cannot be picked up from status: " + assignment.getStatus());
        }

        assignment.setStatus(DeliveryStatus.PICKED_UP);
        assignment.setPickedUpAt(LocalDateTime.now());
        DeliveryAssignment saved = assignmentRepo.save(assignment);

        try {
            orderClient.updateStatus(assignment.getOrderId(), "PICKED_UP");
            log.info("Order status updated to PICKED_UP: orderId={}", assignment.getOrderId());
        } catch (Exception e) {
            log.error("Failed to update order status: {}", e.getMessage());
        }

        publishDeliveryEvent(saved, agent, "PICKED_UP",
            "Your order is on the way! " + agent.getFullName() + " is heading to you.");
        publishTrackingUpdate(saved, agent);
        return buildTrackingResponse(saved, agent);
    }

    @Override
    public AssignmentResponse markDelivered(Integer assignmentId) {
        DeliveryAssignment assignment = findAssignmentById(assignmentId);
        DeliveryAgent agent = findAgentById(assignment.getAgentId());

        if (assignment.getStatus() != DeliveryStatus.PICKED_UP) {
            throw new RuntimeException(
                "Assignment #" + assignmentId + " cannot be delivered from status: " + assignment.getStatus());
        }

        assignment.setStatus(DeliveryStatus.DELIVERED);
        assignment.setDeliveredAt(LocalDateTime.now());
        DeliveryAssignment saved = assignmentRepo.save(assignment);

        agent.setStatus(AgentStatus.ONLINE);
        agent.setTotalDeliveries(agent.getTotalDeliveries() + 1);
        agentRepo.save(agent);

        try {
            orderClient.updateStatus(assignment.getOrderId(), "DELIVERED");
        } catch (Exception e) {
            log.error("Failed to update order status: {}", e.getMessage());
        }

        try {
            Map<String, Object> paymentData = paymentClient.getByOrder(assignment.getOrderId());
            if (paymentData != null && paymentData.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> payment = (Map<String, Object>) paymentData.get("data");
                String mode = (String) payment.get("mode");
                Integer paymentId = asInteger(payment.get("paymentId"));

                if ("COD".equals(mode) && paymentId != null) {
                    paymentClient.confirmCod(paymentId);
                    log.info("COD confirmed: paymentId={}", paymentId);
                }
            }
        } catch (Exception e) {
            log.error("Failed to confirm COD payment: {}", e.getMessage());
        }

        publishDeliveryEvent(saved, agent, "DELIVERED", "Your order has been delivered! Enjoy!");
        publishTrackingUpdate(saved, agent);

        log.info("Order delivered: assignmentId={}, orderId={}", assignmentId, assignment.getOrderId());
        return buildTrackingResponse(saved, agent);
    }

    @Override
    public AssignmentResponse markFailed(Integer assignmentId) {
        DeliveryAssignment assignment = findAssignmentById(assignmentId);
        DeliveryAgent agent = findAgentById(assignment.getAgentId());

        assignment.setStatus(DeliveryStatus.FAILED);
        DeliveryAssignment saved = assignmentRepo.save(assignment);

        agent.setStatus(AgentStatus.ONLINE);
        agentRepo.save(agent);

        publishDeliveryEvent(saved, agent, "FAILED",
            "Delivery failed for order #" + assignment.getOrderId());
        publishTrackingUpdate(saved, agent);
        return buildTrackingResponse(saved, agent);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentResponse getLiveTracking(Integer orderId) {
        DeliveryAssignment assignment = findAssignmentByOrderId(orderId);
        DeliveryAgent agent = findAgentById(assignment.getAgentId());
        return buildTrackingResponse(assignment, agent);
    }

    @Override
    public AgentResponse verifyAgent(Integer agentId) {
        DeliveryAgent agent = findAgentById(agentId);
        agent.setIsVerified(true);
        agent.setIsActive(true);
        log.info("Agent verified by admin: agentId={}", agentId);
        return toAgentResponse(agentRepo.save(agent));
    }

    @Override
    public AgentResponse rejectAgent(Integer agentId) {
        DeliveryAgent agent = findAgentById(agentId);
        agent.setIsVerified(false);
        agent.setIsActive(false);
        agent.setStatus(AgentStatus.OFFLINE);
        log.info("Agent rejected by admin: agentId={}", agentId);
        return toAgentResponse(agentRepo.save(agent));
    }

    @Override
    public AgentResponse updateAgentRating(Integer agentId, Double rating) {
        DeliveryAgent agent = findAgentById(agentId);
        double normalizedRating = rating != null
            ? Math.max(0.0, Math.min(5.0, Math.round(rating * 10.0) / 10.0))
            : 0.0;
        agent.setAvgRating(normalizedRating);
        log.info("Agent rating updated: agentId={}, avgRating={}", agentId, normalizedRating);
        return toAgentResponse(agentRepo.save(agent));
    }

    @Override
    @Transactional(readOnly = true)
    public EarningsSummary getEarningsSummary(Integer agentId) {
        DeliveryAgent agent = findAgentById(agentId);
        double estimatedEarnings = agent.getTotalDeliveries() * DELIVERY_PAYOUT;
        return EarningsSummary.builder()
            .agentId(agent.getAgentId())
            .fullName(agent.getFullName())
            .totalDeliveries(agent.getTotalDeliveries())
            .avgRating(agent.getAvgRating())
            .estimatedEarnings(estimatedEarnings)
            .currentStatus(agent.getStatus().name())
            .isVerified(agent.getIsVerified())
            .build();
    }

    private DeliveryAgent findAgentById(Integer agentId) {
        return agentRepo.findById(agentId)
            .orElseThrow(() -> new RuntimeException("Agent not found: " + agentId));
    }

    private DeliveryAssignment findAssignmentById(Integer assignmentId) {
        return assignmentRepo.findById(assignmentId)
            .orElseThrow(() -> new RuntimeException("Assignment not found: " + assignmentId));
    }

    private DeliveryAssignment findAssignmentByOrderId(Integer orderId) {
        return assignmentRepo.findByOrderId(orderId)
            .orElseThrow(() -> new RuntimeException("No delivery assignment found for order: " + orderId));
    }

    private void ensureCanClaimOrders(DeliveryAgent agent) {
        if (!Boolean.TRUE.equals(agent.getIsActive())) {
            throw new RuntimeException("Agent account is inactive");
        }
        if (!Boolean.TRUE.equals(agent.getIsVerified())) {
            throw new RuntimeException("Agent must be verified before accepting orders");
        }
        if (agent.getStatus() != AgentStatus.ONLINE) {
            throw new RuntimeException("Go online before accepting orders");
        }
    }

    private Integer asInteger(Object value) {
        if (value instanceof Integer integer) {
            return integer;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Integer.valueOf(text);
        }
        return null;
    }

    private Double asDouble(Object value) {
        if (value instanceof Double decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Double.valueOf(text);
        }
        return null;
    }

    private void publishTrackingForActiveAssignments(DeliveryAgent agent) {
        assignmentRepo.findByAgentId(agent.getAgentId()).stream()
            .filter(assignment -> assignment.getStatus() == DeliveryStatus.ASSIGNED
                || assignment.getStatus() == DeliveryStatus.PICKED_UP)
            .forEach(assignment -> publishTrackingUpdate(assignment, agent));
    }

    private void publishTrackingUpdate(DeliveryAssignment assignment, DeliveryAgent agent) {
        trackingBroadcastService.publishOrderTracking(buildTrackingResponse(assignment, agent));
    }

    private AssignmentResponse buildTrackingResponse(DeliveryAssignment assignment, DeliveryAgent agent) {
        AssignmentResponse response = toAssignmentResponse(assignment, agent);
        Map<String, Object> order = safeGetOrder(assignment.getOrderId());
        RestaurantResponse restaurant = safeGetRestaurant(assignment.getRestaurantId());

        response.setDeliveryLatitude(asDouble(order.get("deliveryLatitude")));
        response.setDeliveryLongitude(asDouble(order.get("deliveryLongitude")));

        if (restaurant != null) {
            response.setRestaurantName(restaurant.getName());
            response.setRestaurantLatitude(restaurant.getLatitude());
            response.setRestaurantLongitude(restaurant.getLongitude());
        }

        return response;
    }

    private Map<String, Object> safeGetOrder(Integer orderId) {
        try {
            return orderClient.getById(orderId);
        } catch (Exception e) {
            log.warn("Could not resolve order details for tracking orderId={}: {}", orderId, e.getMessage());
            return Map.of();
        }
    }

    private RestaurantResponse safeGetRestaurant(Integer restaurantId) {
        try {
            return restaurantClient.getById(restaurantId);
        } catch (Exception e) {
            log.warn("Could not resolve restaurant details for tracking restaurantId={}: {}",
                restaurantId, e.getMessage());
            return null;
        }
    }

    private void publishDeliveryEvent(DeliveryAssignment assignment, DeliveryAgent agent, String status,
            String message) {
        try {
            DeliveryEvent event = DeliveryEvent.builder()
                .orderId(assignment.getOrderId())
                .customerId(assignment.getCustomerId())
                .agentId(agent.getAgentId())
                .agentName(agent.getFullName())
                .agentPhone(agent.getPhone())
                .deliveryStatus(status)
                .message(message)
                .build();

            rabbitTemplate.convertAndSend(exchange, routingKey, event);
            log.info("DeliveryEvent published -> orderId={} | status={}", assignment.getOrderId(), status);
        } catch (Exception e) {
            log.error("Failed to publish DeliveryEvent: {}", e.getMessage());
        }
    }

    private void notifyAdminAgentRegistered(DeliveryAgent agent) {
        try {
            NotificationRequest request = NotificationRequest.builder()
                .recipientId(adminUserId)
                .type("DELIVERY")
                .title("New Delivery Agent Registration")
                .message("Delivery agent \"" + agent.getFullName() + "\" is waiting for verification.")
                .channel("APP")
                .relatedId(agent.getAgentId())
                .relatedType("DELIVERY_AGENT")
                .build();

            notificationClient.send(request, "ADMIN");
        } catch (Exception e) {
            log.error("Failed to notify admin about agentId={}: {}", agent.getAgentId(), e.getMessage());
        }
    }

    private AgentResponse toAgentResponse(DeliveryAgent agent) {
        return AgentResponse.builder()
            .agentId(agent.getAgentId())
            .userId(agent.getUserId())
            .fullName(agent.getFullName())
            .phone(agent.getPhone())
            .vehicleType(agent.getVehicleType())
            .vehicleNumber(agent.getVehicleNumber())
            .licenseNumber(agent.getLicenseNumber())
            .status(agent.getStatus())
            .currentLatitude(agent.getCurrentLatitude())
            .currentLongitude(agent.getCurrentLongitude())
            .locationUpdatedAt(agent.getLocationUpdatedAt())
            .isActive(agent.getIsActive())
            .isVerified(agent.getIsVerified())
            .avgRating(agent.getAvgRating())
            .totalDeliveries(agent.getTotalDeliveries())
            .createdAt(agent.getCreatedAt())
            .build();
    }

    private AssignmentResponse toAssignmentResponse(DeliveryAssignment assignment, DeliveryAgent agent) {
        return AssignmentResponse.builder()
            .assignmentId(assignment.getAssignmentId())
            .orderId(assignment.getOrderId())
            .agentId(assignment.getAgentId())
            .customerId(assignment.getCustomerId())
            .restaurantId(assignment.getRestaurantId())
            .status(assignment.getStatus())
            .deliveryAddress(assignment.getDeliveryAddress())
            .assignedAt(assignment.getAssignedAt())
            .pickedUpAt(assignment.getPickedUpAt())
            .deliveredAt(assignment.getDeliveredAt())
            .createdAt(assignment.getCreatedAt())
            .agentLatitude(agent.getCurrentLatitude())
            .agentLongitude(agent.getCurrentLongitude())
            .agentName(agent.getFullName())
            .agentPhone(agent.getPhone())
            .locationUpdatedAt(agent.getLocationUpdatedAt())
            .build();
    }
}
