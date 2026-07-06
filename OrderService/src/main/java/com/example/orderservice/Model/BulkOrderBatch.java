package com.example.orderservice.Model;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "bulk_order_batch")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkOrderBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String batchId;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private Integer totalRows;

    @Column(nullable = false)
    private Integer successRows;

    @Column(nullable = false)
    private Integer failedRows;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BatchStatus batchStatus;

    @Column(nullable = false)
    private OffsetDateTime createdAt;
}
