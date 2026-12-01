package com.tontinepro.tontinepro_backend.api.scheduler;

import com.tontinepro.tontinepro_backend.api.notification.NotificationService;
import com.tontinepro.tontinepro_backend.api.session.CotisationsAVenirService;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.MesCotisationsAVenirResponse.Echeance;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.notification.Notification;
import com.tontinepro.tontinepro_backend.domain.notification.NotificationRepository;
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
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Rappel avant chaque tour, pour les membres qui ont déjà bénéficié : « tel jour, vous
 * versez tel montant à tel bénéficiaire » (le montant que ce bénéficiaire leur a versé
 * lors de leur tour). Aucun rappel quand le montant est 0 ou déjà payé.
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

    @Value("${app.rappel-cotisation.jours-avant:3}")
    private int joursAvant;

    @Value("${app.frontend-url:https://tontinepro.jumpy-tech.uk}")
    private String frontendUrl;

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
            boolean tourCeJour = ctx.ordres().stream()
                    .anyMatch(ob -> !ob.isBeneficie() && dateCible.equals(ctx.date(ob)));
            if (!tourCeJour) continue;

            Set<UUID> dejaTraites = new HashSet<>();
            for (OrdreBeneficiaire ob : ctx.ordres()) {
                Membre membre = ob.getMembre();
                if (!ob.isBeneficie() || membre.getStatut() == Membre.Statut.RETIRE
                        || !dejaTraites.add(membre.getId())) {
                    continue;
                }
                MesCotisationsAVenirResponse echeancier = cotisationsAVenirService.pour(membre, ctx);
                for (Echeance e : echeancier.echeances()) {
                    if (dateCible.equals(e.dateTour()) && !e.payee()
                            && e.montant().signum() > 0
                            && !notificationRepository.existsByUserIdAndTypeAndReferenceId(
                                    membre.getUser().getId(), Notification.Type.COTISATION_RAPPEL,
                                    e.ordreBeneficiaireId())) {
                        rappeler(membre, tontine, echeancier, e);
                        envoyes++;
                    }
                }
            }
        }
        log.info("[Scheduler] Rappels de cotisation pour le {} — {} envoyé(s)", dateCible, envoyes);
        return envoyes;
    }

    private void rappeler(Membre membre, Tontine tontine, MesCotisationsAVenirResponse echeancier, Echeance e) {
        String montant = fcfa(e.montant());
        String titre = "Rappel : %s à verser le %s".formatted(montant, e.dateTour().format(DATE_COURTE));
        String message = "Tour du %s (%s) : versez %s à %s, soit le montant reçu de sa part à votre tour."
                .formatted(e.dateTour().format(DATE_COURTE), tontine.getNom(), montant, e.beneficiaire());

        String corpsEmail = """
                Bonjour %s,

                Le prochain tour de la tontine « %s » approche. Voici ce que vous devez cotiser :

                Date du tour : %s
                Bénéficiaire : %s
                Montant à cotiser : %s

                Ce montant est celui que %s vous a versé lors de votre tour du %s.

                Votre échéancier complet : %s/mon-tour

                À bientôt,
                L'équipe TontinePro
                """.formatted(membre.getPrenom().trim(), tontine.getNom(),
                e.dateTour().format(DATE_LONGUE), e.beneficiaire(), montant,
                e.beneficiaire(), echeancier.dateMonTour().format(DATE_COURTE), frontendUrl);

        notificationService.notifier(membre.getUser(), Notification.Type.COTISATION_RAPPEL,
                titre, message,
                "Rappel de cotisation — tour du " + e.dateTour().format(DATE_COURTE), corpsEmail,
                e.ordreBeneficiaireId(), "ORDRE_BENEFICIAIRE");
    }

    static String fcfa(BigDecimal montant) {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symboles).format(montant) + " FCFA";
    }
}
