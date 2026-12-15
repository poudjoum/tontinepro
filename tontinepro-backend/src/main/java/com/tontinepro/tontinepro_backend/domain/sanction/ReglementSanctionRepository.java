package com.tontinepro.tontinepro_backend.domain.sanction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReglementSanctionRepository extends JpaRepository<ReglementSanction, UUID> {

    List<ReglementSanction> findAllBySanctionIdOrderByDateReglementAscCreatedAtAsc(UUID sanctionId);

    List<ReglementSanction> findAllBySanctionTontineId(UUID tontineId);

    List<ReglementSanction> findAllBySanctionMembreId(UUID membreId);
}
