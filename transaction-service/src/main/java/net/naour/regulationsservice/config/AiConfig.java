package net.naour.regulationsservice.config;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.Tokenizer;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiTokenizer;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Configuration
public class AiConfig {

    // ---------------- Tokenizer ----------------
    @Bean
    Tokenizer tokenizer() {
        // Utilise la librairie OpenAiTokenizer (TikToken)
        // Le paramètre "gpt-4o" indique le modèle pour lequel le tokenizer est optimisé
        return new OpenAiTokenizer("gpt-4o");
    }

    // ---------------- Embedding Model ----------------
    @Bean
    EmbeddingModel embeddingModel(@Value("${GEMINI_API_KEY}") String apiKey) {
        // Crée un modèle d'embedding Google AI
        return GoogleAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .modelName("text-embedding-004")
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
                .maxResults(100)  // nombre maximal de résultats à retourner
                .minScore(0.1)    // ignore les chunks avec un score trop faible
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
}
