package net.naour.regulationsservice.dto;




public record ContractAnalysisResult(
        double globalScore,
        String decision,
        String reportText
) {}