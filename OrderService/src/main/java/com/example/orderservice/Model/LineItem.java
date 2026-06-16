package com.example.orderservice.Model;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity

@NoArgsConstructor
public class LineItem extends BaseModel {
    @ManyToOne
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;
    @NotNull
private Long productId;
    @NotNull
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal subTotal;


}
