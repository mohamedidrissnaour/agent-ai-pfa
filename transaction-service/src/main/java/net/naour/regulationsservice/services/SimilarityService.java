package net.naour.regulationsservice.services;

import org.springframework.stereotype.Service;

@Service
public class SimilarityService {
    public double cosineSimilarity(float[] v1, float[] v2) {
        double dot = 0.0;
        double normV1 = 0.0;
        double normV2 = 0.0;

        for (int i = 0; i < v1.length; i++) {
            dot += v1[i] * v2[i];
            normV1 += Math.pow(v1[i], 2);
            normV2 += Math.pow(v2[i], 2);
        }

        return dot / (Math.sqrt(normV1) * Math.sqrt(normV2));
    }

    /** score sur 0–100 */
    public double similarityScore(float[] v1, float[] v2) {
        double cos = cosineSimilarity(v1, v2);
        double score = cos * 100.0;
        // optionnel : arrondir à 2 décimales
        return Math.round(score * 100.0) / 100.0;
    }

    /** Interprétation */
    public String interpret(double score) {
        if (score >= 80) {
            return "Correspondance forte, clause alignée";
        } else if (score >= 60) {
            return "Correspondance partielle / formulation floue";
        } else {
            return "Faible correspondance / clause absente";
        }
    }
}
