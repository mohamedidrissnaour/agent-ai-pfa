package net.naour.regulationsservice.web;

import net.naour.regulationsservice.agents.RegulationAiAgent;
import net.naour.regulationsservice.agents.RegulationAnalyzerAgent;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;


@RestController
@CrossOrigin("*")
public class AiAssistantController {

    private RegulationAiAgent regulationAiAgent;
    private RegulationAnalyzerAgent regulationAnalyzerAgent;

    public AiAssistantController(RegulationAiAgent regulationAiAgent) {
        this.regulationAiAgent = regulationAiAgent;
    }

    @GetMapping("/askAgent")
    public Flux<String> chat(@RequestParam(defaultValue = "Bonjour") String question){
        return regulationAiAgent.chat(question);
    }

    //@GetMapping("/analyze")
  //  public Flux<String> analyze(@RequestParam(defaultValue = "Bonjour") String query){
   //     return regulationAnalyzerAgent.analyzeContent(query);
   // }
}
