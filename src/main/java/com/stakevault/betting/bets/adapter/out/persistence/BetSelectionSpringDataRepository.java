package com.stakevault.betting.bets.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.stakevault.betting.bets.domain.model.BetStatus;

interface BetSelectionSpringDataRepository extends JpaRepository<BetSelectionJpaEntity, UUID> {

	List<BetSelectionJpaEntity> findByBetIdInOrderByBetIdAscPositionAsc(Collection<UUID> betIds);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("DELETE FROM BetSelectionJpaEntity s WHERE s.betId = :betId")
	void deleteByBetId(@Param("betId") UUID betId);

	@Modifying
	@Query("UPDATE BetSelectionJpaEntity s SET s.status = :status WHERE s.betId = :betId")
	int updateStatus(@Param("betId") UUID betId, @Param("status") BetStatus status);
}
