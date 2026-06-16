package com.example.orderservice.Service;


import com.example.orderservice.Model.Order;

public interface IOrderService {

    Order placeOrder(Long userId);
}
