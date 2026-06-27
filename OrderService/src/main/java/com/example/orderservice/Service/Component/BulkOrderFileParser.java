package com.example.orderservice.Service.Component;

import com.example.orderservice.DTO.BulkOrderValidationError;
import com.example.orderservice.Exception.BulkOrderValidationException;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class BulkOrderFileParser {

    private static final List<String> EXPECTED_HEADERS = List.of("UserId", "ProductId", "Quantity");

    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BulkOrderValidationException("BULK_ORDER_FILE_MISSING", "File is required", List.of());
        }

        String fileName = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase();
        if (!(fileName.endsWith(".xlsx") || fileName.endsWith(".xls"))) {
            throw new BulkOrderValidationException(
                    "BULK_ORDER_INVALID_FILE_TYPE",
                    "Only Excel files are supported",
                    List.of()
            );
        }
    }

    public ParsedFile parseAndValidate(MultipartFile file) {
        List<BulkOrderValidationError> errors = new ArrayList<>();
        List<ParsedRow> rows = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BulkOrderValidationException("BULK_ORDER_EMPTY_FILE", "Workbook has no sheets", List.of());
            }

            Sheet sheet = workbook.getSheet("BulkOrder");
            if (sheet == null) {
                throw new BulkOrderValidationException("BULK_ORDER_INVALID_FILE_TYPE", "Sheet 'BulkOrder' not found", List.of());
            }

            DataFormatter formatter = new DataFormatter();
            validateHeaders(sheet.getRow(0), formatter, errors);

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }

                int rowNumber = i + 1;
                Long userId = parseLong(cellValue(row, 0, formatter), "UserId", rowNumber, errors);
                Long productId = parseLong(cellValue(row, 1, formatter), "ProductId", rowNumber, errors);
                Integer quantity = parseInt(cellValue(row, 2, formatter), "Quantity", rowNumber, errors);

                if (quantity != null && quantity <= 0) {
                    errors.add(new BulkOrderValidationError(rowNumber, "Quantity", "Quantity must be greater than 0"));
                }

                if (userId != null && productId != null && quantity != null && quantity > 0) {
                    rows.add(new ParsedRow(userId, productId, quantity));
                }
            }
        } catch (BulkOrderValidationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BulkOrderValidationException("BULK_ORDER_INVALID_FILE_TYPE", "Unreadable Excel file", List.of());
        }

        if (!errors.isEmpty()) {
            throw new BulkOrderValidationException(
                    "BULK_ORDER_VALIDATION_FAILED",
                    "Bulk order file contains validation errors",
                    errors
            );
        }

        if (rows.isEmpty()) {
            throw new BulkOrderValidationException("BULK_ORDER_EMPTY_FILE", "No data rows found", List.of());
        }

        return new ParsedFile(rows);
    }

    private void validateHeaders(Row headerRow, DataFormatter formatter, List<BulkOrderValidationError> errors) {
        if (headerRow == null) {
            errors.add(new BulkOrderValidationError(1, "Headers", "Header row is missing"));
            return;
        }

        Set<String> seen = new HashSet<>();
        short lastCellNum = headerRow.getLastCellNum();

        for (int i = 0; i < Math.max(lastCellNum, EXPECTED_HEADERS.size()); i++) {
            String actual = cellValue(headerRow, i, formatter).trim().toLowerCase();

            if (!actual.isBlank() && !seen.add(actual)) {
                errors.add(new BulkOrderValidationError(1, "Headers", "Duplicate column found: " + actual));
            }

            if (i < EXPECTED_HEADERS.size()) {
                String expected = EXPECTED_HEADERS.get(i).toLowerCase();
                if (!expected.equals(actual)) {
                    errors.add(new BulkOrderValidationError(
                            1,
                            "Headers",
                            "Expected column '" + expected + "' at position " + (i + 1)
                    ));
                }
            } else if (!actual.isBlank()) {
                errors.add(new BulkOrderValidationError(1, "Headers", "Unexpected column found: " + actual));
            }
        }
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int i = 0; i < EXPECTED_HEADERS.size(); i++) {
            if (!cellValue(row, i, formatter).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String cellValue(Row row, int index, DataFormatter formatter) {
        Cell cell = row.getCell(index, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private Long parseLong(String value, String field, int rowNumber, List<BulkOrderValidationError> errors) {
        if (value.isBlank()) {
            errors.add(new BulkOrderValidationError(rowNumber, field, field + " is required"));
            return null;
        }

        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            errors.add(new BulkOrderValidationError(rowNumber, field, field + " must be a valid long"));
            return null;
        }
    }

    private Integer parseInt(String value, String field, int rowNumber, List<BulkOrderValidationError> errors) {
        if (value.isBlank()) {
            errors.add(new BulkOrderValidationError(rowNumber, field, field + " is required"));
            return null;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            errors.add(new BulkOrderValidationError(rowNumber, field, field + " must be a valid int"));
            return null;
        }
    }
}
