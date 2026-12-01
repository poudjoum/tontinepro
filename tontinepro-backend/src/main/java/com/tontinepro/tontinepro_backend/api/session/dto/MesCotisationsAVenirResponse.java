package com.tontinepro.tontinepro_backend.api.session.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Ce que le membre doit cotiser à chacun des bénéficiaires qui passent après lui :
 * à chaque tour, il rend au bénéficiaire le montant que celui-ci lui a versé lors de son propre tour.
 *
 * @param applicable  faux si la règle ne s'applique pas (tontine à lot, aucune session)
 * @param aBeneficie  vrai une fois le tour du membre passé ; sinon {@code echeances} est vide
 * @param totalRestant somme des échéances pas encore payées
 */
public record MesCotisationsAVenirResponse(
        UUID sessionId,
        Integer sessionNumero,
        String tontineNom,
        boolean applicable,
        boolean aBeneficie,
        LocalDate dateMonTour,
        BigDecimal totalRestant,
        List<Echeance> echeances
) {
    /**
     * @param montant montant à cotiser, égal à ce que le bénéficiaire a versé au tour du membre (0 s'il n'a rien versé)
     * @param payee   le membre a déjà réglé sa cotisation du mois de ce tour
     */
    public record Echeance(
            UUID ordreBeneficiaireId,
            LocalDate dateTour,
            UUID beneficiaireId,
            String beneficiaire,
            BigDecimal montant,
            boolean payee
    ) {}

    public static MesCotisationsAVenirResponse nonApplicable(String tontineNom) {
        return new MesCotisationsAVenirResponse(null, null, tontineNom, false, false, null,
                BigDecimal.ZERO, List.of());
    }
}
