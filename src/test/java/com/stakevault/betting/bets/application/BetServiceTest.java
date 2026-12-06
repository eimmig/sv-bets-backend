package com.stakevault.betting.bets.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.SelectionNames;
import com.stakevault.betting.bets.domain.model.MarketKind;
import com.stakevault.betting.bets.domain.model.BetResult;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BettingHouse;
import com.stakevault.betting.bets.domain.model.InvalidStatusTransitionException;
import com.stakevault.betting.bets.domain.model.League;
import com.stakevault.betting.bets.domain.model.Market;
import com.stakevault.betting.bets.domain.model.Sport;
import com.stakevault.betting.bets.domain.model.BetConcurrentlyModifiedException;
import com.stakevault.betting.bets.domain.port.in.BetDetails;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;
import com.stakevault.betting.bets.domain.port.in.CreateBetCommand;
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

@ExtendWith(MockitoExtension.class)
class BetServiceTest {

	@Mock
	private BetRepository betRepository;
	@Mock
	private BetResultRepository betResultRepository;
	@Mock
	private BettingHouseRepository bettingHouseRepository;
	@Mock
	private SportRepository sportRepository;
	@Mock
	private LeagueRepository leagueRepository;
	@Mock
	private MarketRepository marketRepository;
	@Mock
	private TipsterRepository tipsterRepository;
	@Mock
	private TeamRepository teamRepository;
	@Mock
	private BetEventPublisher betEventPublisher;

	private BetService service;

	private BetService service() {
		return service(false);
	}

	private BetService service(boolean multipleSelectionsEnabled) {
		return new BetService(betRepository, betResultRepository, bettingHouseRepository, sportRepository,
				leagueRepository, marketRepository, tipsterRepository, teamRepository, betEventPublisher,
				new TransactionTemplate(mock(PlatformTransactionManager.class)), multipleSelectionsEnabled);
	}

	private Bet pendingBet(BigDecimal stake, BigDecimal odd) {
		return new Bet(UUID.randomUUID(), UUID.randomUUID(), null, UUID.randomUUID(), null, null, null, stake, odd, BetStatus.PENDING, Instant.now(), null,
				List.of(new BetSelection(UUID.randomUUID(), 1, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null, null, null, null, null,
						null, BetStatus.PENDING)));
	}

	private Bet settledBet(Bet source, BetStatus status) {
		return new Bet(source.id(), source.bettingHouseId(), null, source.createdByUserId(), null, null, null, source.stake(), source.odd(), status, source.betDate(), null,
				List.of(new BetSelection(UUID.randomUUID(), 1, source.firstSelection().sportId(), source.firstSelection().leagueId(), source.firstSelection().marketId(), null, null, null, null, null,
						null, status)));
	}

	private UpdateBetCommand updateCommand(Bet bet, BigDecimal stake, BigDecimal odd, BetStatus status) {
		return new UpdateBetCommand(new BetDetails(bet.bettingHouseId(), null, null, null, null, stake, odd, bet.betDate(),
						List.of(new SelectionDetails(bet.firstSelection().sportId(), bet.firstSelection().leagueId(), bet.firstSelection().marketId(), null, null, null, null, null, null))), status);
	}

	private void stubReferencesExist() {
		when(bettingHouseRepository.existsById(any())).thenReturn(true);
		when(sportRepository.existsById(any())).thenReturn(true);
		when(leagueRepository.existsById(any())).thenReturn(true);
		lenient().when(marketRepository.findById(any()))
				.thenAnswer(invocation -> Optional.of(new Market(invocation.getArgument(0), "Market")));
	}

	private void stubDimensionNames(Bet bet) {
		when(bettingHouseRepository.findById(bet.bettingHouseId()))
				.thenReturn(Optional.of(new BettingHouse(bet.bettingHouseId(), "House", BigDecimal.ZERO, Instant.now())));
		when(sportRepository.findById(bet.firstSelection().sportId())).thenReturn(Optional.of(new Sport(bet.firstSelection().sportId(), "Sport")));
		when(leagueRepository.findById(bet.firstSelection().leagueId())).thenReturn(Optional.of(new League(bet.firstSelection().leagueId(), "League")));
		when(marketRepository.findById(bet.firstSelection().marketId())).thenReturn(Optional.of(new Market(bet.firstSelection().marketId(), "Market")));
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldReturnExistingBetWhenIdempotencyKeyRacesOnUniqueConstraint() {
		service = service();

		Bet existing = new Bet(UUID.randomUUID(), UUID.randomUUID(), null, UUID.randomUUID(), null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5), BetStatus.PENDING, Instant.now(), "dup-key",
				List.of(new BetSelection(UUID.randomUUID(), 1, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null, null, null, null, null,
						null, BetStatus.PENDING)));

		CreateBetCommand command = new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(existing.bettingHouseId(), null, null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5), Instant.now(),
						List.of(new SelectionDetails(existing.firstSelection().sportId(), existing.firstSelection().leagueId(), existing.firstSelection().marketId(), null, null, null, null, null, null))),
				"dup-key");

		when(betRepository.findByIdempotencyKey("dup-key")).thenReturn(Optional.empty(), Optional.of(existing));
		when(bettingHouseRepository.existsById(any())).thenReturn(true);
		when(sportRepository.existsById(any())).thenReturn(true);
		when(leagueRepository.existsById(any())).thenReturn(true);
		lenient().when(marketRepository.findById(any()))
				.thenAnswer(invocation -> Optional.of(new Market(invocation.getArgument(0), "Market")));
		when(betRepository.save(any())).thenThrow(new DataIntegrityViolationException("duplicate idempotency key"));

		var result = service.create(command);

		assertThat(result.created()).isFalse();
		assertThat(result.bet()).isEqualTo(existing);
		verify(betEventPublisher, never()).publishCreated(any(), any());
	}

	@Test
	void shouldReturnExistingBetWithoutPublishingWhenIdempotencyKeyAlreadyExists() {
		service = service();
		Bet existing = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		CreateBetCommand command = new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(existing.bettingHouseId(), null, null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5), Instant.now(),
						List.of(new SelectionDetails(existing.firstSelection().sportId(), existing.firstSelection().leagueId(), existing.firstSelection().marketId(), null, null, null, null, null, null))),
				"already-used-key");
		when(betRepository.findByIdempotencyKey("already-used-key")).thenReturn(Optional.of(existing));

		var result = service.create(command);

		assertThat(result.created()).isFalse();
		verify(betEventPublisher, never()).publishCreated(any(), any());
	}

	@Test
	void shouldNotSwallowAFailureRecordingTheCreatedEvent() {
		service = service();
		UUID bettingHouseId = UUID.randomUUID();
		UUID sportId = UUID.randomUUID();
		UUID leagueId = UUID.randomUUID();
		UUID marketId = UUID.randomUUID();
		CreateBetCommand command = new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(bettingHouseId, null, null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5), Instant.now(),
						List.of(new SelectionDetails(sportId, leagueId, marketId, null, null, null, null, null, null))),
				null);
		when(bettingHouseRepository.existsById(any())).thenReturn(true);
		when(sportRepository.existsById(any())).thenReturn(true);
		when(leagueRepository.existsById(any())).thenReturn(true);
		when(bettingHouseRepository.findById(bettingHouseId))
				.thenReturn(Optional.of(new BettingHouse(bettingHouseId, "House", BigDecimal.ZERO, Instant.now())));
		when(sportRepository.findById(sportId)).thenReturn(Optional.of(new Sport(sportId, "Sport")));
		when(leagueRepository.findById(leagueId)).thenReturn(Optional.of(new League(leagueId, "League")));
		when(marketRepository.findById(marketId)).thenReturn(Optional.of(new Market(marketId, "Market")));
		when(betRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		doThrow(new IllegalStateException("outbox unavailable")).when(betEventPublisher)
				.publishCreated(any(), any());

		assertThatThrownBy(() -> service.create(command)).isInstanceOf(IllegalStateException.class)
				.hasMessage("outbox unavailable");
	}

	@Test
	void shouldPublishCreatedEventOnceForANewBet() {
		service = service();
		UUID bettingHouseId = UUID.randomUUID();
		UUID sportId = UUID.randomUUID();
		UUID leagueId = UUID.randomUUID();
		UUID marketId = UUID.randomUUID();
		CreateBetCommand command = new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(bettingHouseId, null, null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5), Instant.now(),
						List.of(new SelectionDetails(sportId, leagueId, marketId, null, null, null, null, null, null))),
				null);
		when(bettingHouseRepository.existsById(any())).thenReturn(true);
		when(sportRepository.existsById(any())).thenReturn(true);
		when(leagueRepository.existsById(any())).thenReturn(true);
		when(bettingHouseRepository.findById(bettingHouseId))
				.thenReturn(Optional.of(new BettingHouse(bettingHouseId, "House", BigDecimal.ZERO, Instant.now())));
		when(sportRepository.findById(sportId)).thenReturn(Optional.of(new Sport(sportId, "Sport")));
		when(leagueRepository.findById(leagueId)).thenReturn(Optional.of(new League(leagueId, "League")));
		when(marketRepository.findById(marketId)).thenReturn(Optional.of(new Market(marketId, "Market")));
		when(betRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		var result = service.create(command);

		assertThat(result.created()).isTrue();
		verify(betEventPublisher).publishCreated(result.bet(),
				new BetDimensionNames("House", null,
						List.of(new SelectionNames("Sport", "League", "Market", MarketKind.OTHER, null, null))));
	}

	@Test
	void shouldComputeProfitAsStakeTimesOddMinusStakeWhenWon() {
		service = service();
		Bet bet = pendingBet(BigDecimal.valueOf(100), BigDecimal.valueOf(2.5));
		UUID settledByUserId = UUID.randomUUID();
		when(betRepository.transitionStatus(bet.id(), BetStatus.PENDING, BetStatus.WON)).thenReturn(true);
		when(betRepository.findById(bet.id())).thenReturn(Optional.of(bet));
		stubDimensionNames(bet);

		service.updateStatus(bet.id(), BetStatus.WON, settledByUserId);

		ArgumentCaptor<BetResult> captor = ArgumentCaptor.forClass(BetResult.class);
		verify(betResultRepository).save(captor.capture());
		assertThat(captor.getValue().profit()).isEqualByComparingTo("150");
		assertThat(captor.getValue().settledByUserId()).isEqualTo(settledByUserId);
		assertThat(captor.getValue().betId()).isEqualTo(bet.id());
	}

	@Test
	void shouldComputeProfitAsNegativeStakeWhenLost() {
		service = service();
		Bet bet = pendingBet(BigDecimal.valueOf(100), BigDecimal.valueOf(2.5));
		when(betRepository.transitionStatus(bet.id(), BetStatus.PENDING, BetStatus.LOST)).thenReturn(true);
		when(betRepository.findById(bet.id())).thenReturn(Optional.of(bet));
		stubDimensionNames(bet);

		service.updateStatus(bet.id(), BetStatus.LOST, UUID.randomUUID());

		ArgumentCaptor<BetResult> captor = ArgumentCaptor.forClass(BetResult.class);
		verify(betResultRepository).save(captor.capture());
		assertThat(captor.getValue().profit()).isEqualByComparingTo("-100");
	}

	@Test
	void shouldComputeZeroProfitWhenVoid() {
		service = service();
		Bet bet = pendingBet(BigDecimal.valueOf(100), BigDecimal.valueOf(2.5));
		when(betRepository.transitionStatus(bet.id(), BetStatus.PENDING, BetStatus.VOID)).thenReturn(true);
		when(betRepository.findById(bet.id())).thenReturn(Optional.of(bet));
		stubDimensionNames(bet);

		service.updateStatus(bet.id(), BetStatus.VOID, UUID.randomUUID());

		ArgumentCaptor<BetResult> captor = ArgumentCaptor.forClass(BetResult.class);
		verify(betResultRepository).save(captor.capture());
		assertThat(captor.getValue().profit()).isEqualByComparingTo("0");
	}

	@Test
	void shouldRejectTransitionWithoutSavingResultWhenAtomicUpdateLosesTheRace() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(2));
		Bet alreadySettled = new Bet(bet.id(), bet.bettingHouseId(), null, bet.createdByUserId(), null, null, null, bet.stake(), bet.odd(), BetStatus.WON, bet.betDate(), null,
				List.of(new BetSelection(UUID.randomUUID(), 1, bet.firstSelection().sportId(), bet.firstSelection().leagueId(), bet.firstSelection().marketId(), null, null, null, null, null,
						null, BetStatus.WON)));
		UUID betId = bet.id();
		UUID settledByUserId = UUID.randomUUID();
		when(betRepository.transitionStatus(betId, BetStatus.PENDING, BetStatus.LOST)).thenReturn(false);
		when(betRepository.findById(betId)).thenReturn(Optional.of(alreadySettled));

		assertThatThrownBy(() -> service.updateStatus(betId, BetStatus.LOST, settledByUserId))
				.isInstanceOf(InvalidStatusTransitionException.class);

		verify(betResultRepository, never()).save(any());
		verify(betEventPublisher, never()).publishSettled(any(), any(), any());
	}

	@Test
	void shouldPublishSettledEventOnceForASuccessfulSettlement() {
		service = service();
		Bet bet = pendingBet(BigDecimal.valueOf(100), BigDecimal.valueOf(2.5));
		UUID settledByUserId = UUID.randomUUID();
		when(betRepository.transitionStatus(bet.id(), BetStatus.PENDING, BetStatus.WON)).thenReturn(true);
		when(betRepository.findById(bet.id())).thenReturn(Optional.of(bet));
		when(betResultRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		stubDimensionNames(bet);

		service.updateStatus(bet.id(), BetStatus.WON, settledByUserId);

		ArgumentCaptor<BetResult> captor = ArgumentCaptor.forClass(BetResult.class);
		Bet expected = bet.withSelections(List.of(bet.firstSelection().withStatus(BetStatus.WON)));
		verify(betRepository).updateSelectionStatus(bet.id(), BetStatus.WON);
		verify(betEventPublisher).publishSettled(eq(expected), captor.capture(),
				eq(new BetDimensionNames("House", null,
						List.of(new SelectionNames("Sport", "League", "Market", MarketKind.OTHER, null, null)))));
		assertThat(captor.getValue().settledByUserId()).isEqualTo(settledByUserId);
	}

	@Test
	void shouldRejectTransitionToPendingWithoutCallingRepository() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(2));
		UUID betId = bet.id();
		UUID settledByUserId = UUID.randomUUID();
		when(betRepository.findById(betId)).thenReturn(Optional.of(bet));

		assertThatThrownBy(() -> service.updateStatus(betId, BetStatus.PENDING, settledByUserId))
				.isInstanceOf(InvalidStatusTransitionException.class);

		verify(betRepository, never()).transitionStatus(any(), any(), any());
	}

	@Test
	void shouldUpdateFieldsAndRepublishCreatedWhenStayingPending() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		UpdateBetCommand command = updateCommand(bet, BigDecimal.valueOf(20), BigDecimal.valueOf(2),
				BetStatus.PENDING);
		when(betRepository.findById(bet.id())).thenReturn(Optional.of(bet));
		stubReferencesExist();
		when(betRepository.updateFields(any(), eq(BetStatus.PENDING))).thenReturn(1);
		stubDimensionNames(bet);

		Bet result = service.update(bet.id(), command);

		assertThat(result.stake()).isEqualByComparingTo("20");
		assertThat(result.odd()).isEqualByComparingTo("2");
		assertThat(result.status()).isEqualTo(BetStatus.PENDING);
		verify(betEventPublisher).publishCreated(eq(result), any());
		verify(betEventPublisher, never()).publishSettled(any(), any(), any());
		verify(betResultRepository, never()).updateProfit(any(), any());
	}

	@Test
	void shouldStillEditAnExistingMultipleWhileMultiplesAreDisabled() {
		service = service(false);
		Bet single = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(3));
		BetSelection leg = single.firstSelection();
		Bet multiple = single.withSelections(List.of(leg, new BetSelection(UUID.randomUUID(), 2, leg.sportId(),
				leg.leagueId(), leg.marketId(), null, null, null, null, null, null, BetStatus.PENDING)));
		SelectionDetails detail = new SelectionDetails(leg.sportId(), leg.leagueId(), leg.marketId(), null, null, null,
				null, null, null);
		UpdateBetCommand command = new UpdateBetCommand(new BetDetails(multiple.bettingHouseId(), null, null, null,
				null, BigDecimal.valueOf(20), multiple.odd(), multiple.betDate(), List.of(detail, detail)),
				BetStatus.PENDING);
		when(betRepository.findById(multiple.id())).thenReturn(Optional.of(multiple));
		stubReferencesExist();
		when(betRepository.updateFields(any(), eq(BetStatus.PENDING))).thenReturn(1);
		stubDimensionNames(multiple);

		Bet result = service.update(multiple.id(), command);

		assertThat(result.selections()).hasSize(2);
		assertThat(result.stake()).isEqualByComparingTo("20");
	}

	@Test
	void shouldNotTreatAnIntegrityFailureWithoutIdempotencyKeyAsAReplay() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		CreateBetCommand command = new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(bet.bettingHouseId(), null, null, null, null, BigDecimal.TEN, BigDecimal.valueOf(1.5),
						Instant.now(), List.of(new SelectionDetails(bet.firstSelection().sportId(),
								bet.firstSelection().leagueId(), bet.firstSelection().marketId(), null, null, null,
								null, null, null))),
				null);
		stubReferencesExist();
		when(betRepository.save(any())).thenThrow(new DataIntegrityViolationException("check violated"));

		assertThatThrownBy(() -> service.create(command)).isInstanceOf(DataIntegrityViolationException.class);
		verify(betRepository, never()).findByIdempotencyKey(any());
	}

	@Test
	void shouldRejectUpdateFromPendingToSettledStatus() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		UpdateBetCommand command = updateCommand(bet, bet.stake(), bet.odd(), BetStatus.WON);
		UUID id = bet.id();
		when(betRepository.findById(id)).thenReturn(Optional.of(bet));
		stubReferencesExist();

		assertThatThrownBy(() -> service.update(id, command)).isInstanceOf(InvalidStatusTransitionException.class);

		verify(betRepository, never()).updateFields(any(), any());
	}

	@Test
	void shouldRejectUpdateFromSettledToPendingStatus() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		Bet settled = settledBet(bet, BetStatus.WON);
		UpdateBetCommand command = updateCommand(settled, settled.stake(), settled.odd(), BetStatus.PENDING);
		UUID id = settled.id();
		when(betRepository.findById(id)).thenReturn(Optional.of(settled));
		stubReferencesExist();

		assertThatThrownBy(() -> service.update(id, command)).isInstanceOf(InvalidStatusTransitionException.class);

		verify(betRepository, never()).updateFields(any(), any());
	}

	@Test
	void shouldCorrectSettledBetProfitAndRepublishSettled() {
		service = service();
		Bet bet = pendingBet(BigDecimal.valueOf(100), BigDecimal.valueOf(2));
		Bet settled = settledBet(bet, BetStatus.WON);
		UUID settledByUserId = UUID.randomUUID();
		Instant settledAt = Instant.now();
		BetResult existingResult = new BetResult(UUID.randomUUID(), settled.id(), settledByUserId,
				BigDecimal.valueOf(100), settledAt);
		UpdateBetCommand command = updateCommand(settled, BigDecimal.valueOf(200), BigDecimal.valueOf(3),
				BetStatus.WON);
		when(betRepository.findById(settled.id())).thenReturn(Optional.of(settled));
		stubReferencesExist();
		when(betRepository.updateFields(any(), eq(BetStatus.WON))).thenReturn(1);
		when(betResultRepository.findByBetId(settled.id())).thenReturn(Optional.of(existingResult));
		stubDimensionNames(settled);

		service.update(settled.id(), command);

		verify(betResultRepository).updateProfit(settled.id(), BigDecimal.valueOf(400));
		ArgumentCaptor<BetResult> captor = ArgumentCaptor.forClass(BetResult.class);
		verify(betEventPublisher).publishSettled(any(), captor.capture(), any());
		assertThat(captor.getValue().profit()).isEqualByComparingTo("400");
		assertThat(captor.getValue().settledByUserId()).isEqualTo(settledByUserId);
		assertThat(captor.getValue().settledAt()).isEqualTo(settledAt);
	}

	@Test
	void shouldThrowConcurrentlyModifiedWhenUpdateFieldsLosesTheRace() {
		service = service();
		Bet bet = pendingBet(BigDecimal.TEN, BigDecimal.valueOf(1.5));
		UpdateBetCommand command = updateCommand(bet, bet.stake(), bet.odd(), BetStatus.PENDING);
		UUID id = bet.id();
		when(betRepository.findById(id)).thenReturn(Optional.of(bet));
		stubReferencesExist();
		when(betRepository.updateFields(any(), eq(BetStatus.PENDING))).thenReturn(0);

		assertThatThrownBy(() -> service.update(id, command)).isInstanceOf(BetConcurrentlyModifiedException.class);

		verify(betEventPublisher, never()).publishCreated(any(), any());
	}
}
