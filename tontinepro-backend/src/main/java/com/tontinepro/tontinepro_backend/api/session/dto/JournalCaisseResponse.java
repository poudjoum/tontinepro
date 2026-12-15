package com.tontinepro.tontinepro_backend.api.session.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Évolution du fond de caisse global d'une session, séance par séance.
 * Point de départ : le solde reporté déclaré à l'ouverture (fond global, y
 * compris les arriérés encore dus). Le net en caisse retire les arriérés
 * restant dus à la date de la séance.
 */
public record JournalCaisseResponse(
        BigDecimal soldeReporte,
        List<CaisseSeance> seances,
        CaisseSeance depuisDerniereSeance,   // mouvements après la dernière séance (null si aucun)
        BigDecimal fondCaisseGlobal,         // fond global à ce jour (ou à la clôture)
        BigDecimal arrieresRestants,
        BigDecimal netEnCaisse
) {
    public record CaisseSeance(
            LocalDate date,
            BigDecimal fondAvant,
            // Entrées
            BigDecimal fondCollecte,          // part fonds d'aide des cotisations payées
            BigDecimal sanctionsPayees,       // règlements de sanctions encaissés
            BigDecimal contributionsAides,    // contributions des membres aux aides
            BigDecimal remboursementsPrets,   // échéances de prêts payées
            BigDecimal totalEntrees,
            // Sorties
            BigDecimal aidesVersees,
            BigDecimal pretsDecaisses,
            BigDecimal totalSorties,
            BigDecimal fondApres,
            BigDecimal arrieresRestants,
            BigDecimal netEnCaisse
    ) {}
}
