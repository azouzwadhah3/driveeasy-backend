package com.driveeasy.location.dto;

import com.driveeasy.location.model.StatutLocation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO enrichi agrégeant les détails du client et du véhicule.
 */
public record LocationDetailResponse(
        Long id,
        Long clientId,
        Long vehiculeId,
        LocalDate dateDebut,
        LocalDate dateFinPrevue,
        LocalDate dateRetourEffectif,
        int kmDepart,
        Integer kmRetour,
        BigDecimal prixJournalierApplique,
        BigDecimal montantTotal,
        BigDecimal penalite,
        StatutLocation statut,
        LocalDateTime dateCreation,
        Map<String, Object> client,
        Map<String, Object> vehicule
) {
}
