package com.example.orderservice.Repository;

import com.example.orderservice.Model.BulkOrderLine;
import com.example.orderservice.Model.LineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BulkOrderLineRepository extends JpaRepository<BulkOrderLine,Long> {
    @Query(value = """
        SELECT bol.user_id,
               bol.product_id,
               bol.quantity,
               bol.line_status,
               o.order_number,
               bol.error_message
        FROM bulk_order_line bol
        LEFT JOIN orders o ON bol.order_id = o.id
        WHERE bol.batch_id = :batchId
        ORDER BY bol.user_id
        """, nativeQuery = true)
    List<Object[]> findByBatchIdNative(@Param("batchId") String batchId);

    List<BulkOrderLine> findByBatchIdAndLineStatus(String batchId, LineStatus lineStatus);

    List<BulkOrderLine> findByBatchId(String batchId);
}
