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
public class BatchOrderCreationResultDTO {
    private String batchId;
    private int totalLines;
    private int createdLines;
    private int failedLines;
    private List<LineOrderCreationResultDTO> results;
}

