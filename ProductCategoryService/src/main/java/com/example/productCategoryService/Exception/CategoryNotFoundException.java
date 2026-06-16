package com.example.productCategoryService.Exception;

public class CategoryNotFoundException extends RuntimeException{
    public CategoryNotFoundException(String message){
        super(message);
    }
    public CategoryNotFoundException(){
        super();
    }

}
