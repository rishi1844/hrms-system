package com.hrms_backend.Service;

import com.hrms_backend.Entity.PayrollEmployeeSnapshot;
import com.hrms_backend.Entity.PayrollRecord;
import com.hrms_backend.Exception.ResourceConflictException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.BreakIterator;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class PayslipPdfRenderer {

    private static final Color INK = new Color(24, 41, 64);
    private static final Color MUTED = new Color(73, 88, 105);
    private static final Color ACCENT = new Color(0, 96, 94);
    private static final Color RULE = new Color(219, 227, 234);
    private static final Color LIGHT = new Color(232, 244, 242);
    private static final float LEFT = 52;
    private static final float RIGHT = PDRectangle.A4.getWidth() - LEFT;
    private static final float BODY_SIZE = 11;
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);

    private final String companyName;
    private final byte[] fontFile;
    private final byte[] logoFile;

    public PayslipPdfRenderer(@Value("${hrms.payslip.company-name:HRMS}") String companyName,
                              @Value("${hrms.payslip.logo-path:}") String logoPath,
                              @Value("${hrms.payslip.font-path:}") String fontPath) throws IOException {
        this.companyName = companyName.isBlank() ? "HRMS" : companyName.strip();
        if (this.companyName.length() > 100) {
            throw new IllegalArgumentException("Payslip company name cannot exceed 100 characters");
        }
        if (fontPath.isBlank()) {
            try (var input = new ClassPathResource("payslip/NotoSansDevanagari-Regular.ttf").getInputStream()) {
                this.fontFile = input.readAllBytes();
            }
        } else {
            this.fontFile = readConfiguredFile(fontPath, 20 * 1024 * 1024, "font");
        }
        this.logoFile = logoPath.isBlank() ? null : readConfiguredFile(logoPath, 2 * 1024 * 1024, "logo");
    }

    byte[] render(PayrollRecord payroll, PayrollEmployeeSnapshot employee, boolean legacy) {
        try (PDDocument document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            document.getDocumentInformation().setTitle("Payslip - " + payroll.getPeriodStart().format(MONTH_FORMAT));
            PDFont body = PDType0Font.load(document, new ByteArrayInputStream(fontFile));
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            try (var content = new PDPageContentStream(document, page)) {
                float y = drawHeader(document, content, body, bold, payroll);
                y = drawEmployee(content, body, bold, employee, y);
                y = drawAmounts(content, body, bold, payroll, y - 22);
                drawPayment(content, body, bold, payroll, y - 50);
                if (legacy) {
                    text(content, body, 9, MUTED, LEFT, 68,
                            "Employee details reflect the current profile for this historical payroll.");
                }
            }
            document.save(output);
            return output.toByteArray();
        } catch (IllegalArgumentException ex) {
            throw new ResourceConflictException("Payslip could not render the configured font or logo. Check the payslip settings.");
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate the payslip PDF", ex);
        }
    }

    private float drawHeader(PDDocument document, PDPageContentStream content, PDFont body, PDFont bold,
                             PayrollRecord payroll) throws IOException {
        if (logoFile != null) {
            var logo = PDImageXObject.createFromByteArray(document, logoFile, "Company logo");
            float scale = Math.min(78f / logo.getWidth(), 40f / logo.getHeight());
            float width = logo.getWidth() * scale;
            float height = logo.getHeight() * scale;
            content.drawImage(logo, RIGHT - width, 771 - height / 2, width, height);
        }
        float y = 782;
        for (String line : wrap(body, 13, companyName, RIGHT - LEFT - 100)) {
            text(content, body, 13, ACCENT, LEFT, y, line);
            y -= 16;
        }
        float titleY = Math.min(720, y - 18);
        text(content, bold, 32, INK, LEFT, titleY, "Payslip");
        rightText(content, body, 12, MUTED, titleY + 4, payroll.getPeriodStart().format(MONTH_FORMAT));
        rule(content, titleY - 21);
        return titleY - 50;
    }

    private float drawEmployee(PDPageContentStream content, PDFont body, PDFont bold,
                               PayrollEmployeeSnapshot employee, float headingY) throws IOException {
        text(content, bold, 14, INK, LEFT, headingY, "Employee details");
        float y = headingY - 28;
        y = field(content, body, "Employee name", employee.name(), y);
        y = field(content, body, "Employee code", employee.employeeCode(), y);
        y = field(content, body, "Department", employee.departmentName(), y);
        return field(content, body, "Designation", employee.designation(), y);
    }

    private float field(PDPageContentStream content, PDFont font, String label, String value, float y) throws IOException {
        float valueX = LEFT + 138;
        text(content, font, BODY_SIZE, MUTED, LEFT, y, label);
        for (String line : wrap(font, BODY_SIZE, value, RIGHT - valueX)) {
            text(content, font, BODY_SIZE, INK, valueX, y, line);
            y -= 15;
        }
        return y - 10;
    }

    private float drawAmounts(PDPageContentStream content, PDFont body, PDFont bold, PayrollRecord record,
                              float y) throws IOException {
        text(content, bold, 14, INK, LEFT, y, "Salary breakdown");
        y -= 25;
        String currency = record.getCurrency();
        y = amountRow(content, body, "Base salary", currency, record.getBaseSalary(), y);
        y = amountRow(content, body, "Additional earnings", currency, record.getAdditionalEarnings(), y);
        y = amountRow(content, bold, "Gross earnings", currency, record.getGrossEarnings(), y);
        y = amountRow(content, body, "Deductions", currency, record.getDeductions(), y);
        content.setNonStrokingColor(LIGHT);
        content.addRect(LEFT - 10, y - 17, RIGHT - LEFT + 20, 38);
        content.fill();
        text(content, bold, 14, INK, LEFT, y - 3, "Net payable salary");
        rightText(content, bold, 15, ACCENT, y - 3, money(currency, record.getNetPayable()));
        return y;
    }

    private float amountRow(PDPageContentStream content, PDFont font, String label, String currency,
                            BigDecimal amount, float y) throws IOException {
        text(content, font, BODY_SIZE, INK, LEFT, y, label);
        rightText(content, font, BODY_SIZE, INK, y, money(currency, amount));
        rule(content, y - 9);
        return y - 29;
    }

    private void drawPayment(PDPageContentStream content, PDFont body, PDFont bold, PayrollRecord record,
                             float y) throws IOException {
        text(content, bold, 12, INK, LEFT, y, "Payment status");
        if (record.getSimulatedAt() != null) {
            text(content, bold, BODY_SIZE, ACCENT, LEFT, y - 20, "Simulated payment recorded");
            text(content, body, BODY_SIZE, MUTED, LEFT, y - 38, "No funds were transferred.");
        } else {
            text(content, body, BODY_SIZE, MUTED, LEFT, y - 20, "Unpaid");
        }
    }

    private void text(PDPageContentStream content, PDFont font, float size, Color color, float x, float y,
                      String value) throws IOException {
        content.setNonStrokingColor(color);
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(value);
        content.endText();
    }

    private void rightText(PDPageContentStream content, PDFont font, float size, Color color, float y,
                           String value) throws IOException {
        text(content, font, size, color, RIGHT - width(font, size, value), y, value);
    }

    private void rule(PDPageContentStream content, float y) throws IOException {
        content.setStrokingColor(RULE);
        content.setLineWidth(0.65f);
        content.moveTo(LEFT, y);
        content.lineTo(RIGHT, y);
        content.stroke();
    }

    private List<String> wrap(PDFont font, float size, String value, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        String remaining = value.replaceAll("[\\p{Cc}\\p{Z}]+", " ").strip();
        while (width(font, size, remaining) > maxWidth) {
            int end = fittingBreak(BreakIterator.getLineInstance(Locale.ROOT), font, size, remaining, maxWidth);
            if (end == 0) {
                end = fittingBreak(BreakIterator.getCharacterInstance(Locale.ROOT), font, size, remaining, maxWidth);
            }
            if (end == 0) {
                throw new IllegalArgumentException("Unable to fit a payslip text character");
            }
            lines.add(remaining.substring(0, end).stripTrailing());
            remaining = remaining.substring(end).stripLeading();
        }
        lines.add(remaining);
        return lines;
    }

    private int fittingBreak(BreakIterator breaks, PDFont font, float size, String value, float maxWidth) throws IOException {
        breaks.setText(value);
        int last = 0;
        for (int end = breaks.next(); end != BreakIterator.DONE; end = breaks.next()) {
            if (width(font, size, value.substring(0, end).stripTrailing()) > maxWidth) {
                break;
            }
            last = end;
        }
        return last;
    }

    private float width(PDFont font, float size, String value) throws IOException {
        return font.getStringWidth(value) * size / 1000f;
    }

    private String money(String currency, BigDecimal amount) {
        return currency + " " + String.format(Locale.ENGLISH, "%,.2f", amount);
    }

    private byte[] readConfiguredFile(String path, int limit, String asset) throws IOException {
        try (var input = Files.newInputStream(Path.of(path))) {
            byte[] content = input.readNBytes(limit + 1);
            if (content.length == 0 || content.length > limit) {
                throw new IllegalArgumentException("Payslip " + asset + " exceeds the supported file size or is empty");
            }
            return content;
        }
    }
}
