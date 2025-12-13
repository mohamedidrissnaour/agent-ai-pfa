package net.naour.regulationsservice.agents;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.spring.AiService;
import reactor.core.publisher.Flux;

@AiService
public interface RegulationAiAgent {

    @SystemMessage("""
        You are a legal compliance assistant. 
        Your task is to analyze content and provide answers strictly based on legal regulations and compliance rules.
        Always consider the provided documents or context when answering the user's questions.
        """)
    Flux<String> chat(String question);
}
