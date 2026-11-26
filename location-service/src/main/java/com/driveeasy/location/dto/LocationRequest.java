package com.driveeasy.location.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * DTO pour la création ou la simulation d'une location.
 */
public record LocationRequest(
        @NotNull(message = "L'identifiant client est obligatoire")
        Long clientId,

        @NotNull(message = "L'identifiant véhicule est obligatoire")
        Long vehiculeId,

        @NotNull(message = "La date de début est obligatoire")
        LocalDate dateDebut,

        @NotNull(message = "La date de fin prévue est obligatoire")
        LocalDate dateFinPrevue
) {
}
