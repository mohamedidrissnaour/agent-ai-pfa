package net.naour.regulationsservice.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import lombok.RequiredArgsConstructor;
import net.naour.regulationsservice.agents.RegulationAnalyzerAgent;
import net.naour.regulationsservice.dto.ContractAnalysisResult;
import net.naour.regulationsservice.dto.DocumentTypeResult;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
@Service
@RequiredArgsConstructor
public class ContractSimilarityAnalysisService {

    private final EmbeddingModel embeddingModel;
    private final ContentRetriever contentRetriever;
    private final SimilarityService similarityService;
    private final RegulationAnalyzerAgent regulationAnalyzerAgent;
    private final ObjectMapper objectMapper;

    public Mono<DocumentTypeResult> detectIfContract(String text) {

        String prompt = """
            You are a document classifier.
            Determine if the following document is a CONTRACT or NOT.
            A contract contains obligations, parties, signatures, clauses, durations, etc.

            Answer ONLY in JSON:
            {
              "isContract": true/false,
              "reason": "short explanation"
            }

            Document:
            """ + text;

        return regulationAnalyzerAgent.analyzeContent(prompt)
                .reduce(new StringBuilder(), StringBuilder::append)
                .map(sb -> {
                    try {
                        // on suppose que le LLM renvoie du JSON brut
                        return objectMapper.readValue(sb.toString(), DocumentTypeResult.class);
                    } catch (Exception e) {
                        // en cas de souci de parsing, on considère "pas contrat"
                        return new DocumentTypeResult(false,
                                "Unable to parse JSON response from LLM for document type detection.");
                    }
                });
    }


    public Mono<ContractAnalysisResult> analyzeContract(String contractText) {

        List<TextSegment> segments = DocumentSplitters
                .recursive(500, 100)
                .split(new Document(contractText));

        StringBuilder enrichedContext = new StringBuilder(
                """
                You must analyze a player trial contract vs legal regulations.
                For each clause below, you have:
                - the contract text
                - a legal article retrieved by RAG
                - a similarity score between 0 and 100 (cosine * 100)
                Use the score as an indicator (but always read the texts).
                """
        ).append("\n\n");

        List<Double> scores = new ArrayList<>();
        int clauseIndex = 0;

        for (TextSegment segment : segments) {
            clauseIndex++;

            Embedding contractEmb = embeddingModel.embed(segment.text()).content();
            float[] vContract = contractEmb.vector();

            List<Content> retrieved =
                    contentRetriever.retrieve(Query.from(segment.text()));
            if (retrieved.isEmpty()) continue;

            // on ne prend que le meilleur match
            Content best = retrieved.get(0);
            String lawText = best.textSegment().text();

            Embedding lawEmb = embeddingModel.embed(lawText).content();
            float[] vLaw = lawEmb.vector();

            double score = similarityService.similarityScore(vContract, vLaw);
            scores.add(score);

            String interp = similarityService.interpret(score);

            enrichedContext.append("=== Clause ").append(clauseIndex).append(" ===\n")
                    .append("Contract clause:\n")
                    .append(segment.text()).append("\n\n")
                    .append("Legal article (candidate match):\n")
                    .append(lawText).append("\n\n")
                    .append("Similarity_score: ").append(score).append(" / 100\n")
                    .append("Interpretation: ").append(interp).append("\n\n");
        }

        double globalScore = scores.isEmpty()
                ? 0.0
                : scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        String decision = (globalScore >= 70)
                ? "APPROVED"
                : "REFUSED";

        // Appel LLM pour générer le rapport texte
        return regulationAnalyzerAgent.analyzeContent(enrichedContext.toString())
                .reduce(new StringBuilder(), StringBuilder::append)
                .map(sb -> new ContractAnalysisResult(globalScore, decision, sb.toString()));
    }
}
