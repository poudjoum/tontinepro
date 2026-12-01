package com.tontinepro.tontinepro_backend.api.compterendu.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * @param versionAttendue version sur laquelle l'auteur a travaillé : si quelqu'un a
 *                        enregistré entre-temps, la modification est refusée (409)
 *                        au lieu d'écraser son travail.
 */
public record ModifierCompteRenduRequest(@NotNull Integer versionAttendue, @NotNull @Valid CompteRenduContenu contenu) {}
