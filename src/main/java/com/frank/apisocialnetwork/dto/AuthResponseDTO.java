package com.frank.apisocialnetwork.dto;

public record AuthResponseDTO(
        String accessToken,
        UserSummaryDTO currentUser
) {}


