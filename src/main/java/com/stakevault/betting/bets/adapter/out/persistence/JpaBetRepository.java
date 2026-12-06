package com.stakevault.betting.bets.adapter.out.persistence;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetFilter;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.PagedResult;
import com.stakevault.betting.bets.domain.port.out.BetRepository;

@Repository
public class JpaBetRepository implements BetRepository {

	private final BetSpringDataRepository jpaRepository;
	private final BetSelectionSpringDataRepository selectionRepository;

	public JpaBetRepository(BetSpringDataRepository jpaRepository,
			BetSelectionSpringDataRepository selectionRepository) {
		this.jpaRepository = jpaRepository;
		this.selectionRepository = selectionRepository;
	}

	@Override
	public Bet save(Bet bet) {
		BetJpaEntity saved = jpaRepository.save(new BetJpaEntity(bet));
		List<BetSelection> selections = saveSelections(bet);
		return toDomain(saved, selections);
	}

	@Override
	public Optional<Bet> findById(UUID id) {
		return jpaRepository.findById(id).map(this::withSelections);
	}

	@Override
	public Optional<Bet> findByIdempotencyKey(String idempotencyKey) {
		return jpaRepository.findByIdempotencyKey(idempotencyKey).map(this::withSelections);
	}

	@Override
	public boolean transitionStatus(UUID id, BetStatus from, BetStatus to) {
		return jpaRepository.transitionStatus(id, from, to) > 0;
	}

	@Override
	public void updateSelectionStatus(UUID betId, BetStatus status) {
		selectionRepository.updateStatus(betId, status);
	}

	@Override
	public int updateFields(Bet updated, BetStatus expectedStatus) {
		int rows = jpaRepository.updateFields(updated, expectedStatus);
		if (rows > 0) {
			selectionRepository.deleteByBetId(updated.id());
			saveSelections(updated);
		}
		return rows;
	}

	@Override
	public PagedResult<Bet> findFiltered(BetFilter filter, int page, int size) {
		Page<BetJpaEntity> result = jpaRepository.findFiltered(filter, PageRequest.of(page, size));
		List<UUID> ids = result.getContent().stream().map(BetJpaEntity::getId).toList();
		Map<UUID, List<BetSelection>> selectionsByBet = ids.isEmpty() ? Map.of()
				: selectionRepository.findByBetIdInOrderByBetIdAscPositionAsc(ids).stream()
						.collect(Collectors.groupingBy(BetSelectionJpaEntity::getBetId,
								Collectors.mapping(BetSelectionJpaEntity::toDomain, Collectors.toList())));
		List<Bet> bets = result.getContent().stream()
				.map(entity -> toDomain(entity, selectionsByBet.get(entity.getId())))
				.toList();
		return new PagedResult<>(bets, result.getNumber(), result.getSize(), result.getTotalElements(),
				result.getTotalPages());
	}

	private List<BetSelection> saveSelections(Bet bet) {
		return selectionRepository
				.saveAll(bet.selections().stream().map(selection -> new BetSelectionJpaEntity(bet.id(), selection))
						.toList())
				.stream()
				.map(BetSelectionJpaEntity::toDomain)
				.toList();
	}

	private Bet withSelections(BetJpaEntity entity) {
		return toDomain(entity, selectionRepository.findByBetIdInOrderByBetIdAscPositionAsc(List.of(entity.getId()))
				.stream()
				.map(BetSelectionJpaEntity::toDomain)
				.toList());
	}

	private static Bet toDomain(BetJpaEntity entity, List<BetSelection> selections) {
		return new Bet(entity.getId(), entity.getBettingHouseId(), entity.getTipsterId(), entity.getCreatedByUserId(),
				entity.getTicketNumber(), entity.getDescription(), entity.getBetType(), entity.getStake(),
				entity.getOdd(), entity.getStatus(), entity.getBetDate(), entity.getIdempotencyKey(), selections);
	}
}
