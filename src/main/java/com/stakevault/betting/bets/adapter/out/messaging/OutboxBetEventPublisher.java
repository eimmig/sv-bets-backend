package com.stakevault.betting.bets.adapter.out.messaging;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.stakevault.betting.bets.config.TenantContextHolder;
import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.BetResult;
import com.stakevault.betting.bets.domain.model.PlayType;
import com.stakevault.betting.bets.domain.port.out.BetEventPublisher;

import tools.jackson.databind.ObjectMapper;

@Component
public class OutboxBetEventPublisher implements BetEventPublisher {

	private static final String ROUTING_KEY_BET_CREATED = "bet.created";
	private static final String ROUTING_KEY_BET_SETTLED = "bet.settled";

	private final OutboxEventSpringDataRepository repository;
	private final ObjectMapper objectMapper;
	private final boolean selectionsContract;

	public OutboxBetEventPublisher(OutboxEventSpringDataRepository repository, ObjectMapper objectMapper,
			@Value("${bets.multiple-selections.enabled:false}") boolean selectionsContract) {
		this.repository = repository;
		this.objectMapper = objectMapper;
		this.selectionsContract = selectionsContract;
	}

	@Override
	public void publishCreated(Bet bet, BetDimensionNames dimensionNames) {
		boolean v2 = usesSelectionsContract(bet);
		Object payload = v2 ? BetCreatedV2Payload.from(bet, dimensionNames) : BetCreatedPayload.from(bet, dimensionNames);
		BetEventEnvelope<Object> envelope = new BetEventEnvelope<>(UUID.randomUUID(), "BetCreated", v2 ? 2 : 1,
				Instant.now(), TenantContextHolder.current().slug(), bet.createdByUserId(), payload);
		store(ROUTING_KEY_BET_CREATED, envelope, bet.id());
	}

	@Override
	public void publishSettled(Bet bet, BetResult result, BetDimensionNames dimensionNames) {
		boolean v2 = usesSelectionsContract(bet);
		Object payload = v2 ? BetSettledV2Payload.from(bet, result, dimensionNames)
				: BetSettledPayload.from(bet, result, dimensionNames);
		BetEventEnvelope<Object> envelope = new BetEventEnvelope<>(UUID.randomUUID(), "BetSettled", v2 ? 2 : 1,
				Instant.now(), TenantContextHolder.current().slug(), result.settledByUserId(), payload);
		store(ROUTING_KEY_BET_SETTLED, envelope, bet.id());
	}

	private boolean usesSelectionsContract(Bet bet) {
		return selectionsContract || bet.playType() == PlayType.MULTIPLE;
	}

	private void store(String routingKey, BetEventEnvelope<?> envelope, UUID betId) {
		String payload = objectMapper.writeValueAsString(envelope);
		repository.save(new OutboxEventJpaEntity(routingKey, payload, envelope.tenantId(), betId, envelope.occurredAt()));
	}
}
