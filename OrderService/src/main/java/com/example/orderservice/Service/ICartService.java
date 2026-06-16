package com.example.orderservice.Service;



import com.example.orderservice.DTO.cartItemRequestDTO;
import com.example.orderservice.Model.CartItem;

import java.util.List;

public interface ICartService {
    CartItem addToCart(Long userId, cartItemRequestDTO lineItemRequestDTO);
    boolean removeItemFromCart(Long userId,Long productId);
    List<CartItem> fetchCart(Long userId);

    boolean clearCart(Long userId);
}
