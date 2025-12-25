package net.naour.regulationsservice.dto;

public record ContractAnalysisResponse(
        double similarityScore,
        String decision,
        String reportId,
        String status,   // "CONTRACT" ou "NOT_CONTRACT"
        String message   // message explicatif pour NOT_CONTRACT
) {}
