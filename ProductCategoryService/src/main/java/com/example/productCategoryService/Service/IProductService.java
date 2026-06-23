package com.example.productCategoryService.Service;


import com.example.productCategoryService.DTO.ProductRequestDTO;
import com.example.productCategoryService.DTO.ProductResponseDTO;
import com.example.productCategoryService.Model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IProductService {
    ProductResponseDTO createProduct(ProductRequestDTO dto);

    ProductResponseDTO getProductById(Long id);

    List<ProductResponseDTO> getAllProducts();

    Page<ProductResponseDTO> getAllProducts(Pageable pageable);

    ProductResponseDTO updateProduct(Long id, ProductRequestDTO dto);

    boolean deleteProduct(Long id); // soft delete

    ProductResponseDTO addQuantity(Long productId, int quantityToAdd);
    ProductResponseDTO reduceQuantity(Long prductId,int quantityToReduce);
}
