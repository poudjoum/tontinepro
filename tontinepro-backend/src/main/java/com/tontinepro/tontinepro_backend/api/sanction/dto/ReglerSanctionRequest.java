package com.tontinepro.tontinepro_backend.api.sanction.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Règlement partiel ou total d'une sanction ; sans date, il est daté d'aujourd'hui. */
public record ReglerSanctionRequest(
        @NotNull @Positive BigDecimal montant,
        LocalDate dateReglement
) {}
