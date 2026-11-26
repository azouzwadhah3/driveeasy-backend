package com.driveeasy.client.dto;

import com.driveeasy.client.model.CategorieClient;

/**
 * DTO retournant le résultat du contrôle d'éligibilité d'un client.
 */
public record EligibiliteResponse(
        Long clientId,
        boolean eligible,
        int age,
        boolean permisValide,
        CategorieClient categorieClient,
        String raison
) {
}
