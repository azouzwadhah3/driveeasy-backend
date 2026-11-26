package com.driveeasy.location.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * DTO pour l'enregistrement du retour d'un véhicule.
 */
public record RetourRequest(
        @NotNull(message = "Le kilométrage de retour est obligatoire")
        @Min(value = 0, message = "Le kilométrage ne peut pas être négatif")
        Integer kmRetour,

        LocalDate dateRetourEffectif
) {
}
