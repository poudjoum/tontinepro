package com.tontinepro.tontinepro_backend.domain.compterendu;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface CompteRenduSeanceRepository extends JpaRepository<CompteRenduSeance, UUID> {

    List<CompteRenduSeance> findAllByTontineIdOrderByDateSeanceDesc(UUID tontineId);

    boolean existsByTontineIdAndDateSeance(UUID tontineId, LocalDate dateSeance);

    boolean existsByTontineIdAndDateSeanceAndIdNot(UUID tontineId, LocalDate dateSeance, UUID id);
}
