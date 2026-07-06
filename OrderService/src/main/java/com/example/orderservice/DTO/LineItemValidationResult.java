package com.example.orderservice.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LineItemValidationResult {
    private Long bulkOrderLineId;
    private Long userId;
    private Long productId;
    private Integer quantity;
    private boolean isValid;
    private List<String> errors;
}

