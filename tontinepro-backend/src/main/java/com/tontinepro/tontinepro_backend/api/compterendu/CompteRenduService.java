package com.tontinepro.tontinepro_backend.api.compterendu;

import com.tontinepro.tontinepro_backend.api.compterendu.dto.*;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeance;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceRepository;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceVersion;
import com.tontinepro.tontinepro_backend.domain.compterendu.CompteRenduSeanceVersionRepository;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaire;
import com.tontinepro.tontinepro_backend.domain.session.OrdreBeneficiaireRepository;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontine;
import com.tontinepro.tontinepro_backend.domain.session.SessionTontineRepository;
import com.tontinepro.tontinepro_backend.domain.tontine.Tontine;
import com.tontinepro.tontinepro_backend.domain.tontine.TontineRepository;
import com.tontinepro.tontinepro_backend.domain.user.User;
import com.tontinepro.tontinepro_backend.domain.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Comptes rendus de séance : rédigés par le bureau (président, secrétaire), lus par
 * tous les membres. Chaque enregistrement qui change le contenu crée une nouvelle
 * version ; les anciennes restent consultables.
 */
@Service
@RequiredArgsConstructor
public class CompteRenduService {

    private final CompteRenduSeanceRepository compteRenduRepository;
    private final CompteRenduSeanceVersionRepository versionRepository;
    private final TontineRepository tontineRepository;
    private final MembreRepository membreRepository;
    private final UserRepository userRepository;
    private final SessionTontineRepository sessionRepository;
    private final OrdreBeneficiaireRepository ordreBeneficiaireRepository;

    @Transactional(readOnly = true)
    public List<CompteRenduResume> lister(UUID tontineId) {
        return compteRenduRepository.findAllByTontineIdOrderByDateSeanceDesc(tontineId).stream()
                .map(CompteRenduResume::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CompteRenduResponse detail(UUID id) {
        return reponse(trouver(id));
    }

    @Transactional(readOnly = true)
    public List<CompteRenduVersionResponse> versions(UUID id) {
        trouver(id);
        return versionRepository.findAllByCompteRenduIdOrderByVersionDesc(id).stream()
                .map(CompteRenduVersionResponse::from)
                .toList();
    }

    @Transactional
    public CompteRenduResponse creer(CreerCompteRenduRequest request, String email) {
        Tontine tontine = tontineRepository.findById(request.tontineId())
                .orElseThrow(() -> new IllegalArgumentException("Tontine introuvable"));
        CompteRenduContenu c = request.contenu();
        if (compteRenduRepository.existsByTontineIdAndDateSeance(tontine.getId(), c.dateSeance())) {
            throw new IllegalArgumentException("Un compte rendu existe déjà pour la séance du "
                    + c.dateSeance().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ". Modifiez-le plutôt que d'en créer un second.");
        }

        CompteRenduSeance cr = CompteRenduSeance.builder().tontine(tontine).version(1).build();
        appliquer(cr, c);
        signer(cr, email);
        cr = compteRenduRepository.save(cr);
        versionRepository.save(CompteRenduSeanceVersion.de(cr));
        return reponse(cr);
    }

    @Transactional
    public CompteRenduResponse modifier(UUID id, ModifierCompteRenduRequest request, String email) {
        CompteRenduSeance cr = trouver(id);
        if (cr.getVersion() != request.versionAttendue()) {
            throw new ConflitVersionException("Ce compte rendu a été modifié par " + nomOuInconnu(cr)
                    + " pendant que vous l'éditiez (version " + cr.getVersion() + "). "
                    + "Rechargez-le pour voir ses changements avant d'enregistrer les vôtres.");
        }
        CompteRenduContenu c = request.contenu();
        if (compteRenduRepository.existsByTontineIdAndDateSeanceAndIdNot(cr.getTontine().getId(), c.dateSeance(), id)) {
            throw new IllegalArgumentException("Un autre compte rendu existe déjà pour cette date de séance.");
        }
        if (identique(cr, c)) {
            return reponse(cr);
        }

        appliquer(cr, c);
        cr.setVersion(cr.getVersion() + 1);
        signer(cr, email);
        cr = compteRenduRepository.save(cr);
        versionRepository.save(CompteRenduSeanceVersion.de(cr));
        return reponse(cr);
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private CompteRenduSeance trouver(UUID id) {
        return compteRenduRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Compte rendu introuvable"));
    }

    private static void appliquer(CompteRenduSeance cr, CompteRenduContenu c) {
        cr.setDateSeance(c.dateSeance());
        cr.setLieu(texte(c.lieu()));
        cr.setNombrePresents(c.nombrePresents());
        cr.setDeroulement(texte(c.deroulement()));
        cr.setDecisions(texte(c.decisions()));
        cr.setDivers(texte(c.divers()));
    }

    private static boolean identique(CompteRenduSeance cr, CompteRenduContenu c) {
        return Objects.equals(cr.getDateSeance(), c.dateSeance())
                && Objects.equals(cr.getLieu(), texte(c.lieu()))
                && Objects.equals(cr.getNombrePresents(), c.nombrePresents())
                && Objects.equals(cr.getDeroulement(), texte(c.deroulement()))
                && Objects.equals(cr.getDecisions(), texte(c.decisions()))
                && Objects.equals(cr.getDivers(), texte(c.divers()));
    }

    /** Texte saisi, sans espaces autour ; vide → null. */
    private static String texte(String s) {
        if (s == null) return null;
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    /** Auteur : son nom de membre dans cette tontine, à défaut son email (super-admin). */
    private void signer(CompteRenduSeance cr, String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        cr.setModifiePar(user);
        cr.setModifieParNom(membreRepository.profil(email, cr.getTontine().getId())
                .map(m -> (m.getPrenom().trim() + " " + m.getNom().trim()))
                .orElse(email));
    }

    private static String nomOuInconnu(CompteRenduSeance cr) {
        return cr.getModifieParNom() != null ? cr.getModifieParNom() : "un autre membre du bureau";
    }

    /** Ajoute le lien vers le rapport de tour chiffré quand un tour a eu lieu le jour de la séance. */
    private CompteRenduResponse reponse(CompteRenduSeance cr) {
        LocalDate date = cr.getDateSeance();
        for (SessionTontine s : sessionRepository.findAllByTontineIdOrderByNumeroDesc(cr.getTontine().getId())) {
            if (s.getDateDebut() != null && s.getDateDebut().isAfter(date)) continue;
            // Le tour payé ce jour-là en priorité (plusieurs lignes peuvent partager une date).
            var tour = ordreBeneficiaireRepository.findAllBySessionIdOrderByOrdre(s.getId()).stream()
                    .filter(ob -> date.equals(ob.getDateBenefice()))
                    .max(java.util.Comparator.comparing(OrdreBeneficiaire::isBeneficie));
            if (tour.isPresent()) {
                return CompteRenduResponse.from(cr, s.getId(), tour.get().getId());
            }
        }
        return CompteRenduResponse.from(cr, null, null);
    }
}
