package com.example.orderservice.Service;

import com.example.orderservice.Service.Component.BulkOrderFileParser;
import com.example.orderservice.Service.Component.BulkOrderReportGenerator;
import com.example.orderservice.Service.Component.BulkOrderTemplateGenerator;
import com.example.orderservice.Service.Component.ParsedFile;
import com.example.orderservice.DTO.BulkUploadResponse;
import com.example.orderservice.Model.BatchStatus;
import com.example.orderservice.Model.BulkOrderBatch;
import com.example.orderservice.Model.BulkOrderLine;
import com.example.orderservice.Model.LineStatus;
import com.example.orderservice.Repository.BulkOrderBatchRepository;
import com.example.orderservice.Repository.BulkOrderLineRepository;
import com.example.orderservice.Service.Batch.AsyncBatchProcessingService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BulkOrderService implements IBulkOrderService {

    private final BulkOrderBatchRepository batchRepository;
    private final BulkOrderLineRepository lineRepository;
    private final BulkOrderTemplateGenerator templateGenerator;
    private final BulkOrderReportGenerator reportGenerator;
    private final BulkOrderFileParser fileParser;
    private final AsyncBatchProcessingService asyncBatchProcessingService;

    @Override
    public byte[] downloadTemplate() throws IOException {
        return templateGenerator.generate();
    }

    @Override
    public byte[] downloadReportByBatchId(String batchId) throws IOException {
        return reportGenerator.generate(batchId);
    }

    @Override
    @Transactional
    public BulkUploadResponse upload(MultipartFile file) {
        fileParser.validateFile(file);
        ParsedFile parsedFile = fileParser.parseAndValidate(file);

        String batchId = "BATCH-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        OffsetDateTime now = OffsetDateTime.now();

        batchRepository.save(BulkOrderBatch.builder()
                .batchId(batchId)
                .fileName(file.getOriginalFilename())
                .totalRows(parsedFile.rows().size())
                .successRows(parsedFile.rows().size())
                .failedRows(0)
                .batchStatus(BatchStatus.UPLOADED)
                .createdAt(now)
                .build());

        List<BulkOrderLine> lines = parsedFile.rows().stream()
                .map(row -> BulkOrderLine.builder()
                        .batchId(batchId)
                        .userId(row.userId())
                        .productId(row.productId())
                        .quantity(row.quantity())
                        .lineStatus(LineStatus.PENDING)
                        .createdAt(now)
                        .build())
                .toList();

        lineRepository.saveAll(lines);

        // Trigger async batch processing (validation + order creation + quantity reduction)
        asyncBatchProcessingService.processFullBatchAsync(batchId);

        return new BulkUploadResponse(
                batchId,
                BatchStatus.UPLOADED.name(),
                lines.size(),
                "Bulk order file uploaded successfully. Validation and order creation will proceed asynchronously."
        );
    }
}