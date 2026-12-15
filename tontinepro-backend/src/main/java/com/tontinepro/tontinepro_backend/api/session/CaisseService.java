package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.session.dto.JournalCaisseResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.JournalCaisseResponse.CaisseSeance;
import com.tontinepro.tontinepro_backend.domain.aide.ArriereMembre;
import com.tontinepro.tontinepro_backend.domain.aide.ArriereMembreRepository;
import com.tontinepro.tontinepro_backend.domain.aide.ContributionFondsAide;
import com.tontinepro.tontinepro_backend.domain.aide.ContributionFondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.FondsAide;
import com.tontinepro.tontinepro_backend.domain.aide.FondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.MouvementFondsAide;
import com.tontinepro.tontinepro_backend.domain.aide.MouvementFondsAideRepository;
import com.tontinepro.tontinepro_backend.domain.aide.ReglementArriere;
import com.tontinepro.tontinepro_backend.domain.aide.ReglementArriereRepository;
import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.cotisation.CotisationRepository;
import com.tontinepro.tontinepro_backend.domain.pret.EcheancePret;
import com.tontinepro.tontinepro_backend.domain.pret.EcheancePretRepository;
import com.tontinepro.tontinepro_backend.domain.pret.Pret;
import com.tontinepro.tontinepro_backend.domain.pret.PretRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fond de caisse global d'une session, séance par séance.
 *
 * <p>Chaque mouvement d'argent daté est rattaché à la séance qui le suit (ou
 * a lieu le même jour) : il entre dans la caisse de cette séance. Le départ
 * est le solde reporté déclaré à l'ouverture de la session.
 * <ul>
 *   <li>Entrées : part fonds d'aide des cotisations payées (rattachée à la
 *       séance du mois de la cotisation), règlements de sanctions,
 *       contributions des membres aux aides, remboursements de prêts.</li>
 *   <li>Sorties : aides versées, prêts décaissés.</li>
 * </ul>
 * La part tontine et le repas vont au bénéficiaire : ils ne restent pas en caisse.
 *
 * <p>Les arriérés (fonds dû par un membre avant l'application) font partie du
 * fond global déclaré mais ne sont pas en caisse : le net en caisse les retire,
 * et leur règlement fait remonter le net sans changer le fond global.
 */
@Service
@RequiredArgsConstructor
public class CaisseService {

    private static final int FOND = 0, SANCTIONS = 1, CONTRIB_AIDES = 2, REMB_PRETS = 3,
            AIDES = 4, PRETS = 5, NB = 6;

    private final CotisationsAVenirService cotisationsAVenirService;
    private final CotisationRepository cotisationRepository;
    private final ReglementSanctionRepository reglementSanctionRepository;
    private final FondsAideRepository fondsAideRepository;
    private final MouvementFondsAideRepository mouvementFondsAideRepository;
    private final ContributionFondsAideRepository contributionFondsAideRepository;
    private final PretRepository pretRepository;
    private final EcheancePretRepository echeancePretRepository;
    private final ArriereMembreRepository arriereMembreRepository;
    private final ReglementArriereRepository reglementArriereRepository;

    /** Journal jusqu'à aujourd'hui, ou jusqu'à la clôture d'une session terminée. */
    @Transactional(readOnly = true)
    public JournalCaisseResponse journal(SessionTontine session) {
        LocalDate fin = session.getStatut() == SessionTontine.Statut.TERMINEE && session.getDateFin() != null
                ? session.getDateFin() : LocalDate.now();
        return journal(session, fin);
    }

    /** Journal des séances tenues jusqu'au {@code fin} inclus. */
    @Transactional(readOnly = true)
    public JournalCaisseResponse journal(SessionTontine session, LocalDate fin) {
        UUID tontineId = session.getTontine().getId();
        LocalDate debut = session.getDateDebut();

        var ctx = cotisationsAVenirService.contexte(session);
        List<LocalDate> dates = ctx.ordres().stream().map(ctx::date)
                .filter(d -> !d.isAfter(fin)).distinct().sorted().toList();
        Buckets b = new Buckets(debut, fin, dates);

        // ── Entrées ──
        for (Cotisation c : cotisationRepository.findAllByTontineId(tontineId)) {
            if (c.getStatut() != Cotisation.Statut.PAYEE || c.getMontantFondAide() == null) continue;
            LocalDate jour = YearMonth.of(c.getAnnee(), c.getMois()).atDay(1);
            b.ajouter(jour.isBefore(debut) && YearMonth.from(jour).equals(YearMonth.from(debut)) ? debut : jour,
                    FOND, c.getMontantFondAide());
        }
        for (ReglementSanction r : reglementSanctionRepository.findAllBySanctionTontineId(tontineId)) {
            b.ajouter(r.getDateReglement(), SANCTIONS, r.getMontant());
        }
        Optional<FondsAide> fonds = fondsAideRepository.findByTontineId(tontineId);
        if (fonds.isPresent()) {
            for (ContributionFondsAide c : contributionFondsAideRepository
                    .findAllByFondsAideIdAndStatut(fonds.get().getId(), ContributionFondsAide.Statut.PAYEE)) {
                // Sans aide rattachée (mode MENSUEL), la contribution est déjà dans la cotisation
                if (c.getAide() == null || c.getDatePaiement() == null) continue;
                b.ajouter(c.getDatePaiement().toLocalDate(), CONTRIB_AIDES, c.getMontant());
            }
            for (MouvementFondsAide mv : mouvementFondsAideRepository
                    .findAllByFondsAideIdOrderByCreatedAtDesc(fonds.get().getId())) {
                if (mv.getTypeMouvement() == MouvementFondsAide.TypeMouvement.DECAISSEMENT) {
                    b.ajouter(mv.getCreatedAt().toLocalDate(), AIDES, mv.getMontant());
                }
            }
        }
        for (Pret p : pretRepository.findAllByMembreTontineId(tontineId)) {
            if (p.getDateDecaissement() == null
                    || (p.getStatut() != Pret.Statut.EN_COURS && p.getStatut() != Pret.Statut.SOLDE)) continue;
            b.ajouter(p.getDateDecaissement().toLocalDate(), PRETS, p.getMontantPrincipal());
            for (EcheancePret e : echeancePretRepository.findAllByPretIdOrderByNumeroEcheanceAsc(p.getId())) {
                if (e.getStatut() == EcheancePret.Statut.PAYEE && e.getDatePaiement() != null) {
                    b.ajouter(e.getDatePaiement().toLocalDate(), REMB_PRETS, e.getMontantTotal());
                }
            }
        }

        // ── Arriérés restant dus, à une date ──
        List<ArriereMembre> arrieres = arriereMembreRepository
                .findAllByTontineIdOrderByDateConstatAscCreatedAtAsc(tontineId);
        List<ReglementArriere> reglementsArrieres = reglementArriereRepository.findAllByArriereTontineId(tontineId);
        java.util.function.Function<LocalDate, BigDecimal> arrieresAu = d -> {
            BigDecimal dus = arrieres.stream().filter(a -> !a.getDateConstat().isAfter(d))
                    .map(ArriereMembre::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal regles = reglementsArrieres.stream().filter(r -> !r.getDateReglement().isAfter(d))
                    .map(ReglementArriere::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
            return dus.subtract(regles).max(BigDecimal.ZERO);
        };

        // ── Cumul séance par séance ──
        BigDecimal soldeReporte = safe(session.getSoldeReporte());
        BigDecimal fond = soldeReporte;
        List<CaisseSeance> seances = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            CaisseSeance s = ligne(dates.get(i), fond, b.montants[i], arrieresAu.apply(dates.get(i)));
            seances.add(s);
            fond = s.fondApres();
        }
        CaisseSeance apres = null;
        BigDecimal[] reste = b.montants[dates.size()];
        if (java.util.Arrays.stream(reste).anyMatch(v -> v.signum() != 0)) {
            apres = ligne(fin, fond, reste, arrieresAu.apply(fin));
            fond = apres.fondApres();
        }
        BigDecimal arrieresFin = arrieresAu.apply(fin);
        return new JournalCaisseResponse(soldeReporte, seances, apres, fond, arrieresFin, fond.subtract(arrieresFin));
    }

    /** Ligne de caisse de la séance du {@code date} dans le journal, si elle y figure. */
    public Optional<CaisseSeance> seance(JournalCaisseResponse journal, LocalDate date) {
        return journal.seances().stream().filter(s -> s.date().equals(date)).findFirst();
    }

    private static CaisseSeance ligne(LocalDate date, BigDecimal fondAvant, BigDecimal[] m, BigDecimal arrieres) {
        BigDecimal entrees = m[FOND].add(m[SANCTIONS]).add(m[CONTRIB_AIDES]).add(m[REMB_PRETS]);
        BigDecimal sorties = m[AIDES].add(m[PRETS]);
        BigDecimal fondApres = fondAvant.add(entrees).subtract(sorties);
        return new CaisseSeance(date, fondAvant,
                m[FOND], m[SANCTIONS], m[CONTRIB_AIDES], m[REMB_PRETS], entrees,
                m[AIDES], m[PRETS], sorties,
                fondApres, arrieres, fondApres.subtract(arrieres));
    }

    private static BigDecimal safe(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    /**
     * Montants par séance : l'indice i reçoit les mouvements datés après la
     * séance i-1 et au plus tard le jour de la séance i ; le dernier indice,
     * ceux d'après la dernière séance. Hors session (avant son début ou après
     * sa fin) : ignorés.
     */
    private static final class Buckets {
        private final LocalDate debut, fin;
        private final List<LocalDate> dates;
        private final BigDecimal[][] montants;

        Buckets(LocalDate debut, LocalDate fin, List<LocalDate> dates) {
            this.debut = debut;
            this.fin = fin;
            this.dates = dates;
            this.montants = new BigDecimal[dates.size() + 1][NB];
            for (BigDecimal[] ligne : montants) java.util.Arrays.fill(ligne, BigDecimal.ZERO);
        }

        void ajouter(LocalDate jour, int rubrique, BigDecimal montant) {
            if (jour == null || montant == null || jour.isBefore(debut)) return;
            int i = 0;
            while (i < dates.size() && jour.isAfter(dates.get(i))) i++;
            if (i == dates.size() && jour.isAfter(fin)) return;
            montants[i][rubrique] = montants[i][rubrique].add(montant);
        }
    }
}
