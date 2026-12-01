package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeance;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Compte rendu courant. {@code sessionId}/{@code ordreBeneficiaireId} pointent vers le
 * rapport de tour chiffré du même jour quand un tour a eu lieu à cette date.
 */
public record CompteRenduResponse(UUID id, UUID tontineId, LocalDate dateSeance, String lieu,
                                  Integer nombrePresents, String deroulement, String decisions, String divers,
                                  int version, OffsetDateTime creeLe, OffsetDateTime modifieLe, String modifiePar,
                                  UUID sessionId, UUID ordreBeneficiaireId) {

    public static CompteRenduResponse from(CompteRenduSeance cr, UUID sessionId, UUID ordreBeneficiaireId) {
        return new CompteRenduResponse(cr.getId(), cr.getTontine().getId(), cr.getDateSeance(), cr.getLieu(),
                cr.getNombrePresents(), cr.getDeroulement(), cr.getDecisions(), cr.getDivers(),
                cr.getVersion(), cr.getCreatedAt(),
                cr.getUpdatedAt() != null ? cr.getUpdatedAt() : cr.getCreatedAt(),
                cr.getModifieParNom(), sessionId, ordreBeneficiaireId);
    }
}
