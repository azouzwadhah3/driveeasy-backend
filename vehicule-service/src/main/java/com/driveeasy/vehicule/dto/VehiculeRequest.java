package com.driveeasy.vehicule.dto;

import com.driveeasy.vehicule.model.Boite;
import com.driveeasy.vehicule.model.Carburant;
import com.driveeasy.vehicule.model.CategorieVehicule;
import com.driveeasy.vehicule.model.StatutVehicule;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * DTO utilisé pour la création et la mise à jour d'un véhicule.
 */
public record VehiculeRequest(
        @NotBlank(message = "L'immatriculation est obligatoire")
        String immatriculation,

        @NotBlank(message = "La marque est obligatoire")
        String marque,

        @NotBlank(message = "Le modèle est obligatoire")
        String modele,

        @NotNull(message = "La catégorie est obligatoire")
        CategorieVehicule categorie,

        @Min(value = 1990, message = "L'année doit être supérieure ou égale à 1990")
        int annee,

        @NotBlank(message = "La couleur est obligatoire")
        String couleur,

        @NotNull(message = "Le type de carburant est obligatoire")
        Carburant carburant,

        @NotNull(message = "Le type de boîte est obligatoire")
        Boite boite,

        @Min(value = 2, message = "Le nombre de places doit être au moins 2")
        int nbPlaces,

        @Min(value = 0, message = "Le kilométrage ne peut pas être négatif")
        int kilometrage,

        @NotNull(message = "Le prix journalier est obligatoire")
        @DecimalMin(value = "0.01", message = "Le prix journalier doit être strictement positif")
        BigDecimal prixJournalier,

        StatutVehicule statut,

        String imageUrl
) {
}
