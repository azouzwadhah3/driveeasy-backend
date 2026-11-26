package com.driveeasy.location.dto;

import java.math.BigDecimal;

/**
 * DTO retournant la simulation de tarification d'une location.
 */
public record SimulationResponse(
        long nbJours,
        BigDecimal prixJournalier,
        String categorieClient,
        BigDecimal coefficientCategorie,
        BigDecimal remisePourcent,
        BigDecimal montantBrut,
        BigDecimal montantRemise,
        BigDecimal montantTotal,
        boolean eligible,
        String message
) {
}
