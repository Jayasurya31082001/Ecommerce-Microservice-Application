package com.example.orderservice.Service;


import com.example.orderservice.Client.RestTemplateAPIClient;
import com.example.orderservice.DTO.ProductResponseDTO;
import com.example.orderservice.DTO.UserResponseDTO;
import com.example.orderservice.DTO.cartItemRequestDTO;
import com.example.orderservice.Exception.ProductNotFoundException;
import com.example.orderservice.Model.CartItem;
import com.example.orderservice.Repository.cartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.apache.catalina.User;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional

public class CartServiceImpl implements ICartService {
    @Value("${userauth.url}")
    private String userAuthUrl;
    @Value("${productcategory.url}")
    private  String productCategoryUrl;

    private final cartRepository cartRepository;
    private final RestTemplateAPIClient restTemplateAPIClient;


    @Override

    public synchronized CartItem addToCart(Long userId, cartItemRequestDTO lineItemRequestDTO) {


        UserResponseDTO user = getUserDetails(userId);
        ProductResponseDTO product = getProductDetails(lineItemRequestDTO.getProductId());
        Optional<CartItem> lineItemOptional = cartRepository.findByUserIdAndProductId(userId, lineItemRequestDTO.getProductId());
        if(lineItemOptional.isPresent()) {
            CartItem lineItem = lineItemOptional.get();
            lineItem.setQuantity(lineItem.getQuantity() + lineItemRequestDTO.getQuantity());
            lineItem.setTotalPrice(product.getPrice().multiply(BigDecimal.valueOf(lineItem.getQuantity())));
          restTemplateAPIClient.patchRequest(productCategoryUrl+"/v1/product/"+lineItemRequestDTO.getProductId()+"/reduce?qty="+lineItemRequestDTO.getQuantity(),null,ProductResponseDTO.class);
            return cartRepository.save(lineItem);
        } else {
            CartItem lineItem = new CartItem();
            lineItem.setUserId(userId);
            lineItem.setProductId(lineItemRequestDTO.getProductId());
           lineItem.setQuantity(lineItemRequestDTO.getQuantity());
            lineItem.setTotalPrice(product.getPrice().multiply(BigDecimal.valueOf(lineItem.getQuantity())));
            restTemplateAPIClient.patchRequest(productCategoryUrl+"/v1/product/"+lineItemRequestDTO.getProductId()+"/reduce?qty="+lineItemRequestDTO.getQuantity(),null,ProductResponseDTO.class);

            return cartRepository.save(lineItem);
        }
    }

    @Override
    public boolean removeItemFromCart(Long userId, Long productId) {
        UserResponseDTO user = getUserDetails(userId);
        ProductResponseDTO product = getProductDetails(productId);
        Optional<CartItem> lineItemOptional = cartRepository.findByUserIdAndProductId(userId,productId);
        if (lineItemOptional.isPresent()) {
            product.setQuantity(product.getQuantity() + lineItemOptional.get().getQuantity());
            restTemplateAPIClient.patchRequest(productCategoryUrl+"/v1/product/"+productId+"/restore?qty="+lineItemOptional.get().getQuantity(),null,ProductResponseDTO.class);
            cartRepository.delete(lineItemOptional.get());
            return true;
        } else {
            return false;
        }
    }

    @Override
    public List<CartItem> fetchCart(Long userId) {
       UserResponseDTO user = getUserDetails(userId);

        Optional<List<CartItem>> lineItemOptional = cartRepository.findByUserId(userId);
       if(lineItemOptional.isEmpty()) throw new ProductNotFoundException("Cart is empty for user with id: " + userId);
         return lineItemOptional.get();

    }
    @Override
    public boolean clearCart(Long userId){
        UserResponseDTO user = getUserDetails(userId);
        cartRepository.deleteByUserId(userId);
        return true;
    }


    public UserResponseDTO getUserDetails(Long userId){
        ResponseEntity<UserResponseDTO> userResponseDTOResponseEntity = restTemplateAPIClient.getRequest(userAuthUrl+"/v1/user/{id}",UserResponseDTO.class,userId);
        if(userResponseDTOResponseEntity.getStatusCode().is2xxSuccessful()) {
            UserResponseDTO userResponseDTO = userResponseDTOResponseEntity.getBody();
            if(userResponseDTO == null) throw new NullPointerException("User not found with id: " + userId);
            return userResponseDTO;
        } else {
            throw new RuntimeException("Failed to fetch user information");
        }
    }

    public ProductResponseDTO getProductDetails(Long productId){
        ResponseEntity<ProductResponseDTO> productResponseDTOResponseEntity = restTemplateAPIClient.getRequest(productCategoryUrl+"/v1/product/{id}", ProductResponseDTO.class,productId);
        if(productResponseDTOResponseEntity.getStatusCode().is2xxSuccessful()) {
            ProductResponseDTO productResponseDTO = productResponseDTOResponseEntity.getBody();
            if(productResponseDTO == null) throw new NullPointerException("Product not found with id: " + productId);
        return productResponseDTO;
        } else {
            throw new RuntimeException("Failed to fetch product information");
        }

    }
}
