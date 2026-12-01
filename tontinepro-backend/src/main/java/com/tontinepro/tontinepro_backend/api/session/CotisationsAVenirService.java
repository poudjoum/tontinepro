package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse.Echeance;
import com.tontinepro.tontinepro_backend.domain.cotisation.Cotisation;
import com.tontinepro.tontinepro_backend.domain.cotisation.CotisationRepository;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaireRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Échéancier « ce que je dois cotiser » d'un membre qui a déjà bénéficié.
 *
 * <p>Règle (tontine classique) : à chaque tour qui suit le sien, le membre verse au
 * bénéficiaire le montant que ce bénéficiaire lui a versé lors de son propre tour.
 * Si le bénéficiaire n'avait rien versé (pas de cotisation payée ce mois-là), le montant est 0.
 */
@Service
@RequiredArgsConstructor
public class CotisationsAVenirService {

    private final MembreRepository membreRepository;
    private final SessionTontineRepository sessionRepository;
    private final OrdreBeneficiaireRepository ordreBeneficiaireRepository;
    private final CotisationRepository cotisationRepository;
    private final PeriodiciteService periodiciteService;

    @Transactional(readOnly = true)
    public MesCotisationsAVenirResponse mesCotisationsAVenir(String email, UUID tontineId) {
        Membre membre = membreRepository.profil(email, tontineId)
                .orElseThrow(() -> new IllegalArgumentException("Aucun profil membre associé à ce compte"));
        Tontine tontine = membre.getTontine();
        if (tontine.getMode() != Tontine.ModeTontine.CLASSIQUE) {
            return MesCotisationsAVenirResponse.nonApplicable(tontine.getNom());
        }
        return sessionRepository.findTopByTontineIdOrderByNumeroDesc(tontine.getId())
                .map(session -> pour(membre, contexte(session)))
                .orElseGet(() -> MesCotisationsAVenirResponse.nonApplicable(tontine.getNom()));
    }

    // ── Calcul ──────────────────────────────────────────────────────────

    /** Données d'une session partagées entre plusieurs membres (le rappel quotidien les réutilise). */
    public Contexte contexte(SessionTontine session) {
        List<OrdreBeneficiaire> ordres = ordreBeneficiaireRepository.findAllBySessionIdOrderByOrdre(session.getId());
        return new Contexte(session, ordres, datesDesTours(session, ordres));
    }

    /** Échéancier d'un membre dans la session du contexte. */
    public MesCotisationsAVenirResponse pour(Membre membre, Contexte ctx) {
        SessionTontine session = ctx.session();
        Optional<OrdreBeneficiaire> monTour = ctx.ordres().stream()
                .filter(ob -> ob.getMembre().getId().equals(membre.getId()))
                .max(Comparator.comparing((OrdreBeneficiaire ob) -> ob.isBeneficie())
                        .thenComparing(ob -> ctx.date(ob)));

        if (monTour.isEmpty() || !monTour.get().isBeneficie()) {
            return new MesCotisationsAVenirResponse(session.getId(), session.getNumero(),
                    session.getTontine().getNom(), true, false,
                    monTour.map(ctx::date).orElse(null), BigDecimal.ZERO, List.of());
        }

        LocalDate dateMonTour = ctx.date(monTour.get());
        Map<UUID, Cotisation> versesAMonTour = ctx.cotisationsDuMois(YearMonth.from(dateMonTour));

        List<Echeance> echeances = new ArrayList<>();
        for (OrdreBeneficiaire ob : ctx.ordresParDate()) {
            Membre beneficiaire = ob.getMembre();
            LocalDate dateTour = ctx.date(ob);
            if (!dateTour.isAfter(dateMonTour)
                    || beneficiaire.getId().equals(membre.getId())
                    || (beneficiaire.getStatut() == Membre.Statut.RETIRE && !ob.isBeneficie())) {
                continue;
            }
            Cotisation sienne = ctx.cotisationsDuMois(YearMonth.from(dateTour)).get(membre.getId());
            echeances.add(new Echeance(
                    ob.getId(), dateTour, beneficiaire.getId(),
                    beneficiaire.getPrenom().trim() + " " + beneficiaire.getNom().trim(),
                    montantPaye(versesAMonTour.get(beneficiaire.getId())),
                    sienne != null && sienne.getStatut() == Cotisation.Statut.PAYEE));
        }

        BigDecimal totalRestant = echeances.stream()
                .filter(e -> !e.payee())
                .map(Echeance::montant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new MesCotisationsAVenirResponse(session.getId(), session.getNumero(),
                session.getTontine().getNom(), true, true, dateMonTour, totalRestant, echeances);
    }

    private static BigDecimal montantPaye(Cotisation c) {
        return c != null && c.getStatut() == Cotisation.Statut.PAYEE && c.getMontant() != null
                ? c.getMontant() : BigDecimal.ZERO;
    }

    /** Même règle que le rapport de tour : date saisie, sinon date calculée selon la périodicité. */
    private Map<UUID, LocalDate> datesDesTours(SessionTontine session, List<OrdreBeneficiaire> ordres) {
        List<LocalDate> calculees = null;
        Map<UUID, LocalDate> dates = new HashMap<>();
        for (int i = 0; i < ordres.size(); i++) {
            OrdreBeneficiaire ob = ordres.get(i);
            LocalDate date = ob.getDateBenefice();
            if (date == null) {
                if (calculees == null) {
                    calculees = periodiciteService.calculerDatesBenefice(
                            session.getTontine(), session.getDateDebut(), ordres.size());
                }
                date = i < calculees.size() && calculees.get(i) != null
                        ? calculees.get(i) : session.getDateDebut().plusMonths(i);
            }
            dates.put(ob.getId(), date);
        }
        return dates;
    }

    /** Session, ordres et dates des tours, avec les cotisations chargées mois par mois à la demande. */
    public final class Contexte {
        private final SessionTontine session;
        private final List<OrdreBeneficiaire> ordres;
        private final Map<UUID, LocalDate> dates;
        private final Map<YearMonth, Map<UUID, Cotisation>> cotisations = new HashMap<>();

        Contexte(SessionTontine session, List<OrdreBeneficiaire> ordres, Map<UUID, LocalDate> dates) {
            this.session = session;
            this.ordres = ordres;
            this.dates = dates;
        }

        public SessionTontine session() { return session; }

        public List<OrdreBeneficiaire> ordres() { return ordres; }

        public LocalDate date(OrdreBeneficiaire ob) { return dates.get(ob.getId()); }

        public List<OrdreBeneficiaire> ordresParDate() {
            return ordres.stream()
                    .sorted(Comparator.comparing(this::date).thenComparingInt(OrdreBeneficiaire::getOrdre))
                    .toList();
        }

        Map<UUID, Cotisation> cotisationsDuMois(YearMonth ym) {
            return cotisations.computeIfAbsent(ym, m -> cotisationRepository
                    .findAllByTontineIdAndMoisAndAnnee(session.getTontine().getId(),
                            (short) m.getMonthValue(), (short) m.getYear())
                    .stream()
                    .collect(Collectors.toMap(c -> c.getMembre().getId(), c -> c, (a, b) -> a)));
        }
    }
}
