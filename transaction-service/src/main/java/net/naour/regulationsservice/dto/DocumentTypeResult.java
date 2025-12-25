package net.naour.regulationsservice.dto;

public record DocumentTypeResult(
        boolean isContract,
        String reason
) {}
