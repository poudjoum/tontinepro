package com.tontinepro.tontinepro_backend.api.session;

import com.tontinepro.tontinepro_backend.api.rapport.builder.RapportFinSessionPdfBuilder;
import com.tontinepro.tontinepro_backend.api.rapport.builder.RapportTourPdfBuilder;
import com.tontinepro.tontinepro_backend.api.session.dto.RapportFinSessionResponse;
import com.tontinepro.tontinepro_backend.api.session.dto.RapportTourResponse;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.infrastructure.notification.EmailLayout;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class RapportEmailService {

    private final MembreRepository membreRepository;
    private final RapportTourPdfBuilder pdfBuilder;
    private final RapportFinSessionPdfBuilder finSessionPdfBuilder;
    private final JavaMailSender mailSender;
    private final EmailLayout layout;

    public RapportEmailService(MembreRepository membreRepository, RapportTourPdfBuilder pdfBuilder,
                               RapportFinSessionPdfBuilder finSessionPdfBuilder,
                               @org.springframework.beans.factory.annotation.Autowired(required = false) JavaMailSender mailSender,
                               EmailLayout layout) {
        this.membreRepository = membreRepository;
        this.pdfBuilder = pdfBuilder;
        this.finSessionPdfBuilder = finSessionPdfBuilder;
        this.mailSender = mailSender;
        this.layout = layout;
    }

    @Value("${spring.mail.from:noreply@tontinepro.com}")
    private String from;

    private static final String[] MOIS_FR = {"", "Janvier", "Février", "Mars", "Avril", "Mai",
        "Juin", "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"};

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** L'envoi d'emails est configuré (sinon les rapports ne partent pas). */
    public boolean emailActif() {
        return mailSender != null;
    }

    @Async("notificationExecutor")
    public void envoyerRapportTour(UUID tontineId, RapportTourResponse rapport) {
        envoyerRapportTour(tontineId, rapport, false);
    }

    /** {@code miseAJour} : renvoi d'un tour passé, signalé dans le sujet et le message. */
    @Async("notificationExecutor")
    public void envoyerRapportTour(UUID tontineId, RapportTourResponse rapport, boolean miseAJour) {
        if (mailSender == null) return;
        List<Membre> membres = membreRepository.findAllByTontineIdWithUser(tontineId);
        if (membres.isEmpty()) return;

        byte[] pdf;
        try {
            pdf = pdfBuilder.build(rapport);
        } catch (Exception e) {
            log.error("Erreur génération PDF rapport de tour : {}", e.getMessage());
            return;
        }

        String nomFichier = "rapport-tour-session" + rapport.sessionNumero()
                + "-" + MOIS_FR[rapport.mois()] + rapport.annee() + ".pdf";

        String titre = "Rapport de tour — " + rapport.tontineNom()
                + " — " + MOIS_FR[rapport.mois()] + " " + rapport.annee()
                + (miseAJour ? " (mis à jour)" : "");
        String sujet = "[TontinePro] " + titre;

        String corps = buildCorps(rapport);
        if (miseAJour) {
            corps = corps.replace("Bonjour,\n\n",
                    "Bonjour,\n\nCe rapport remplace celui envoyé précédemment pour ce tour : "
                    + "il inclut désormais les sanctions payées et la caisse du jour.\n\n");
        }
        String html = layout.html(titre, corps);

        for (Membre m : membres) {
            String email = m.getUser().getEmail();
            try {
                MimeMessage msg = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
                helper.setFrom(from, "TontinePro");
                helper.setTo(email);
                helper.setSubject(sujet);
                helper.setText(corps, html);
                helper.addAttachment(nomFichier, new org.springframework.core.io.ByteArrayResource(pdf));
                mailSender.send(msg);
                log.debug("Rapport de tour envoyé à {}", email);
            } catch (MessagingException | org.springframework.mail.MailException
                     | java.io.UnsupportedEncodingException e) {
                log.error("Échec envoi rapport à {} : {}", email, e.getMessage());
            }
        }
    }

    @Async("notificationExecutor")
    public void envoyerRapportFinSession(UUID tontineId, RapportFinSessionResponse rapport) {
        if (mailSender == null) return;
        List<Membre> membres = membreRepository.findAllByTontineIdWithUser(tontineId);
        if (membres.isEmpty()) return;

        byte[] pdf;
        try {
            pdf = finSessionPdfBuilder.build(rapport);
        } catch (Exception e) {
            log.error("Erreur génération PDF rapport de fin de session : {}", e.getMessage());
            return;
        }

        String nomFichier = "rapport-fin-session" + rapport.sessionNumero()
                + "-" + rapport.tontineNom().replaceAll("\\s+", "_") + ".pdf";

        String titre = "Rapport de fin de session — " + rapport.tontineNom()
                + " — Session n°" + rapport.sessionNumero();
        String sujet = "[TontinePro] " + titre;

        String corps = """
                Bonjour,

                La session n°%d de la tontine « %s » est clôturée.

                Vous trouverez en pièce jointe le bilan financier complet de la session \
                (cotisations, redistributions, épargne, prêts, fonds de solidarité) ainsi \
                que votre fiche individuelle.

                Tours réalisés      : %d / %d
                Total cotisations   : %,.0f FCFA
                Total redistribué   : %,.0f FCFA
                Fonds de solidarité : %,.0f FCFA

                --
                TontinePro
                """.formatted(rapport.sessionNumero(), rapport.tontineNom(),
                rapport.nbToursRealises(), rapport.nbToursTotal(),
                rapport.totalCotisations(), rapport.totalRedistribue(),
                rapport.soldeFondsSolidarite());
        String html = layout.html(titre, corps);

        for (Membre m : membres) {
            String email = m.getUser().getEmail();
            try {
                MimeMessage msg = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
                helper.setFrom(from, "TontinePro");
                helper.setTo(email);
                helper.setSubject(sujet);
                helper.setText(corps, html);
                helper.addAttachment(nomFichier, new org.springframework.core.io.ByteArrayResource(pdf));
                mailSender.send(msg);
                log.debug("Rapport de fin de session envoyé à {}", email);
            } catch (MessagingException | org.springframework.mail.MailException
                     | java.io.UnsupportedEncodingException e) {
                log.error("Échec envoi rapport fin de session à {} : {}", email, e.getMessage());
            }
        }
    }

    private String buildCorps(RapportTourResponse r) {
        String date = r.dateTour() != null ? r.dateTour().format(FMT) : "—";
        return """
                Bonjour,

                Le rapport du tour de tontine est disponible en pièce jointe.

                Tontine     : %s
                Session     : n°%d
                Mois        : %s %d
                Date du tour: %s
                Bénéficiaire: %s (%s)
                Cagnotte    : %,.0f FCFA

                Veuillez trouver le rapport complet en pièce jointe (PDF).

                --
                TontinePro
                """.formatted(r.tontineNom(), r.sessionNumero(),
                MOIS_FR[r.mois()], r.annee(), date,
                r.beneficiaireNom(), r.beneficiaireMatricule(),
                r.cagnotteBeneficiaire());
    }
}
