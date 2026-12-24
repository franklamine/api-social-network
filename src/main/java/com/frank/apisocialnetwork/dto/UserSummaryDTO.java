package com.frank.apisocialnetwork.dto;

public record UserSummaryDTO(
        Integer id,
        String nom,
        String prenom,
        String email,
        String photoProfil
        ) {
}
