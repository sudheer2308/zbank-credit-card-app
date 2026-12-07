package com.zbank.card.service;

import com.zbank.card.entity.Card;
import com.zbank.card.entity.CardTransaction;
import com.zbank.card.entity.CardPayment;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class StatementExporter {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] pdf(Card card, BigDecimal balance, List<CardTransaction> transactions) {
        return pdf(card, balance, transactions, java.util.Collections.emptyList());
    }

    public byte[] pdf(Card card, BigDecimal balance, List<CardTransaction> transactions, List<CardPayment> payments) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDPageContentStream stream = new PDPageContentStream(document, page);
            float y = 748;
            y = line(stream, "Z Bank credit card statement", 48, y, 18, PDType1Font.HELVETICA_BOLD);
            y -= 8;
            y = line(stream, "Card: " + CardNumberGenerator.mask(card.getCardNumber()) + "    Type: " + card.getCardType().name(), 48, y, 10, PDType1Font.HELVETICA);
            y = line(stream, "Credit limit: $" + money(card.getCreditLimit()) + "    Current balance: $" + money(balance), 48, y, 10, PDType1Font.HELVETICA);
            y = line(stream, "Available credit: $" + money(card.getCreditLimit().subtract(balance).max(BigDecimal.ZERO)) + "    Generated: " + DATE.format(LocalDateTime.now()), 48, y, 10, PDType1Font.HELVETICA);
            y -= 8;
            y = line(stream, "Date                 Type       Region         Channel      Merchant / reference              Amount", 48, y, 8, PDType1Font.HELVETICA_BOLD);
            y = line(stream, "--------------------------------------------------------------------------------", 48, y, 9, PDType1Font.HELVETICA);
            for (CardTransaction tx : transactions) {
                if (y < 55) {
                    stream.close();
                    page = new PDPage();
                    document.addPage(page);
                    stream = new PDPageContentStream(document, page);
                    y = 748;
                    y = line(stream, "Z Bank credit card statement (continued)", 48, y, 14, PDType1Font.HELVETICA_BOLD);
                }
                String merchant = ascii(tx.getMerchantName());
                if (merchant.length() > 28) merchant = merchant.substring(0, 25) + "...";
                String row = String.format("%-20s %-10s %-14s %-12s %-30s $%s",
                        DATE.format(tx.getTransactionAt()), "PURCHASE", tx.getRegion().name(), tx.getChannel().name(), merchant, money(tx.getAmount()));
                y = line(stream, row, 48, y, 8, PDType1Font.HELVETICA);
            }
            for (CardPayment payment : payments) {
                if (y < 55) {
                    stream.close(); page = new PDPage(); document.addPage(page);
                    stream = new PDPageContentStream(document, page); y = 748;
                    y = line(stream, "Z Bank credit card statement (continued)", 48, y, 14, PDType1Font.HELVETICA_BOLD);
                }
                String row = String.format("%-20s %-10s %-14s %-12s %-30s -$%s",
                        DATE.format(payment.getPaymentAt()), "PAYMENT", "", "", payment.getReference().substring(0, 12), money(payment.getAmount()));
                y = line(stream, row, 48, y, 8, PDType1Font.HELVETICA);
            }
            if (transactions.isEmpty() && payments.isEmpty()) line(stream, "No account activity.", 48, y, 9, PDType1Font.HELVETICA);
            stream.close();
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate PDF statement", e);
        }
    }

    public byte[] excel(Card card, BigDecimal balance, List<CardTransaction> transactions) {
        return excel(card, balance, transactions, java.util.Collections.emptyList());
    }

    public byte[] excel(Card card, BigDecimal balance, List<CardTransaction> transactions, List<CardPayment> payments) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Statement");
            sheet.createRow(0).createCell(0).setCellValue("Z Bank credit card statement");
            sheet.createRow(1).createCell(0).setCellValue("Card: " + CardNumberGenerator.mask(card.getCardNumber()));
            sheet.createRow(2).createCell(0).setCellValue("Card type: " + card.getCardType().name());
            sheet.createRow(3).createCell(0).setCellValue("Credit limit");
            sheet.getRow(3).createCell(1).setCellValue(card.getCreditLimit().doubleValue());
            sheet.createRow(4).createCell(0).setCellValue("Current balance");
            sheet.getRow(4).createCell(1).setCellValue(balance.doubleValue());
            sheet.createRow(5).createCell(0).setCellValue("Available credit");
            sheet.getRow(5).createCell(1).setCellValue(card.getCreditLimit().subtract(balance).max(BigDecimal.ZERO).doubleValue());
            String[] headers = {"Date", "Type", "Region", "Channel", "Merchant / reference", "Amount"};
            Row header = sheet.createRow(7);
            CellStyle bold = workbook.createCellStyle(); Font font = workbook.createFont(); font.setBold(true); bold.setFont(font);
            for (int i = 0; i < headers.length; i++) { Cell cell = header.createCell(i); cell.setCellValue(headers[i]); cell.setCellStyle(bold); }
            int rowIndex = 8;
            for (CardTransaction tx : transactions) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(DATE.format(tx.getTransactionAt()));
                row.createCell(1).setCellValue("PURCHASE");
                row.createCell(2).setCellValue(tx.getRegion().name());
                row.createCell(3).setCellValue(tx.getChannel().name());
                row.createCell(4).setCellValue(tx.getMerchantName());
                row.createCell(5).setCellValue(tx.getAmount().doubleValue());
            }
            for (CardPayment payment : payments) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(DATE.format(payment.getPaymentAt()));
                row.createCell(1).setCellValue("PAYMENT");
                row.createCell(2).setCellValue("");
                row.createCell(3).setCellValue("");
                row.createCell(4).setCellValue(payment.getReference());
                row.createCell(5).setCellValue(-payment.getAmount().doubleValue());
            }
            for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate Excel statement", e);
        }
    }

    private float line(PDPageContentStream stream, String value, float x, float y, float size,
                       org.apache.pdfbox.pdmodel.font.PDFont font) throws IOException {
        stream.beginText(); stream.setFont(font, size); stream.newLineAtOffset(x, y);
        stream.showText(ascii(value)); stream.endText();
        return y - (size + 6);
    }
    private String money(BigDecimal value) { return value == null ? "0.00" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(); }
    private String ascii(String value) {
        return value == null ? "" : value.replaceAll("[^\\x20-\\xFF]", "?").replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
}
