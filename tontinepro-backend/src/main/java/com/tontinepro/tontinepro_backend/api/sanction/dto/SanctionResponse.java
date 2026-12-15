package com.tontinepro.tontinepro_backend.api.sanction.dto;

import com.tontinepro.tontinepro_backend.domain.sanction.ReglementSanction;
import com.tontinepro.tontinepro_backend.domain.sanction.Sanction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SanctionResponse(
        UUID id,
        UUID membreId,
        String membreNom,
        String membrePrenom,
        String membreMatricule,
        UUID tontineId,
        Sanction.TypeSanction typeSanction,
        BigDecimal montant,
        String motif,
        boolean payee,
        BigDecimal montantPaye,
        BigDecimal resteAPayer,
        List<Reglement> reglements,
        UUID referenceId,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public record Reglement(UUID id, BigDecimal montant, LocalDate dateReglement) {
        static Reglement from(ReglementSanction r) {
            return new Reglement(r.getId(), r.getMontant(), r.getDateReglement());
        }
    }

    /** {@code reglements} : les règlements de cette sanction (vide si aucun). */
    public static SanctionResponse from(Sanction s, List<ReglementSanction> reglements) {
        BigDecimal paye = reglements.stream()
                .map(ReglementSanction::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reste = s.getMontant().subtract(paye).max(BigDecimal.ZERO);
        return new SanctionResponse(
                s.getId(),
                s.getMembre().getId(),
                s.getMembre().getNom(),
                s.getMembre().getPrenom(),
                s.getMembre().getMatricule(),
                s.getTontine().getId(),
                s.getTypeSanction(),
                s.getMontant(),
                s.getMotif(),
                s.isPayee(),
                paye,
                reste,
                reglements.stream().map(Reglement::from).toList(),
                s.getReferenceId(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }
}
