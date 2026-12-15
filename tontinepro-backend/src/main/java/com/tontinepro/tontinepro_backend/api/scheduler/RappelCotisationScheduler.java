package com.tontinepro.tontinepro_backend.api.scheduler;

import com.tontinepro.tontinepro_backend.api.notification.NotificationService;
import com.tontinepro.tontinepro_backend.api.session.CotisationsAVenirService;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse.Echeance;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.notification.Notification;
import com.tontinepro.tontinepro_backend.domain.notification.NotificationRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;
import com.tontinepro.tontinepro_backend.domain.sanction.SanctionRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Rappel avant chaque tour, envoyé à chaque membre actif avec sa situation :
 * <ul>
 *   <li>cotisation tontine : pour un membre qui a déjà bénéficié, le montant que le
 *       bénéficiaire du tour lui a versé lors de son propre tour ; avant son tour, la
 *       cotisation n'a pas de montant fixé ;</li>
 *   <li>sanctions restant à payer, avec leur détail.</li>
 * </ul>
 * Pas de rappel quand il n'y a rien à rappeler : membre ayant bénéficié, cotisation
 * nulle ou déjà payée et aucune sanction ; bénéficiaire du tour sans sanction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelCotisationScheduler {

    private static final DateTimeFormatter DATE_LONGUE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter DATE_COURTE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SessionTontineRepository sessionRepository;
    private final CotisationsAVenirService cotisationsAVenirService;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final MembreRepository membreRepository;
    private final SanctionRepository sanctionRepository;
    private final ReglementSanctionRepository reglementSanctionRepository;

    @Value("${app.rappel-cotisation.jours-avant:3}")
    private int joursAvant;

    @Value("${app.frontend-url:https://tontinepro.jumpy-tech.uk}")
    private String frontendUrl;

    /** Sanction restant (en partie) à payer. */
    record SanctionDue(String libelle, BigDecimal reste) {}

    @Scheduled(cron = "${app.rappel-cotisation.cron:0 0 8 * * *}")
    @Transactional
    public void envoyerRappels() {
        envoyerRappels(LocalDate.now());
    }

    /** Envoie les rappels des tours qui ont lieu {@code joursAvant} jours après {@code aujourdhui}. */
    @Transactional
    public int envoyerRappels(LocalDate aujourdhui) {
        LocalDate dateCible = aujourdhui.plusDays(joursAvant);
        int envoyes = 0;

        for (SessionTontine session : sessionRepository.findAllByStatut(SessionTontine.Statut.EN_COURS)) {
            Tontine tontine = session.getTontine();
            if (tontine.getMode() != Tontine.ModeTontine.CLASSIQUE || !tontine.isActif()) continue;

            CotisationsAVenirService.Contexte ctx = cotisationsAVenirService.contexte(session);
            Optional<OrdreBeneficiaire> tourCible = ctx.ordresParDate().stream()
                    .filter(ob -> !ob.isBeneficie() && dateCible.equals(ctx.date(ob)))
                    .findFirst();
            if (tourCible.isEmpty()) continue;
            OrdreBeneficiaire tour = tourCible.get();

            Map<UUID, List<SanctionDue>> sanctionsDues = sanctionsDues(tontine.getId());

            for (Membre membre : membreRepository.findAllByTontineIdAndStatut(tontine.getId(), Membre.Statut.ACTIF)) {
                if (notificationRepository.existsByUserIdAndTypeAndReferenceId(
                        membre.getUser().getId(), Notification.Type.COTISATION_RAPPEL, tour.getId())) {
                    continue;
                }
                List<SanctionDue> sanctions = sanctionsDues.getOrDefault(membre.getId(), List.of());
                String ligneTontine = ligneTontine(membre, tour, ctx);
                if (ligneTontine == null && sanctions.isEmpty()) continue;

                rappeler(membre, tontine, tour, ctx.date(tour), ligneTontine, sanctions);
                envoyes++;
            }
        }
        log.info("[Scheduler] Rappels avant le tour du {} — {} envoyé(s)", dateCible, envoyes);
        return envoyes;
    }

    /**
     * Ligne « cotisation tontine » du rappel, ou null s'il n'y a rien à verser :
     * bénéficiaire du tour, membre hors calendrier, cotisation nulle ou déjà payée.
     */
    private String ligneTontine(Membre membre, OrdreBeneficiaire tour, CotisationsAVenirService.Contexte ctx) {
        if (tour.getMembre().getId().equals(membre.getId())) return null;
        boolean auCalendrier = ctx.ordres().stream().anyMatch(ob -> ob.getMembre().getId().equals(membre.getId()));
        if (!auCalendrier) return null;

        String beneficiaire = nom(tour.getMembre());
        MesCotisationsAVenirResponse echeancier = cotisationsAVenirService.pour(membre, ctx);
        if (!echeancier.aBeneficie()) {
            return "Cotisation tontine pour " + beneficiaire
                    + " : pas de montant fixé, vous n'avez pas encore reçu votre tour.";
        }
        Optional<Echeance> echeance = echeancier.echeances().stream()
                .filter(e -> e.ordreBeneficiaireId().equals(tour.getId()))
                .findFirst();
        if (echeance.isEmpty() || echeance.get().payee() || echeance.get().montant().signum() <= 0) return null;
        return "Montant à cotiser : " + fcfa(echeance.get().montant()) + " à verser à " + beneficiaire
                + "\n  (le montant reçu de sa part à votre tour du "
                + echeancier.dateMonTour().format(DATE_COURTE) + ")";
    }

    /** Sanctions restant à payer, par membre, de la plus ancienne à la plus récente. */
    private Map<UUID, List<SanctionDue>> sanctionsDues(UUID tontineId) {
        Map<UUID, BigDecimal> regle = reglementSanctionRepository.findAllBySanctionTontineId(tontineId).stream()
                .collect(Collectors.groupingBy(r -> r.getSanction().getId(),
                        Collectors.reducing(BigDecimal.ZERO, ReglementSanction::getMontant, BigDecimal::add)));
        Map<UUID, List<SanctionDue>> parMembre = new LinkedHashMap<>();
        sanctionRepository.findAllByTontineId(tontineId).stream()
                .sorted(Comparator.comparing(Sanction::getCreatedAt))
                .forEach(s -> {
                    BigDecimal reste = s.getMontant().subtract(regle.getOrDefault(s.getId(), BigDecimal.ZERO));
                    if (reste.signum() <= 0) return;
                    String libelle = s.getMotif() != null && !s.getMotif().isBlank()
                            ? s.getMotif() : libelleType(s.getTypeSanction());
                    parMembre.computeIfAbsent(s.getMembre().getId(), k -> new ArrayList<>())
                            .add(new SanctionDue(libelle, reste));
                });
        return parMembre;
    }

    private void rappeler(Membre membre, Tontine tontine, OrdreBeneficiaire tour, LocalDate dateTour,
                          String ligneTontine, List<SanctionDue> sanctions) {
        BigDecimal totalSanctions = sanctions.stream().map(SanctionDue::reste)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        StringBuilder situation = new StringBuilder();
        if (ligneTontine != null) {
            situation.append(ligneTontine).append("\n");
        }
        if (!sanctions.isEmpty()) {
            if (!situation.isEmpty()) situation.append("\n");
            situation.append("Sanctions à payer : ").append(fcfa(totalSanctions)).append("\n");
            for (SanctionDue s : sanctions) {
                situation.append("  - ").append(s.libelle()).append(" : ").append(fcfa(s.reste())).append("\n");
            }
        }

        String titre = "Rappel : tour du " + dateTour.format(DATE_COURTE);
        String message = (ligneTontine != null ? ligneTontine.lines().findFirst().orElse("") : "")
                + (ligneTontine != null && !sanctions.isEmpty() ? " — " : "")
                + (!sanctions.isEmpty() ? "Sanctions à payer : " + fcfa(totalSanctions) : "");

        String corpsEmail = """
                Bonjour %s,

                Le prochain tour de la tontine « %s » approche.

                Date du tour : %s
                Bénéficiaire : %s

                Votre situation :
                %s
                Votre échéancier complet : %s/mon-tour

                À bientôt,
                L'équipe TontinePro
                """.formatted(membre.getPrenom().trim(), tontine.getNom(),
                dateTour.format(DATE_LONGUE), nom(tour.getMembre()), situation, frontendUrl);

        notificationService.notifier(membre.getUser(), Notification.Type.COTISATION_RAPPEL,
                titre, message,
                "Rappel — tour du " + dateTour.format(DATE_COURTE), corpsEmail,
                tour.getId(), "ORDRE_BENEFICIAIRE");
    }

    private static String nom(Membre m) {
        return m.getPrenom().trim() + " " + m.getNom().trim();
    }

    private static String libelleType(Sanction.TypeSanction type) {
        return switch (type) {
            case ABSENCE_REUNION -> "Absence à une réunion";
            case RETARD_COTISATION -> "Retard de cotisation";
            case RETARD_REUNION_T1, RETARD_REUNION_T2, RETARD_REUNION_T3 -> "Retard à la réunion";
            case ECHEC_TONTINE_AVANT, ECHEC_TONTINE_APRES -> "Échec tontine";
            case TROUBLE_BAGARRE, TROUBLE_ENGUEULADE, TROUBLE_INSULTE -> "Trouble en réunion";
            case AUTRE -> "Sanction";
        };
    }

    static String fcfa(BigDecimal montant) {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symboles).format(montant) + " FCFA";
    }
}
