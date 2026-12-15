package com.tontinepro.tontinepro_backend.api.sanction;

import com.tontinepro.tontinepro_backend.api.notification.NotificationService;
import com.tontinepro.tontinepro_backend.api.sanction.dto.CreerSanctionRequest;
import com.tontinepro.tontinepro_backend.api.sanction.dto.ReglerSanctionRequest;
import com.tontinepro.tontinepro_backend.api.sanction.dto.SanctionResponse;
import com.tontinepro.tontinepro_backend.domain.membre.Membre;
import com.tontinepro.tontinepro_backend.domain.membre.MembreRepository;
import com.tontinepro.tontinepro_backend.domain.notification.Notification;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanctionRepository;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;
import com.tontinepro.tontinepro_backend.domain.sanction.SanctionRepository;
import com.tontinepro.tontinepro_backend.domain.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SanctionService {

    private final SanctionRepository sanctionRepository;
    private final ReglementSanctionRepository reglementRepository;
    private final MembreRepository membreRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public SanctionResponse creer(CreerSanctionRequest request) {
        Membre membre = membreRepository.findById(request.membreId())
                .orElseThrow(() -> new IllegalArgumentException("Membre introuvable : " + request.membreId()));

        Sanction sanction = Sanction.builder()
                .membre(membre)
                .tontine(membre.getTontine())
                .typeSanction(request.typeSanction())
                .montant(request.montant())
                .motif(request.motif())
                .build();

        SanctionResponse response = SanctionResponse.from(sanctionRepository.save(sanction), List.of());

        notificationService.notifier(membre.getUser(),
                Notification.Type.SANCTION_INFLIGEE,
                "Sanction enregistrée — %s FCFA".formatted(request.montant()),
                "Une sanction de %s FCFA a été enregistrée à votre encontre. Motif : %s"
                        .formatted(request.montant(), request.motif() != null ? request.motif() : "Non précisé"),
                response.id(), "SANCTION");

        return response;
    }

    /**
     * Encaisse un règlement, partiel ou total, sans dépasser le reste à payer.
     * Il entre dans la caisse de la séance de sa date. La sanction passe à
     * « payée » quand elle est entièrement réglée.
     */
    @Transactional
    public SanctionResponse regler(UUID id, ReglerSanctionRequest request, String email) {
        Sanction sanction = sanctionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sanction introuvable : " + id));

        BigDecimal reste = sanction.getMontant().subtract(dejaPaye(id));
        if (reste.signum() <= 0) {
            throw new IllegalArgumentException("Cette sanction est déjà entièrement payée");
        }
        if (request.montant().compareTo(reste) > 0) {
            throw new IllegalArgumentException("Le règlement (" + request.montant().toPlainString()
                    + ") dépasse le reste à payer (" + reste.toPlainString() + ")");
        }
        LocalDate date = request.dateReglement() != null ? request.dateReglement() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La date du règlement ne peut pas être dans le futur");
        }

        reglementRepository.save(ReglementSanction.builder()
                .sanction(sanction)
                .montant(request.montant())
                .dateReglement(date)
                .enregistrePar(userRepository.findByEmail(email).orElse(null))
                .build());
        sanction.setPayee(request.montant().compareTo(reste) == 0);
        sanctionRepository.save(sanction);
        return reponse(sanction);
    }

    /** Règle d'un coup tout le reste à payer, daté d'aujourd'hui. */
    @Transactional
    public SanctionResponse marquerPayee(UUID id, String email) {
        Sanction sanction = sanctionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sanction introuvable : " + id));
        BigDecimal reste = sanction.getMontant().subtract(dejaPaye(id));
        if (sanction.isPayee() || reste.signum() <= 0) {
            throw new IllegalArgumentException("Cette sanction est déjà marquée comme payée");
        }
        return regler(id, new ReglerSanctionRequest(reste, LocalDate.now()), email);
    }

    /** Annule un règlement saisi par erreur : la sanction redevient (partiellement) impayée. */
    @Transactional
    public SanctionResponse annulerReglement(UUID sanctionId, UUID reglementId) {
        ReglementSanction reglement = reglementRepository.findById(reglementId)
                .filter(r -> r.getSanction().getId().equals(sanctionId))
                .orElseThrow(() -> new IllegalArgumentException("Règlement introuvable : " + reglementId));
        Sanction sanction = reglement.getSanction();
        reglementRepository.delete(reglement);
        sanction.setPayee(false);
        sanctionRepository.save(sanction);
        return reponse(sanction);
    }

    @Transactional(readOnly = true)
    public List<SanctionResponse> listerParTontine(UUID tontineId, Boolean payee) {
        List<Sanction> sanctions = payee != null
                ? sanctionRepository.findAllByTontineIdAndPayee(tontineId, payee)
                : sanctionRepository.findAllByTontineId(tontineId);
        return reponses(sanctions, reglementRepository.findAllBySanctionTontineId(tontineId));
    }

    @Transactional(readOnly = true)
    public List<SanctionResponse> mesSanctions(String email, UUID tontineId) {
        return membreRepository.profil(email, tontineId)
                .map(m -> reponses(sanctionRepository.findAllByMembreId(m.getId()),
                        reglementRepository.findAllBySanctionMembreId(m.getId())))
                .orElseThrow(() -> new IllegalArgumentException("Aucun profil membre associé à ce compte"));
    }

    private BigDecimal dejaPaye(UUID sanctionId) {
        return reglementRepository.findAllBySanctionIdOrderByDateReglementAscCreatedAtAsc(sanctionId).stream()
                .map(ReglementSanction::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private SanctionResponse reponse(Sanction sanction) {
        return SanctionResponse.from(sanction,
                reglementRepository.findAllBySanctionIdOrderByDateReglementAscCreatedAtAsc(sanction.getId()));
    }

    private static List<SanctionResponse> reponses(List<Sanction> sanctions, List<ReglementSanction> reglements) {
        Map<UUID, List<ReglementSanction>> parSanction = reglements.stream()
                .sorted(Comparator.comparing(ReglementSanction::getDateReglement)
                        .thenComparing(ReglementSanction::getCreatedAt))
                .collect(Collectors.groupingBy(r -> r.getSanction().getId()));
        return sanctions.stream()
                .map(s -> SanctionResponse.from(s, parSanction.getOrDefault(s.getId(), List.of())))
                .toList();
    }
}
