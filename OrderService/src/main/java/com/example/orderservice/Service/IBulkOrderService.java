package com.example.orderservice.Service;

import com.example.orderservice.DTO.BulkUploadResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface IBulkOrderService {
    public byte[] downloadTemplate() throws IOException;
    public BulkUploadResponse upload(MultipartFile file);
    public byte[] downloadReportByBatchId(String batchId) throws IOException;
}
