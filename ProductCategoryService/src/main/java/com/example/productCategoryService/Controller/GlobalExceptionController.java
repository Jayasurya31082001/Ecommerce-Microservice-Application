package com.example.productCategoryService.Controller;


import com.example.productCategoryService.Exception.CategoryNotFoundException;
import com.example.productCategoryService.Exception.DuplicateProductException;
import com.example.productCategoryService.Exception.ProductNotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionController {


    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleIlleResponseEntity(IllegalArgumentException ex){
        return ResponseEntity.status(550).body(ex.getMessage());
    }
    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<?> handleCategoryNotFoundException(CategoryNotFoundException ex) {
        return ResponseEntity.status(404).body(ex.getMessage());
    }
    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<?> handleProductNotFound(ProductNotFoundException ex) {
        return ResponseEntity.status(404).body(ex.getMessage());
    }

    @ExceptionHandler(DuplicateProductException.class)
    public ResponseEntity<?> handleDuplicateProduct(DuplicateProductException ex) {
        return ResponseEntity.status(409).body(ex.getMessage());
    }
}
