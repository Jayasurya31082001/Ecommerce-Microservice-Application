package com.example.orderservice.Service.Component;


import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Component
@RequiredArgsConstructor
public class BulkOrderTemplateGenerator {

    private final ExcelHelper excelHelper;

    public byte[] generate() throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("BulkOrder");
            CellStyle headerStyle = excelHelper.createHeaderStyle(workbook);
            CellStyle dataStyle = excelHelper.createDataStyle(workbook);
            CellStyle instructionStyle = excelHelper.createInstructionStyle(workbook);

            String[] headers = {"userId", "productId", "quantity"};
            Object[][] sampleData = {
                    {1L, 101L, 2},
                    {1L, 102L, 5},
                    {2L, 103L, 1},
                    {2L, 104L, 3},
                    {3L, 105L, 10}
            };

            excelHelper.createHeaderRow(sheet, headerStyle, headers);
            excelHelper.createDataRows(sheet, dataStyle, sampleData);
            excelHelper.autoSizeColumns(sheet, headers.length);
            excelHelper.createInstructionsSheet(workbook, instructionStyle);

            workbook.write(outputStream);
            return outputStream.toByteArray();
        }
    }
}