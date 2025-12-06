package net.youssfi.transactionservice.config;

import dev.langchain4j.model.chat.ChatLanguageModel;

import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiStreamingChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LangChainConfig {

    @Bean
    public ChatLanguageModel chatLanguageModel() {
        return GoogleAiGeminiChatModel.builder()
                .apiKey("AIzaSyAVMyWRq7bqGhb0q3ap7kEBsuRr1Lg2fmE") // ou utiliser @Value("${GEMINI_AI_API_KEY}")
                .modelName("gemini-2.5-flash")
                .build();
    }

    @Bean
    public StreamingChatLanguageModel streamingChatLanguageModel() {
        return GoogleAiGeminiStreamingChatModel.builder()
                .apiKey("AIzaSyAVMyWRq7bqGhb0q3ap7kEBsuRr1Lg2fmE")
                .modelName("gemini-2.5-flash")
                .build();
    }
}
