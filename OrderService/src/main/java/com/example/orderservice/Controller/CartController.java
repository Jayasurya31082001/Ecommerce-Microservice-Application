package com.example.orderservice.Controller;


import com.example.orderservice.DTO.CartItemResponseDTO;
import com.example.orderservice.DTO.cartItemRequestDTO;
import com.example.orderservice.Model.CartItem;
import com.example.orderservice.Service.ICartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/cart")
@Tag(name = "Cart Management", description = "APIs for managing cart items - Create, Read, Update, Delete operations")

public class CartController {

    private final ICartService cartService;

    public CartController(ICartService cartService) {
        this.cartService = cartService;
    }
    @PostMapping
    @Operation(summary = "Create a new cart line item", description = "Creates a new line item to the cart.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "line item created successfully in cart",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = CartItemResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input or validation error")
    })
    public ResponseEntity<CartItemResponseDTO> addLineItem(@RequestHeader("X-User-ID") Long userid, @RequestBody cartItemRequestDTO requestDTO){
        CartItem cartItem = cartService.addToCart(userid, requestDTO);
        URI location = URI.create(String.format("/v1/LineItem/%d", cartItem.getUserId()));
        return ResponseEntity.created(location).body(toResponse(cartItem));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "Remove a line item from the cart", description = "Removes a line item from the cart based on the product ID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Line item removed successfully"),
            @ApiResponse(responseCode = "404", description = "Line item not found for the given product ID")
    })
    public ResponseEntity<Void> removeLineItem(@RequestHeader("X-User-ID") Long userid, @PathVariable Long productId){
       if (cartService.removeItemFromCart(userid, productId)) {
           return ResponseEntity.ok().build();
       } else {
           return ResponseEntity.notFound().build();
       }

    }

    @GetMapping()
    @Operation(summary = "Get cart items for a user", description = "Retrieves all line items in the cart for a specific user.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Line items retrieved successfully",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = CartItemResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "No line items found for the given user ID")
    })
    public ResponseEntity<List<CartItemResponseDTO>> getLineItemsByUser(@RequestHeader("X-User-iD") Long userId){
        List<CartItem> cartItems = cartService.fetchCart(userId);
        List<CartItemResponseDTO> responseDTOs = cartItems.stream().map(this::toResponse).toList();
        return ResponseEntity.ok(responseDTOs);
    }

    @DeleteMapping
    @Operation(summary = "Clear all line items from the cart", description = "Removes all line items from the cart for a specific user.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "All line items cleared successfully"),
            @ApiResponse(responseCode = "404", description = "No line items found for the given user ID")
    })
    public ResponseEntity<Void> clearCart(@RequestHeader("X-User-ID") Long userId){
        cartService.clearCart(userId);
        return ResponseEntity.ok().build();
    }
    public CartItemResponseDTO toResponse(CartItem cartItem){
        CartItemResponseDTO responseDTO = new CartItemResponseDTO();
        responseDTO.setLineItemId(cartItem.getId());
        responseDTO.setProductId(cartItem.getProductId());
        responseDTO.setQuantity(cartItem.getQuantity());
        responseDTO.setTotalPrice(cartItem.getTotalPrice());
        return responseDTO;
    }

}
