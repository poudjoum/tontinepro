package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Champs rédigés d'un compte rendu, communs à la création et à la modification. */
public record CompteRenduContenu(
        @NotNull LocalDate dateSeance,
        @Size(max = 200) String lieu,
        @Min(0) Integer nombrePresents,
        @Size(max = 20000) String deroulement,
        @Size(max = 20000) String decisions,
        @Size(max = 20000) String divers
) {}
