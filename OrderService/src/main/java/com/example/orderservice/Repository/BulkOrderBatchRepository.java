package com.example.orderservice.Repository;

import com.example.orderservice.Model.BulkOrderBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BulkOrderBatchRepository extends JpaRepository<BulkOrderBatch,Long> {

    @Query(value = """
            SELECT batch_id,
                   batch_status,
                   success_rows,
                   failed_rows,
                   total_rows,
                   created_at
            FROM bulk_order_batch
            WHERE batch_id = :batchId
            """, nativeQuery = true)
    List<Object[]> findByBatchIdNative(@Param("batchId") String batchId);

    Optional<BulkOrderBatch> findByBatchId(String batchId);
}


