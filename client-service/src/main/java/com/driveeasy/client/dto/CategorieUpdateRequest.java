package com.driveeasy.client.dto;

import com.driveeasy.client.model.CategorieClient;

/**
 * DTO pour mettre à jour la catégorie de fidélité d'un client.
 */
public record CategorieUpdateRequest(
        CategorieClient categorieClient,
        Integer nbLocationsTerminees
) {
}
