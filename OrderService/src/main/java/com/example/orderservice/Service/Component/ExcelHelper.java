package com.example.orderservice.Service.Component;


import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

@Component
public class ExcelHelper {

    public CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();

        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 12);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);

        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        applyBorder(style);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);

        return style;
    }

    public CellStyle createDataStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        applyBorder(style);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    public CellStyle createInstructionStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();

        Font font = workbook.createFont();
        font.setItalic(true);
        font.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setFont(font);
        style.setWrapText(true);

        return style;
    }

    public void createHeaderRow(Sheet sheet, CellStyle headerStyle, String[] headers) {
        Row headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(25);

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    public void createDataRows(Sheet sheet, CellStyle dataStyle, Object[][] data) {
        for (int i = 0; i < data.length; i++) {
            Row row = sheet.createRow(i + 1);

            for (int j = 0; j < data[i].length; j++) {
                Cell cell = row.createCell(j);
                setCellValue(cell, data[i][j]);
                cell.setCellStyle(dataStyle);
            }
        }
    }

    public void autoSizeColumns(Sheet sheet, int columnCount) {
        for (int i = 0; i < columnCount; i++) {
            sheet.autoSizeColumn(i);
            int width = Math.min(sheet.getColumnWidth(i) + 1000, 255 * 256);
            sheet.setColumnWidth(i, width);
        }
    }

    public void createInstructionsSheet(Workbook workbook, CellStyle instructionStyle) {
        Sheet instructionsSheet = workbook.createSheet("Instructions");

        String[] instructions = {
                "BULK ORDER TEMPLATE - INSTRUCTIONS",
                "",
                "How to use this template:",
                "1. Fill in the 'BulkOrder' sheet with your order data",
                "2. Each row represents one product for a user",
                "3. Multiple rows with the same userId will be grouped into a single order",
                "",
                "Column Definitions:",
                "- userId: Required numeric user identifier",
                "- productId: Required numeric product identifier",
                "- quantity: Required quantity greater than 0"
        };

        for (int i = 0; i < instructions.length; i++) {
            Row row = instructionsSheet.createRow(i);
            Cell cell = row.createCell(0);
            cell.setCellValue(instructions[i]);

            if (i == 0) {
                CellStyle titleStyle = workbook.createCellStyle();
                Font titleFont = workbook.createFont();
                titleFont.setBold(true);
                titleFont.setFontHeightInPoints((short) 14);
                titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
                titleStyle.setFont(titleFont);
                cell.setCellStyle(titleStyle);
            } else {
                cell.setCellStyle(instructionStyle);
            }
        }

        instructionsSheet.setColumnWidth(0, 15000);
    }

    private void setCellValue(Cell cell, Object value) {
        if (value == null) {
            cell.setCellValue("");
        } else if (value instanceof String text) {
            cell.setCellValue(text);
        } else if (value instanceof Integer number) {
            cell.setCellValue(number);
        } else if (value instanceof Long number) {
            cell.setCellValue(number);
        } else if (value instanceof Double number) {
            cell.setCellValue(number);
        } else if (value instanceof Float number) {
            cell.setCellValue(number);
        } else if (value instanceof Boolean flag) {
            cell.setCellValue(flag);
        } else if (value instanceof Date date) {
            cell.setCellValue(date);
        } else if (value instanceof LocalDate || value instanceof LocalDateTime) {
            cell.setCellValue(value.toString());
        } else if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else {
            cell.setCellValue(String.valueOf(value));
        }
    }

    private void applyBorder(CellStyle style) {
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}