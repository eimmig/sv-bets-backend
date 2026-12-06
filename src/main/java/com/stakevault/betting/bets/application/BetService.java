package com.stakevault.betting.bets.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.BetFilter;
import com.stakevault.betting.bets.domain.model.BetNotFoundException;
import com.stakevault.betting.bets.domain.model.BetResult;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BettingHouseNotFoundException;
import com.stakevault.betting.bets.domain.model.PagedResult;
import com.stakevault.betting.bets.domain.model.PlayType;
import com.stakevault.betting.bets.domain.model.SelectionNames;
import com.stakevault.betting.bets.domain.model.SelectionsRequiredException;
import com.stakevault.betting.bets.domain.model.InvalidOddException;
import com.stakevault.betting.bets.domain.model.InvalidStakeException;
import com.stakevault.betting.bets.domain.model.InvalidStatusTransitionException;
import com.stakevault.betting.bets.domain.model.LeagueNotFoundException;
import com.stakevault.betting.bets.domain.model.Market;
import com.stakevault.betting.bets.domain.model.MarketNotFoundException;
import com.stakevault.betting.bets.domain.model.MultipleSelectionsDisabledException;
import com.stakevault.betting.bets.domain.model.SportNotFoundException;
import com.stakevault.betting.bets.domain.model.TeamNotFoundException;
import com.stakevault.betting.bets.domain.model.TipsterNotFoundException;
import com.stakevault.betting.bets.domain.model.BetConcurrentlyModifiedException;
import com.stakevault.betting.bets.domain.port.in.BetCreationResult;
import com.stakevault.betting.bets.domain.port.in.BetDetails;
import com.stakevault.betting.bets.domain.port.in.BetUseCase;
import com.stakevault.betting.bets.domain.port.in.CreateBetCommand;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;
import com.stakevault.betting.bets.domain.port.in.UpdateBetCommand;
import com.stakevault.betting.bets.domain.port.out.BetEventPublisher;
import com.stakevault.betting.bets.domain.port.out.BetRepository;
import com.stakevault.betting.bets.domain.port.out.BetResultRepository;
import com.stakevault.betting.bets.domain.port.out.BettingHouseRepository;
import com.stakevault.betting.bets.domain.port.out.LeagueRepository;
import com.stakevault.betting.bets.domain.port.out.MarketRepository;
import com.stakevault.betting.bets.domain.port.out.SportRepository;
import com.stakevault.betting.bets.domain.port.out.TeamRepository;
import com.stakevault.betting.bets.domain.port.out.TipsterRepository;

@Service
public class BetService implements BetUseCase {

	private final BetRepository betRepository;
	private final BetResultRepository betResultRepository;
	private final BettingHouseRepository bettingHouseRepository;
	private final SportRepository sportRepository;
	private final LeagueRepository leagueRepository;
	private final MarketRepository marketRepository;
	private final TipsterRepository tipsterRepository;
	private final TeamRepository teamRepository;
	private final BetEventPublisher betEventPublisher;
	private final TransactionTemplate transactionTemplate;
	private final boolean multipleSelectionsEnabled;

	public BetService(BetRepository betRepository, BetResultRepository betResultRepository,
			BettingHouseRepository bettingHouseRepository, SportRepository sportRepository,
			LeagueRepository leagueRepository, MarketRepository marketRepository, TipsterRepository tipsterRepository,
			TeamRepository teamRepository, BetEventPublisher betEventPublisher,
			TransactionTemplate transactionTemplate,
			@Value("${bets.multiple-selections.enabled:false}") boolean multipleSelectionsEnabled) {
		this.betRepository = betRepository;
		this.betResultRepository = betResultRepository;
		this.bettingHouseRepository = bettingHouseRepository;
		this.sportRepository = sportRepository;
		this.leagueRepository = leagueRepository;
		this.marketRepository = marketRepository;
		this.tipsterRepository = tipsterRepository;
		this.teamRepository = teamRepository;
		this.betEventPublisher = betEventPublisher;
		this.transactionTemplate = transactionTemplate;
		this.multipleSelectionsEnabled = multipleSelectionsEnabled;
	}

	@Override
	public BetCreationResult create(CreateBetCommand command) {
		if (command.idempotencyKey() != null) {
			var existing = betRepository.findByIdempotencyKey(command.idempotencyKey());
			if (existing.isPresent()) {
				return new BetCreationResult(existing.get(), false);
			}
		}

		BetDetails d = command.details();
		validateTicketReferences(d.bettingHouseId(), d.tipsterId());
		validateBusinessRules(d.stake(), d.odd());
		List<BetSelection> selections = buildSelections(d.selections(), BetStatus.PENDING, 1);

		Bet bet = new Bet(UUID.randomUUID(), d.bettingHouseId(), d.tipsterId(), command.callerId(), d.ticketNumber(),
				d.description(), d.betType(), d.stake(), d.odd(), BetStatus.PENDING,
				d.betDate() == null ? Instant.now() : d.betDate(), command.idempotencyKey(), selections);

		try {
			return Objects.requireNonNull(transactionTemplate.execute(status -> {
				Bet saved = betRepository.save(bet);
				betEventPublisher.publishCreated(saved, resolveDimensionNames(saved));
				return new BetCreationResult(saved, true);
			}));
		} catch (DataIntegrityViolationException e) {
			if (command.idempotencyKey() == null) {
				throw e;
			}
			return betRepository.findByIdempotencyKey(command.idempotencyKey())
					.map(found -> new BetCreationResult(found, false))
					.orElseThrow();
		}
	}

	@Override
	public Bet findById(UUID id) {
		return betRepository.findById(id).orElseThrow(() -> new BetNotFoundException(id));
	}

	@Override
	@Transactional
	public Bet updateStatus(UUID id, BetStatus newStatus, UUID settledByUserId) {
		if (newStatus == BetStatus.PENDING || !betRepository.transitionStatus(id, BetStatus.PENDING, newStatus)) {
			Bet current = findById(id);
			throw new InvalidStatusTransitionException(current.status(), newStatus);
		}

		Bet settled = findById(id);
		if (settled.playType() == PlayType.SINGLE) {
			betRepository.updateSelectionStatus(id, newStatus);
			settled = settled.withSelections(List.of(settled.firstSelection().withStatus(newStatus)));
		}
		BigDecimal profit = computeProfit(settled, newStatus);
		BetResult result = betResultRepository.save(new BetResult(UUID.randomUUID(), id, settledByUserId, profit,
				Instant.now()));
		betEventPublisher.publishSettled(settled, result, resolveDimensionNames(settled));
		return settled;
	}

	@Override
	@Transactional
	public Bet update(UUID id, UpdateBetCommand command) {
		Bet current = findById(id);

		BetDetails d = command.details();
		validateTicketReferences(d.bettingHouseId(), d.tipsterId());
		validateBusinessRules(d.stake(), d.odd());
		List<SelectionDetails> details = d.flatFormat() ? keepSelectionDetails(current, d.selections().getFirst())
				: d.selections();
		BetStatus selectionStatus = details.size() == 1 ? command.status() : BetStatus.PENDING;
		List<BetSelection> selections = buildSelections(details, selectionStatus, current.selections().size());

		boolean wasPending = current.status() == BetStatus.PENDING;
		boolean staysPending = command.status() == BetStatus.PENDING;
		if (wasPending != staysPending) {
			throw new InvalidStatusTransitionException(current.status(), command.status());
		}

		Bet updated = new Bet(id, d.bettingHouseId(), d.tipsterId(), current.createdByUserId(), d.ticketNumber(),
				d.description(), d.betType(), d.stake(), d.odd(), command.status(), d.betDate(),
				current.idempotencyKey(), selections);

		if (betRepository.updateFields(updated, current.status()) == 0) {
			throw new BetConcurrentlyModifiedException(id);
		}

		if (staysPending) {
			betEventPublisher.publishCreated(updated, resolveDimensionNames(updated));
			return updated;
		}

		BetResult existingResult = betResultRepository.findByBetId(id).orElseThrow();
		BigDecimal profit = computeProfit(updated, updated.status());
		betResultRepository.updateProfit(id, profit);
		BetResult updatedResult = new BetResult(existingResult.id(), id, existingResult.settledByUserId(), profit,
				existingResult.settledAt());
		betEventPublisher.publishSettled(updated, updatedResult, resolveDimensionNames(updated));
		return updated;
	}

	@Override
	public PagedResult<Bet> list(BetFilter filter, int page, int size) {
		return betRepository.findFiltered(filter, page, size);
	}

	private BigDecimal computeProfit(Bet bet, BetStatus status) {
		return switch (status) {
			case WON -> bet.stake().multiply(bet.odd()).subtract(bet.stake());
			case LOST -> bet.stake().negate();
			case VOID -> BigDecimal.ZERO;
			case PENDING -> throw new IllegalStateException("pending is not a settlement status");
		};
	}

	private BetDimensionNames resolveDimensionNames(Bet bet) {
		String bettingHouseName = bettingHouseRepository.findById(bet.bettingHouseId())
				.orElseThrow(() -> new BettingHouseNotFoundException(bet.bettingHouseId())).name();
		String tipsterName = bet.tipsterId() == null ? null : tipsterRepository.findById(bet.tipsterId())
				.orElseThrow(() -> new TipsterNotFoundException(bet.tipsterId())).name();
		return new BetDimensionNames(bettingHouseName, tipsterName,
				bet.selections().stream().map(this::resolveSelectionNames).toList());
	}

	private SelectionNames resolveSelectionNames(BetSelection selection) {
		String sportName = sportRepository.findById(selection.sportId())
				.orElseThrow(() -> new SportNotFoundException(selection.sportId())).name();
		String leagueName = leagueRepository.findById(selection.leagueId())
				.orElseThrow(() -> new LeagueNotFoundException(selection.leagueId())).name();
		Market market = marketRepository.findById(selection.marketId())
				.orElseThrow(() -> new MarketNotFoundException(selection.marketId()));
		String team1Name = selection.team1Id() == null ? null : teamRepository.findById(selection.team1Id())
				.orElseThrow(() -> new TeamNotFoundException(selection.team1Id())).name();
		String team2Name = selection.team2Id() == null ? null : teamRepository.findById(selection.team2Id())
				.orElseThrow(() -> new TeamNotFoundException(selection.team2Id())).name();
		return new SelectionNames(sportName, leagueName, market.name(), market.kind(), team1Name, team2Name);
	}

	private void validateTicketReferences(UUID bettingHouseId, UUID tipsterId) {
		if (!bettingHouseRepository.existsById(bettingHouseId)) {
			throw new BettingHouseNotFoundException(bettingHouseId);
		}
		if (tipsterId != null && !tipsterRepository.existsById(tipsterId)) {
			throw new TipsterNotFoundException(tipsterId);
		}
	}

	private static List<SelectionDetails> keepSelectionDetails(Bet current, SelectionDetails flat) {
		if (current.playType() == PlayType.MULTIPLE) {
			throw new SelectionsRequiredException(current.id());
		}
		BetSelection existing = current.firstSelection();
		if (!existing.marketId().equals(flat.marketId())) {
			return List.of(flat);
		}
		return List.of(new SelectionDetails(flat.sportId(), flat.leagueId(), flat.marketId(), flat.team1Id(),
				flat.team2Id(), existing.pick(), existing.pickText(), existing.line(), existing.odd()));
	}

	private List<BetSelection> buildSelections(List<SelectionDetails> details, BetStatus status,
			int allowedWithoutMultiples) {
		if (details.size() > Math.max(1, allowedWithoutMultiples) && !multipleSelectionsEnabled) {
			throw new MultipleSelectionsDisabledException(details.size());
		}
		List<BetSelection> selections = new ArrayList<>(details.size());
		for (SelectionDetails detail : details) {
			if (!sportRepository.existsById(detail.sportId())) {
				throw new SportNotFoundException(detail.sportId());
			}
			if (!leagueRepository.existsById(detail.leagueId())) {
				throw new LeagueNotFoundException(detail.leagueId());
			}
			Market market = marketRepository.findById(detail.marketId())
					.orElseThrow(() -> new MarketNotFoundException(detail.marketId()));
			if (detail.team1Id() != null && !teamRepository.existsById(detail.team1Id())) {
				throw new TeamNotFoundException(detail.team1Id());
			}
			if (detail.team2Id() != null && !teamRepository.existsById(detail.team2Id())) {
				throw new TeamNotFoundException(detail.team2Id());
			}
			BetSelection selection = new BetSelection(UUID.randomUUID(), selections.size() + 1, detail.sportId(),
					detail.leagueId(), detail.marketId(), detail.team1Id(), detail.team2Id(), detail.pick(),
					detail.pickText(), detail.line(), detail.odd(), status);
			selection.checkAgainst(market.kind());
			selections.add(selection);
		}
		return selections;
	}

	private void validateBusinessRules(BigDecimal stake, BigDecimal odd) {
		if (stake == null || stake.signum() <= 0) {
			throw new InvalidStakeException(stake);
		}
		if (odd == null || odd.compareTo(BigDecimal.ONE) <= 0) {
			throw new InvalidOddException(odd);
		}
	}
}
