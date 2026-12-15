package com.tontinepro.tontinepro_backend.api.session.dto;

import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RapportTourResponse(

        UUID sessionId,
        int sessionNumero,
        String tontineNom,

        LocalDate dateTour,
        int mois,
        int annee,

        // Bénéficiaire
        UUID beneficiaireId,
        String beneficiaireNom,
        String beneficiaireMatricule,

        // Tableau membres TONTINE
        List<LigneRapport> lignes,

        // Totaux
        BigDecimal totalCotisations,
        BigDecimal totalFond,
        BigDecimal totalRepas,
        BigDecimal totalSanctions,        // Σ sanctions restant à payer
        BigDecimal totalSanctionsPayees,  // Σ règlements de sanctions encaissés pour cette séance
        BigDecimal totalCash,
        BigDecimal totalMobileMoney,

        // Bilan bénéficiaire
        BigDecimal potBrut,              // Σcotisations + Σrepas
        BigDecimal fondBeneficiaire,     // fond d'aide versé par le bénéficiaire ce tour (déduit du pot)
        BigDecimal cagnotteBeneficiaire, // potBrut - fondBeneficiaire

        // Contributeurs Aide Sociale (section bas de rapport)
        List<ContributeurAideSociale> contributeursSolidaires,

        // Tontine à lot : une ligne par co-bénéficiaire du tour (vide en mode classique)
        List<PartLotRapport> partsLot,

        // Caisse du jour : fond global avant, entrées, sorties, fond global après (null si inconnue)
        JournalCaisseResponse.CaisseSeance caisse

) {
    /** Part d'un co-bénéficiaire d'un tour à lot ; retenue et versé à null tant que non versée. */
    public record PartLotRapport(
            UUID membreId,
            String nomPrenom,
            BigDecimal montantMensuel,
            BigDecimal partCagnotte,
            boolean verse,
            BigDecimal montantRetenue,
            BigDecimal montantVerse
    ) {}

    public record LigneRapport(
            UUID membreId,
            String nomPrenom,
            String matricule,
            BigDecimal cotisation,
            BigDecimal fond,
            BigDecimal repas,
            BigDecimal sanctions,         // restant à payer
            BigDecimal sanctionsPayees,   // réglées pour cette séance
            boolean paye,
            Cotisation.MoyenPaiement moyenPaiement,
            BigDecimal montantCash,
            BigDecimal montantMobileMoney
    ) {}

    public record ContributeurAideSociale(
            UUID membreId,
            String nomPrenom,
            String matricule,
            Membre.ModePaiementAide modePaiement,
            BigDecimal montantFond,
            boolean paye
    ) {}
}
