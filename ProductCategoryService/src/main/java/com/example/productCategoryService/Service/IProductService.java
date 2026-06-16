package com.example.productCategoryService.Service;


import com.example.productCategoryService.DTO.ProductRequestDTO;
import com.example.productCategoryService.Model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IProductService {
    Product createProduct(ProductRequestDTO dto);

    Product getProductById(Long id);

    List<Product> getAllProducts();

    Page<Product> getAllProducts(Pageable pageable);

    Product updateProduct(Long id, ProductRequestDTO dto);

    boolean deleteProduct(Long id); // soft delete

    Product addQuantity(Long productId, int quantityToAdd);
    Product reduceQuantity(Long prductId,int quantityToReduce);
}
