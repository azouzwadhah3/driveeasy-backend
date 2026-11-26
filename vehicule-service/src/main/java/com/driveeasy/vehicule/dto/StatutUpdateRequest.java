package com.driveeasy.vehicule.dto;

import com.driveeasy.vehicule.model.StatutVehicule;
import jakarta.validation.constraints.NotNull;

/**
 * DTO pour la mise à jour du statut d'un véhicule.
 */
public record StatutUpdateRequest(
        @NotNull(message = "Le statut est obligatoire")
        StatutVehicule statut,
        Integer kilometrage
) {
}
