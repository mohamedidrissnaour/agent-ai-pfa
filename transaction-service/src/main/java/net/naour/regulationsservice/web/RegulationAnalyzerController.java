package net.naour.regulationsservice.web;

import lombok.RequiredArgsConstructor;
import net.naour.regulationsservice.dto.ContractAnalysisResponse;
import net.naour.regulationsservice.dto.ContractAnalysisResult;
import net.naour.regulationsservice.dto.DocumentTypeResult;
import net.naour.regulationsservice.services.ContractSimilarityAnalysisService;
import net.naour.regulationsservice.services.PdfReportService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
@CrossOrigin("*")
public class RegulationAnalyzerController {

    private final ContractSimilarityAnalysisService contractSimilarityAnalysisService;
    private final PdfReportService pdfReportService;

    @PostMapping(
            value = "/analyze-pdf",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public Mono<ContractAnalysisResponse> analyzePdf(@RequestPart("file") MultipartFile file) throws IOException {

        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            return contractSimilarityAnalysisService.detectIfContract(text)
                    .flatMap((DocumentTypeResult type) -> {
                        if (!type.isContract()) {
                            // 👉 ce n’est pas un contrat
                            return Mono.just(
                                    new ContractAnalysisResponse(
                                            0.0,
                                            null,
                                            null,
                                            "NOT_CONTRACT",
                                            type.reason()
                                    )
                            );
                        }

                        // 2) sinon, on fait l’analyse complète
                        return contractSimilarityAnalysisService.analyzeContract(text)
                                .map((ContractAnalysisResult result) -> {
                                    String reportId = pdfReportService.saveReport(result.reportText());
                                    return new ContractAnalysisResponse(
                                            result.globalScore(),
                                            result.decision(),
                                            reportId,
                                            "CONTRACT",
                                            null
                                    );
                                });
                    });
        }
    }


        // 🔜 Plus tard :
        // @GetMapping(value = "/report/{id}", produces = MediaType.APPLICATION_PDF_VALUE)
        // public ResponseEntity<byte[]> downloadReport(@PathVariable String id) { ... }

    @GetMapping("/report/{reportId}")
    public ResponseEntity<byte[]> downloadReport(@PathVariable String reportId) throws IOException {
        Path pdfPath = pdfReportService.getReportPath(reportId);
        if (!Files.exists(pdfPath)) {
            return ResponseEntity.notFound().build();
        }

        byte[] bytes = Files.readAllBytes(pdfPath);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"rapport-" + reportId + ".pdf\"")
                .body(bytes);
    }
    }
