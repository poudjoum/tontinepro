package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeance;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Ligne de l'archive des comptes rendus. */
public record CompteRenduResume(UUID id, LocalDate dateSeance, String lieu, Integer nombrePresents,
                                int version, OffsetDateTime modifieLe, String modifiePar) {

    public static CompteRenduResume from(CompteRenduSeance cr) {
        return new CompteRenduResume(cr.getId(), cr.getDateSeance(), cr.getLieu(), cr.getNombrePresents(),
                cr.getVersion(), cr.getUpdatedAt() != null ? cr.getUpdatedAt() : cr.getCreatedAt(),
                cr.getModifieParNom());
    }
}
