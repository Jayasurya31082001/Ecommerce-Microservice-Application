package com.example.orderservice.Controller;

import com.example.orderservice.DTO.LineItemResponseDTO;
import com.example.orderservice.DTO.OrderResponseDTO;
import com.example.orderservice.Model.LineItem;
import com.example.orderservice.Model.Order;
import com.example.orderservice.Service.IOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/order")
@Tag(name = "Order Controller", description = "APIs for managing orders")

public class OrderController {

    private final IOrderService orderService;


    public OrderController(IOrderService orderService){
        this.orderService=orderService;
    }


    @PostMapping("/placeOrder")
    @Operation(description = "Place an order for the authenticated user. The user ID is expected to be provided in the X-User-ID header.")
    public ResponseEntity<OrderResponseDTO> placeOrder(@RequestHeader(name = "X-User-ID") Long userId){
        Order order= orderService.placeOrder(userId);
        OrderResponseDTO orderResponseDTO = toOrderResponseDTO(order);
        URI location = URI.create(String.format("/v1/order/placeOrder/%d", order.getId()));
        return ResponseEntity.created(location).body(orderResponseDTO);
    }

    @GetMapping("/user/")
    @Operation(description = "Get all order paced by the user.  The user ID is expected to be provided in the X-User-ID header.")
    public  ResponseEntity<List<OrderResponseDTO>> getOrderByUserId(@RequestHeader(name = "X-User-ID") Long userId){
        List<Order> orders = orderService.getOrderByUserId(userId);
        if(orders.isEmpty()) return ResponseEntity.notFound().build();
        List<OrderResponseDTO> orderResponseDTOS = orders.stream().map(this::toOrderResponseDTO).toList();
        return ResponseEntity.ok(orderResponseDTOS);
    }

    private OrderResponseDTO toOrderResponseDTO(Order order){
      return new OrderResponseDTO(
              order.getId(),
              order.getOrderNumber(),
              order.getOrderStatus(),
              order.getTotalAmount(),
                toLineItemResponseDTO(order.getLineItems()),
              order.getCreatedAt()
      );
    }

    private List<LineItemResponseDTO> toLineItemResponseDTO(List<LineItem> lineItems){
        return lineItems.stream().map(lineItem -> new LineItemResponseDTO(
                lineItem.getId(),
                lineItem.getProductId(),
                lineItem.getQuantity(),
                lineItem.getUnitPrice(),
                lineItem.getSubTotal()
        )).toList();
    }
}
