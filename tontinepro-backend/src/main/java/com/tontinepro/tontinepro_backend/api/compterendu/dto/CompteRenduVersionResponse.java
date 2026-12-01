package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceVersion;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record CompteRenduVersionResponse(int version, LocalDate dateSeance, String lieu, Integer nombrePresents,
                                         String deroulement, String decisions, String divers,
                                         OffsetDateTime modifieLe, String modifiePar) {

    public static CompteRenduVersionResponse from(CompteRenduSeanceVersion v) {
        return new CompteRenduVersionResponse(v.getVersion(), v.getDateSeance(), v.getLieu(), v.getNombrePresents(),
                v.getDeroulement(), v.getDecisions(), v.getDivers(), v.getModifieLe(), v.getModifieParNom());
    }
}
