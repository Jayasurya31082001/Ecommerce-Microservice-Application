package com.example.orderservice.Service;


import com.example.orderservice.Model.Order;

import java.util.List;

public interface IOrderService {

    Order placeOrder(Long userId);
    List<Order> getOrderByUserId(Long userId);

}
