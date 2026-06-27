package com.example.orderservice.Repository;

import com.example.orderservice.Model.BulkOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BulkOrderLineRepository extends JpaRepository<BulkOrderLine,Long> {
    @Query(value = """
            SELECT user_id,
                product_id,
                quantity,
                line_status,
                order_id,
                error_message
            FROM bulk_order_line
            WHERE batch_id = :batchId
            ORDER BY user_id
            """, nativeQuery = true)
    List<Object[]> findByBatchId(@Param("batchId") String batchId);
}
