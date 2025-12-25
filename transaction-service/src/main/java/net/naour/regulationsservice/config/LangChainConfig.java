package net.naour.regulationsservice.config;

import dev.langchain4j.model.chat.ChatLanguageModel;

import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LangChainConfig {

    @Bean
    public ChatLanguageModel chatLanguageModel(@Value("${OPEN_AI_API_KEY}") String apiKey) {
        return OpenAiChatModel.builder()
                .apiKey(apiKey) // ou utiliser @Value("${GEMINI_AI_API_KEY}")
                .modelName("gpt-4.1")
                .build();
    }

    @Bean
    public StreamingChatLanguageModel streamingChatLanguageModel(@Value("${OPEN_AI_API_KEY}") String apiKey) {
        return OpenAiStreamingChatModel.builder()
                .apiKey(apiKey)
                .modelName("gpt-4.1")
                .build();
    }
}
