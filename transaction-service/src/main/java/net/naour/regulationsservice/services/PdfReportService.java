package net.naour.regulationsservice.services;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class PdfReportService {

    private final Path reportsDir = Paths.get("reports");

    public PdfReportService() throws IOException {
        Files.createDirectories(reportsDir);
    }

    /** Enregistre le texte du rapport dans un PDF, retourne un reportId */
    public String saveReport(String reportText) {
        String reportId = UUID.randomUUID().toString();
        Path pdfPath = reportsDir.resolve("report-" + reportId + ".pdf");

        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 11);
                cs.setLeading(14f);
                cs.newLineAtOffset(50, 750);

                // découpe simple par lignes (pas parfait mais suffisant pour un premier jet)
                for (String line : reportText.split("\\R")) {
                    cs.showText(line.replace("\t", "    "));
                    cs.newLine();
                }

                cs.endText();
            }

            doc.save(pdfPath.toFile());
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la génération du PDF", e);
        }

        return reportId;
    }

    public Path getReportPath(String reportId) {
        return reportsDir.resolve("report-" + reportId + ".pdf");
    }
}
