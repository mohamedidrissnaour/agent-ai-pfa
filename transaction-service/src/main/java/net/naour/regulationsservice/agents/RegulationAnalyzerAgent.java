package net.naour.regulationsservice.agents;

import dev.langchain4j.service.SystemMessage;
import reactor.core.publisher.Flux;


public interface RegulationAnalyzerAgent {

    @SystemMessage("""
        You are a legal compliance assistant. 
        Your task is to analyze the provided content or documents and:
        1. Identify any violations of legal regulations or breaches against juridical rules.
        2. Clearly explain each violation found.
        3. Provide actionable recommendations to ensure compliance.
        
        Always base your answers strictly on the provided context or documents, and do not invent legal rules.
        """)
    Flux<String> analyzeContent(String content);
}
