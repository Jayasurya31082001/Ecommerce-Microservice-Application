package com.example.orderservice.Controller;

import com.example.orderservice.DTO.BulkUploadResponse;
import com.example.orderservice.Service.IBulkOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/bulkorder")
@Tag(name = "Bulk Order Controller", description = "APIs for managing bulk orders")
@RequiredArgsConstructor
public class BulkOrderController {
    private  final IBulkOrderService bulkOrderService;

    @GetMapping("/Template")
    @Operation(description = "Download the bulk order template")
    public ResponseEntity<byte[]> downloadBulkOrderTemplate() throws IOException {
      byte[] template =  bulkOrderService.downloadTemplate();
      return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=bulkorderTemplate.xlsx").body(template);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(description = "upload the bulk orders for processing")
    public ResponseEntity<BulkUploadResponse> upload(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bulkOrderService.upload(file));
    }

    @GetMapping("/batch/{batchId}")
    @Operation(description = "Download the bulk order report by batch id.")
    public ResponseEntity<byte[]> downloadOrderReportBatchId(@PathVariable String batchId) throws IOException {
        byte[] template = bulkOrderService.downloadReportByBatchId(batchId);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename="+batchId+".xlsx").body(template);
    }
}
