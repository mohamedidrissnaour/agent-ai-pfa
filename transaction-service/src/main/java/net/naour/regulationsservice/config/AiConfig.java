package net.naour.regulationsservice.config;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.Tokenizer;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiTokenizer;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.*;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import net.naour.regulationsservice.agents.RegulationAnalyzerAgent;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.image.Image;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.output.Response;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Configuration
public class AiConfig {

    @Bean
    RegulationAnalyzerAgent regulationAnalyzerAgent(
            StreamingChatLanguageModel streamingChatLanguageModel,
            ContentRetriever contentRetriever
    ) {
        return AiServices.builder(RegulationAnalyzerAgent.class)
                .streamingChatLanguageModel(streamingChatLanguageModel)
                // tu peux garder le retriever si tu veux aussi qu’il utilise la base RAG
                .contentRetriever(contentRetriever)
                .build();
    }



    // ---------------- Tokenizer ----------------
    @Bean
    Tokenizer tokenizer() {
        // Utilise la librairie OpenAiTokenizer (TikToken)
        // Le paramètre "gpt-4o" indique le modèle pour lequel le tokenizer est optimisé
        return new OpenAiTokenizer("gpt-4.1");
    }

    // ---------------- Embedding Model ----------------
    @Bean
    EmbeddingModel embeddingModel(@Value("${OPEN_AI_API_KEY}") String apiKey) {
        // Crée un modèle d'embedding Google AI
        return OpenAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .modelName("text-embedding-3-small")
                .build();
    }

    // ---------------- Chat Memory Provider ----------------
    @Bean
    ChatMemoryProvider chatMemoryProvider(Tokenizer tokenizer) {
        // Fournit une mémoire conversationnelle limitée à 10 messages
        return chatId -> MessageWindowChatMemory.withMaxMessages(10);
    }

    // ---------------- Embedding Store ----------------
    @Bean
    EmbeddingStore<TextSegment> embeddingStore(EmbeddingModel embeddingModel) {
        // Exemple de stockage vectoriel sur PostgreSQL avec pgvector
        return PgVectorEmbeddingStore.builder()
                .host("localhost")
                .port(5432)
                .database("agenticRagDb")
                .user("admin")
                .password("1234")
                .table("data_vs_v3")
                .dimension(embeddingModel.dimension())
                .dropTableFirst(true) // Supprime la table si elle existe déjà
                .build();
    }

    // ---------------- Content Retriever ----------------
    @Bean
    ContentRetriever contentRetriever(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore
    ) {
        // Crée un récupérateur de contenu basé sur le vector store
        return EmbeddingStoreContentRetriever.builder()
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
               // .maxResults(100)  // nombre maximal de résultats à retourner
                //.minScore(0.1)    // ignore les chunks avec un score trop faible
                .maxResults(20)      // au lieu de 100 : beaucoup moins de tokens envoyés au LLM
                .minScore(0.3)
                .build();
    }

    // ---------------- Load Documents into Vector Store ----------------
    @Bean
    ApplicationRunner loadDocumentToVectorStore(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            Tokenizer tokenizer,
            @Value("classpath:/regulations/codetravail/*.pdf") Resource[] codeTravailPdfs,
            @Value("classpath:/regulations/loi-09-08/Loi-09-08.pdf") Resource loi0908,
            ChatLanguageModel chatLanguageModel
    ) {
        return args -> {

            // Crée l’ingestor pour alimenter le vector store
            var ingestor = EmbeddingStoreIngestor.builder()
                    .documentSplitter(DocumentSplitters.recursive(1000, 200, tokenizer)) // découpe en chunks de 1000 tokens
                    .embeddingModel(embeddingModel)
                    .embeddingStore(embeddingStore)
                    .build();

            // Parcourir tous les PDF du Code du Travail
            for (Resource pdf : codeTravailPdfs) {
                System.out.println("Parsing: " + pdf.getFilename());
                loadDataIntoVectorStore(pdf, tokenizer, chatLanguageModel, ingestor);
            }

            // Parser le PDF de la loi 09-08
            loadDataIntoVectorStore(loi0908, tokenizer, chatLanguageModel, ingestor);

            System.out.println("Ingestion terminée !");
        };
    }

    // ---------------- Méthode pour charger et ingérer le PDF ----------------
    public void loadDataIntoVectorStore(Resource pdfResource,
                                        Tokenizer tokenizer,
                                        ChatLanguageModel chatLanguageModel,
                                        EmbeddingStoreIngestor embeddingStoreIngestor
    ) throws IOException {

        // Charger le PDF depuis le fichier
        PDDocument document = PDDocument.load(pdfResource.getFile());

        // Récupérer toutes les pages du PDF
        PDPageTree pdPages = document.getPages();

        // Initialiser l'outil pour extraire le texte des pages
        PDFTextStripper pdfTextStripper = new PDFTextStripper();

        int pageNumber = 0; // Numéro de la page
        List<Document> imagesDocuments = new ArrayList<>(); // Stocke les documents d'images

        // Boucle sur chaque page du PDF
        for (PDPage pdPage : pdPages) {
            pageNumber++;
            pdfTextStripper.setStartPage(pageNumber);
            pdfTextStripper.setEndPage(pageNumber);

            // Extraire le texte de la page
            String pageText = pdfTextStripper.getText(document);

            // Liste pour stocker les chemins des images de la page
            List<String> mediaPaths = new ArrayList<>();

            PDResources resources = pdPage.getResources();

            // Parcourir toutes les images de la page
            for (var name : resources.getXObjectNames()) {
                PDXObject xObject = resources.getXObject(name);
                if (xObject instanceof PDImageXObject image) {

                    // Convertir l'image PDF en BufferedImage
                    BufferedImage bufferedImage = image.getImage();

                    // Définir le chemin pour sauvegarder l'image
                    String imagePath = "images/page_" + pageNumber + "_" + name + ".png";

                    // Sauvegarder l'image sur le disque
                    ImageIO.write(bufferedImage, "png", new FileOutputStream(imagePath));

                    // Convertir l'image en tableau de bytes pour encodage Base64
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    ImageIO.write(bufferedImage, "png", baos);
                    String base64 = Base64.getEncoder().encodeToString(baos.toByteArray());

                    // Créer un objet Image pour l'IA
                    Image img = Image.builder()
                            .base64Data(base64)
                            .mimeType("image/png")
                            .build();

                    // Créer le contenu image pour l'envoi à l'IA
                    ImageContent imageContent = ImageContent.from(img);

                    // Ajouter le chemin de l'image dans les médias de la page
                    mediaPaths.add(imagePath);

                    // Préparer le message pour l'IA afin de décrire l'image
                    UserMessage userMessage = UserMessage.from(
                            TextContent.from("Give me a description of the provided image"),
                            imageContent
                    );

                    // Appeler le modèle IA pour générer une description
                    Response<AiMessage> response = chatLanguageModel.generate(userMessage);
                    String imageDescription = response.content().text();

                    // Afficher la description de l'image
                    System.out.println(imageDescription);

                    // Ajouter la description de l'image au texte de la page
                    pageText += "\nIMAGE: " + imagePath + "\nDescription: " + imageDescription;

                    // Créer des métadonnées pour ce document image
                    Metadata metadata = new Metadata();
                    metadata.put("Page", pageNumber);
                    metadata.put("media", imagePath);

                    // Ajouter le document image à la liste
                    imagesDocuments.add(new Document(imageDescription, metadata));
                }
            }

            // Créer les métadonnées pour le document complet de la page (texte + images)
            Metadata pageMetadata = new Metadata();
            pageMetadata.add("Page", pageNumber);
            pageMetadata.add("media", mediaPaths);

            // Créer le document pour toute la page
            Document pageDoc = new Document(pageText, pageMetadata);

            // Ingest le document complet dans le Vector Store
            embeddingStoreIngestor.ingest(pageDoc);
        }
    }

    @Bean
    AdvancedRagService advancedRagService(EmbeddingStore<TextSegment> embeddingStore,
                                          EmbeddingModel embeddingModel,
                                          ChatLanguageModel chatLanguageModel) {
        return new AdvancedRagService(embeddingStore, embeddingModel, chatLanguageModel);
    }

    /**
     * Service interne pour faire :
     * - expansion de requête
     * - multi-search sur le vector store
     * - reranking des chunks par LLM (score 0..10)
     */
    public static class AdvancedRagService {

        private final EmbeddingStore<TextSegment> embeddingStore;
        private final EmbeddingModel embeddingModel;
        private final ChatLanguageModel chatLanguageModel;

        // proches de ton code Python : k=5 et top_k=5
        private final int perQueryK = 5;
        private final int topK = 5;

        public AdvancedRagService(EmbeddingStore<TextSegment> embeddingStore,
                                  EmbeddingModel embeddingModel,
                                  ChatLanguageModel chatLanguageModel) {
            this.embeddingStore = embeddingStore;
            this.embeddingModel = embeddingModel;
            this.chatLanguageModel = chatLanguageModel;
        }

        public String answerWithAdvancedRag(String question) {

            // 1) Query expansion
            List<String> expandedQueries = expandQuery(question, 3);

            // 2) Multi-search
            List<TextSegment> allSegments = new ArrayList<>();
            for (String q : expandedQueries) {
                Embedding queryEmbedding = embeddingModel.embed(q).content();

                EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                        .queryEmbedding(queryEmbedding)
                        .maxResults(perQueryK)
                        .minScore(0.1)
                        .build();

                EmbeddingSearchResult<TextSegment> result = embeddingStore.search(request);
                for (EmbeddingMatch<TextSegment> match : result.matches()) {
                    allSegments.add(match.embedded());
                }
            }

            // 3) Reranking via LLM
            List<TextSegment> selectedSegments = rerankSegments(question, allSegments, topK);

            // 4) Contexte + prompt anti-hallucination
            String context = selectedSegments.stream()
                    .map(TextSegment::text)
                    .collect(Collectors.joining("\n\n"));

            String prompt = """
                    You must answer ONLY using the context below.
                    If the answer is not in the context, say exactly:
                    "I don't know based on the provided document."
                    
                    Context:
                    %s
                    
                    Question:
                    %s
                    """.formatted(context, question);

            Response<AiMessage> response = chatLanguageModel.generate(UserMessage.from(prompt));
            return response.content().text();
        }

        // ----------------- QUERY EXPANSION (portage Python) -----------------

        private List<String> expandQuery(String query, int n) {
            String prompt = """
                    You are a query expansion assistant.
                    
                    Task:
                    Generate %d alternative user questions that mean the SAME thing as the original,
                    but phrased differently and possibly more specific.
                    
                    Rules:
                    - Output ONLY the questions, one per line.
                    - Do NOT add numbering or bullet points.
                    - Do NOT add explanations.
                    
                    Original question:
                    %s
                    """.formatted(n, query);

            Response<AiMessage> response = chatLanguageModel.generate(UserMessage.from(prompt));
            String raw = response.content().text();

            List<String> lines = Arrays.stream(raw.split("\\R"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());

            Pattern prefixPattern = Pattern.compile("^\\s*[-*\\d\\.\\):]+\\s*");

            List<String> cleaned = lines.stream()
                    .map(l -> prefixPattern.matcher(l).replaceFirst("").trim())
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());

            List<String> expanded = new ArrayList<>();
            expanded.add(query);
            expanded.addAll(cleaned.stream().limit(n).toList());

            Set<String> seen = new HashSet<>();
            List<String> uniq = new ArrayList<>();
            for (String q : expanded) {
                String norm = normalize(q);
                if (!seen.contains(norm)) {
                    seen.add(norm);
                    uniq.add(q);
                }
            }

            return uniq;
        }

        // ----------------- RERANKING (portage Python) -----------------

        private List<TextSegment> rerankSegments(String question,
                                                 List<TextSegment> segments,
                                                 int topK) {
            if (segments == null || segments.isEmpty()) {
                return Collections.emptyList();
            }

            List<TextSegment> deduped = dedupeSegments(segments);

            List<ScoredSegment> scored = new ArrayList<>();
            Pattern numberPattern = Pattern.compile("(\\d+(?:\\.\\d+)?)");

            for (TextSegment segment : deduped) {
                String chunk = segment.text();
                if (chunk.length() > 1800) {
                    chunk = chunk.substring(0, 1800);
                }

                String prompt = """
                        You are a strict relevance grader.
                        
                        Given:
                        - User question
                        - A document chunk
                        
                        Return ONLY a single number from 0 to 10 (can be decimal),
                        where 0 = irrelevant, 10 = directly answers the question with concrete info.
                        
                        Question:
                        %s
                        
                        Chunk:
                        \"%s\"
                        
                        Score:
                        """.formatted(question, chunk);

                Response<AiMessage> response = chatLanguageModel.generate(UserMessage.from(prompt));
                String raw = response.content().text().trim();

                double score = 0.0;
                Matcher m = numberPattern.matcher(raw);
                if (m.find()) {
                    try {
                        score = Double.parseDouble(m.group(1));
                    } catch (NumberFormatException ignored) {
                        score = 0.0;
                    }
                }

                score = Math.max(0.0, Math.min(10.0, score));
                scored.add(new ScoredSegment(score, segment));
            }

            return scored.stream()
                    .sorted(Comparator.comparingDouble(ScoredSegment::score).reversed())
                    .limit(topK)
                    .map(ScoredSegment::segment)
                    .collect(Collectors.toList());
        }

        // ----------------- HELPERS -----------------

        private String normalize(String s) {
            if (s == null) return "";
            return s.trim().toLowerCase().replaceAll("\\s+", " ");
        }

        private List<TextSegment> dedupeSegments(List<TextSegment> segments) {
            List<TextSegment> unique = new ArrayList<>();
            Set<String> seen = new HashSet<>();

            for (TextSegment segment : segments) {
                String text = normalize(segment.text());
                Object page = segment.metadata() != null ? segment.metadata().get("Page") : null;
                String key = text + "||page=" + page;

                if (!seen.contains(key)) {
                    seen.add(key);
                    unique.add(segment);
                }
            }
            return unique;
        }

        private static class ScoredSegment {
            private final double score;
            private final TextSegment segment;

            private ScoredSegment(double score, TextSegment segment) {
                this.score = score;
                this.segment = segment;
            }

            public double score() {
                return score;
            }

            public TextSegment segment() {
                return segment;
            }
        }
    }
}
