package com.example.orderservice.Service.Component;


import com.example.orderservice.Exception.BulkOrderValidationException;
import com.example.orderservice.Repository.BulkOrderBatchRepository;
import com.example.orderservice.Repository.BulkOrderLineRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class BulkOrderReportGenerator {

    private final BulkOrderBatchRepository batchRepository;
    private final BulkOrderLineRepository lineRepository;
    private final ExcelHelper excelHelper;

    public byte[] generate(String batchId) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            createSummarySheet(workbook, batchId);
            createLineSheet(workbook, batchId);

            workbook.write(outputStream);
            return outputStream.toByteArray();
        }
    }

    private void createSummarySheet(Workbook workbook, String batchId) {
        String[] headers = {"BatchId", "BatchStatus", "SuccessRows", "FailedRows", "TotalRows", "CreatedAt"};
        Object[][] data = getBatchSummary(batchId);
        createWorkSheet(workbook, "BulkOrder Header", headers, data);
    }

    private void createLineSheet(Workbook workbook, String batchId) {
        String[] headers = {"UserId", "ProductId", "Quantity", "LineStatus", "OrderNumber", "ErrorMessage"};
        Object[][] data = getLineItems(batchId);
        createWorkSheet(workbook, "BulkOrder Lines", headers, data);
    }

    private void createWorkSheet(Workbook workbook, String sheetName, String[] headers, Object[][] data) {
        CellStyle headerStyle = excelHelper.createHeaderStyle(workbook);
        CellStyle dataStyle = excelHelper.createDataStyle(workbook);

        var sheet = workbook.createSheet(sheetName);
        excelHelper.createHeaderRow(sheet, headerStyle, headers);
        excelHelper.createDataRows(sheet, dataStyle, data);
        excelHelper.autoSizeColumns(sheet, headers.length);
    }

    private Object[][] getBatchSummary(String batchId) {
        List<Object[]> rows = batchRepository.findByBatchIdNative(batchId);

        if (rows == null || rows.isEmpty()) {
            throw new BulkOrderValidationException(
                    "BULK_ORDER_BATCH_ID_NOT_FOUND",
                    "Invalid batch Id.",
                    List.of()
            );
        }

        return new Object[][]{rows.get(0)};
    }

    private Object[][] getLineItems(String batchId) {
        List<Object[]> rows = lineRepository.findByBatchIdNative(batchId);
        return rows.toArray(new Object[rows.size()][]);
    }
}
