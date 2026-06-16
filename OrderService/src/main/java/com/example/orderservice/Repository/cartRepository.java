package com.example.orderservice.Repository;


import com.example.orderservice.Model.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface cartRepository extends JpaRepository<CartItem,Long> {
    Optional<CartItem> findByUserIdAndProductId(Long userId,Long productId);

    Void deleteCartItemByUserIdAndProductId(Long userId,Long productId);

    Optional<List<CartItem>> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
