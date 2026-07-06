package com.example.orderservice.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LineOrderCreationResultDTO {
    private Long bulkOrderLineId;
    private Long userId;
    private Long productId;
    private Long orderId;
    private boolean isCreated;
    private String error;
}

