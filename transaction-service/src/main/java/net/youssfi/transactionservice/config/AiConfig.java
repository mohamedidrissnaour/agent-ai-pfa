package net.youssfi.transactionservice.config;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.Tokenizer;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiTokenizer;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.util.ArrayList;
import java.util.List;


@Configuration
public class AiConfig {


    @Bean
    Tokenizer tokenizer() {
        // Utilise la librairie TikToken fournie par ce module.
        // Le nom du modèle est juste un paramètre pour l'implémentation du tokenizer.
        return new OpenAiTokenizer("gpt-4o");
    }


    // ---------------- Embedding Model ----------------
    @Bean
    EmbeddingModel embeddingModel(@Value("${GEMINI_API_KEY}") String apiKey) {
        return GoogleAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .modelName("text-embedding-004")
                .build();
    }

    // ---------------- Tokenizer LangChain4j ----------------

    // ---------------- Chat Memory Provider ----------------
    @Bean
    ChatMemoryProvider chatMemoryProvider(Tokenizer tokenizer) {
        return chatId -> MessageWindowChatMemory.withMaxMessages(10);
    }

    // ---------------- Embedding Store ----------------
    @Bean
    EmbeddingStore<TextSegment> embeddingStore(EmbeddingModel embeddingModel) {
        // Stockage temporaire en mémoire
        return new InMemoryEmbeddingStore<>();

        /*
        // Exemple pour utiliser PgVector (base PostgreSQL avec pgvector)
        return PgVectorEmbeddingStore.builder()
                .host("localhost")
                .port(5432)
                .database("agenticRagDb")
                .user("admin")
                .password("1234")
                .table("data_vs_v2")
                .dimension(embeddingModel.dimension())
                .dropTableFirst(true)
                .build();
        */
    }

    // ---------------- Load Documents into Vector Store ----------------
    @Bean
    ApplicationRunner loadDocumentToVectorStore(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            Tokenizer tokenizer,
            @Value("classpath:/regulations/codetravail/*.pdf") Resource[] codeTravailPdfs,

            @Value("classpath:/regulations/loi-09-08/Loi-09-08.pdf") Resource loi0908
    ) {
        return args -> {

            var parser = new ApachePdfBoxDocumentParser();

            List<Document> allDocuments = new ArrayList<>();

            // Parser les 2 PDF
            for (Resource pdf : codeTravailPdfs) {
                System.out.println("Parsing: " + pdf.getFilename());
                allDocuments.add(parser.parse(pdf.getInputStream()));
            }
            allDocuments.add(parser.parse(loi0908.getInputStream()));

            var ingestor = EmbeddingStoreIngestor.builder()
                    .documentSplitter(DocumentSplitters.recursive(1000, 200, tokenizer))
                    .embeddingModel(embeddingModel)
                    .embeddingStore(embeddingStore)
                    .build();

            for (Document doc : allDocuments) {
                ingestor.ingest(doc);
            }

            System.out.println("Ingestion faite mzyan");
        };
    }


    // ---------------- Content Retriever de La bd vectorielle ----------------
    @Bean
    ContentRetriever contentRetriever(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore
    ) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .maxResults(100)  // ou un nombre supérieur au nombre total de chunks// les deux chunks les plus proches
                .minScore(0.1)   // ignore les chunks < 0.6
                .build();
    }
}
