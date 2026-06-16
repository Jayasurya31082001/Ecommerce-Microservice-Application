package com.example.orderservice.Exception;

public class ProductOutOfStockException extends RuntimeException {
    public ProductOutOfStockException(String message) {
        super(message);
    }
    public ProductOutOfStockException(){
        super();
    }
}
