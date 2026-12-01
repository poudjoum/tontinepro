package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreerCompteRenduRequest(@NotNull UUID tontineId, @NotNull @Valid CompteRenduContenu contenu) {}
