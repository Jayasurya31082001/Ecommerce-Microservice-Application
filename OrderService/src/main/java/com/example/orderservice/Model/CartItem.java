package com.example.orderservice.Model;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;


import java.math.BigDecimal;

@Getter
@Setter
@Entity
public class CartItem extends BaseModel {

    @NotNull
    private Long userId;
    @NotNull
   private Long productId;
   @NotNull
    private int quantity;
    private BigDecimal totalPrice;

}
