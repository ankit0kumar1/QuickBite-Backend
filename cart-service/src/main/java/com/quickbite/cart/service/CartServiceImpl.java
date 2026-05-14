// service/CartServiceImpl.java
package com.quickbite.cart.service;

import com.quickbite.cart.dto.*;
import com.quickbite.cart.entity.Cart;
import com.quickbite.cart.entity.CartItem;
import com.quickbite.cart.repository.CartItemRepository;
import com.quickbite.cart.repository.CartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CartServiceImpl implements CartService {

	private final CartRepository cartRepository;
	private final CartItemRepository cartItemRepository;

	@Override
	public CartResponse getCart(Integer customerId) {
		Cart cart = getOrCreateCart(customerId);
		return toResponse(cart);
	}

	@Override
	public CartResponse addItem(Integer customerId, AddItemRequest request) {

		Cart cart = getOrCreateCart(customerId);

		// Check if cart has items from different restaurant
		if (cart.getRestaurantId() != null && !cart.getRestaurantId().equals(request.getRestaurantId())
				&& !cart.getItems().isEmpty()) {
			throw new RuntimeException(
					"DIFFERENT_RESTAURANT: Your cart has items " + "from another restaurant. Clear cart first.");
		}

		// Set restaurant
		cart.setRestaurantId(request.getRestaurantId());

		// Check if item already exists in cart
		Optional<CartItem> existingItem = cart.getItems().stream()
				.filter(i -> i.getMenuItemId().equals(request.getMenuItemId())).findFirst();

		if (existingItem.isPresent()) {
			// Update quantity
			CartItem item = existingItem.get();
			item.setQuantity(item.getQuantity() + request.getQuantity());
		} else {
			// Add new item
			CartItem newItem = CartItem.builder().cart(cart).menuItemId(request.getMenuItemId()).name(request.getName())
					.price(request.getPrice()).quantity(request.getQuantity()).customization(request.getCustomization())
					.build();
			cart.getItems().add(newItem);
		}

		recalculateTotal(cart);
		return toResponse(cartRepository.save(cart));
	}

	@Override
	public CartResponse updateQuantity(Integer customerId, UpdateQuantityRequest request) {

		Cart cart = findCartByCustomer(customerId);

		if (request.getQuantity() == 0) {
			// Remove item
			cart.getItems().removeIf(i -> i.getMenuItemId().equals(request.getMenuItemId()));
		} else {
			// Update quantity
			cart.getItems().stream().filter(i -> i.getMenuItemId().equals(request.getMenuItemId())).findFirst()
					.ifPresent(i -> i.setQuantity(request.getQuantity()));
		}

		// If cart is empty, reset restaurant
		if (cart.getItems().isEmpty()) {
			cart.setRestaurantId(null);
			cart.setPromoCode(null);
			cart.setDiscountAmount(0.0);
		}

		recalculateTotal(cart);
		return toResponse(cartRepository.save(cart));
	}

	@Override
	public CartResponse removeItem(Integer customerId, Integer menuItemId) {

		Cart cart = findCartByCustomer(customerId);
		cart.getItems().removeIf(i -> i.getMenuItemId().equals(menuItemId));

		if (cart.getItems().isEmpty()) {
			cart.setRestaurantId(null);
			cart.setPromoCode(null);
			cart.setDiscountAmount(0.0);
		}

		recalculateTotal(cart);
		return toResponse(cartRepository.save(cart));
	}

	@Override
	public CartResponse applyPromoCode(Integer customerId, String promoCode) {

		Cart cart = findCartByCustomer(customerId);

		// Basic promo code logic
		// Expand this with a promo table later
		double discount = switch (promoCode.toUpperCase()) {
		case "WELCOME10" -> cart.getTotalPrice() * 0.10;
		case "FLAT50" -> 50.0;
		case "SAVE20" -> cart.getTotalPrice() * 0.20;
		default -> throw new RuntimeException("Invalid promo code: " + promoCode);
		};

		cart.setPromoCode(promoCode.toUpperCase());
		cart.setDiscountAmount(Math.min(discount, cart.getTotalPrice()));
		cart.setFinalPrice(cart.getTotalPrice() - cart.getDiscountAmount());

		return toResponse(cartRepository.save(cart));
	}

	@Override
	public CartResponse clearCart(Integer customerId) {
		Cart cart = getOrCreateCart(customerId);
		cart.getItems().clear();
		cart.setRestaurantId(null);
		cart.setTotalPrice(0.0);
		cart.setPromoCode(null);
		cart.setDiscountAmount(0.0);
		cart.setFinalPrice(0.0);
		return toResponse(cartRepository.save(cart));
	}

	@Override
	public CartResponse switchRestaurant(Integer customerId, AddItemRequest request) {
		clearCart(customerId);
		return addItem(customerId, request);
	}

	// ─── Helpers ─────────────────────────────────────

	private Cart getOrCreateCart(Integer customerId) {
		return cartRepository.findByCustomerId(customerId).orElseGet(() -> cartRepository.save(
				Cart.builder().customerId(customerId).totalPrice(0.0).discountAmount(0.0).finalPrice(0.0).build()));
	}

	private Cart findCartByCustomer(Integer customerId) {
		return cartRepository.findByCustomerId(customerId)
				.orElseThrow(() -> new RuntimeException("Cart not found for customer: " + customerId));
	}

	private void recalculateTotal(Cart cart) {
		double total = cart.getItems().stream().mapToDouble(i -> i.getPrice() * i.getQuantity()).sum();
		cart.setTotalPrice(total);

		// Recalculate discount if promo applied
		if (cart.getPromoCode() != null) {
			double discount = switch (cart.getPromoCode()) {
			case "WELCOME10" -> total * 0.10;
			case "FLAT50" -> 50.0;
			case "SAVE20" -> total * 0.20;
			default -> 0.0;
			};
			cart.setDiscountAmount(Math.min(discount, total));
		}
		cart.setFinalPrice(cart.getTotalPrice() - cart.getDiscountAmount());
	}

	private CartResponse toResponse(Cart cart) {
		List<CartItemResponse> itemResponses = cart.getItems().stream()
				.map(i -> CartItemResponse.builder().itemId(i.getItemId()).menuItemId(i.getMenuItemId())
						.name(i.getName()).price(i.getPrice()).quantity(i.getQuantity())
						.subtotal(i.getPrice() * i.getQuantity()).customization(i.getCustomization()).build())
				.collect(Collectors.toList());

		return CartResponse.builder().cartId(cart.getCartId()).customerId(cart.getCustomerId())
				.restaurantId(cart.getRestaurantId()).items(itemResponses).totalPrice(cart.getTotalPrice())
				.promoCode(cart.getPromoCode()).discountAmount(cart.getDiscountAmount())
				.finalPrice(cart.getFinalPrice())
				.totalItems(cart.getItems().stream().mapToInt(CartItem::getQuantity).sum()).build();
	}
}