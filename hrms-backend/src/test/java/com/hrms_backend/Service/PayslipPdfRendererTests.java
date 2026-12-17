package com.hrms_backend.Service;

import com.hrms_backend.Entity.PayrollEmployeeSnapshot;
import com.hrms_backend.Entity.PayrollRecord;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PayslipPdfRendererTests {

    @TempDir
    Path files;

    @Test
    void rendersLogoAndLongMixedScriptValuesOnOnePage() throws Exception {
        var logo = new BufferedImage(130, 65, BufferedImage.TYPE_INT_RGB);
        var graphics = logo.createGraphics();
        try {
            graphics.setColor(new Color(0, 96, 94));
            graphics.fillRoundRect(0, 0, 130, 65, 16, 16);
            graphics.setColor(Color.WHITE);
            graphics.drawString("NORTHSTAR", 28, 37);
        } finally {
            graphics.dispose();
        }
        Path path = files.resolve("company.png");
        ImageIO.write(logo, "png", path.toFile());

        var renderer = new PayslipPdfRenderer("Northstar Démo", path.toString(), "");
        var record = new PayrollRecord(null, LocalDate.of(2026, 12, 1), "INR", LocalDateTime.now());
        record.setAmounts(new BigDecimal("50000"), new BigDecimal("2500"), new BigDecimal("1500"),
                new BigDecimal("52500"), new BigDecimal("51000"));
        record.setSimulatedAt(LocalDateTime.now());
        var snapshot = new PayrollEmployeeSnapshot("रमा Sharma " + "W".repeat(70), "DEMO-42",
                "Research and Development - Product Engineering and Portfolio Project Support", "Software Engineer");
        byte[] result = renderer.render(record, snapshot, false);

        try (var pdf = Loader.loadPDF(result)) {
            assertThat(pdf.getNumberOfPages()).isEqualTo(1);
            assertThat(pdf.getPage(0).getResources().getXObjectNames()).hasSize(1);
            String extracted = new PDFTextStripper().getText(pdf);
            assertThat(extracted).contains("Northstar Démo", "रमा Sharma", "DEMO-42",
                    "Product Engineering", "Software Engineer", "INR 51,000.00", "Simulated payment recorded");
            assertThat(extracted.replaceAll("\\s+", "")).contains("W".repeat(70));
            BufferedImage preview = new PDFRenderer(pdf).renderImageWithDPI(0, 120);
            assertThat(preview.getWidth()).isGreaterThan(900);
            assertThat(preview.getHeight()).isGreaterThan(1300);
        }
    }
}
