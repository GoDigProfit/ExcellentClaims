package su.nightexpress.excellentclaims.gdp.rent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import su.nightexpress.excellentclaims.gdp.ClaimKey;
import su.nightexpress.excellentclaims.gdp.rent.RuleRequest.State;

class RentTest {

    private static final UUID         RENTER   = new UUID(0, 1);
    private static final long         DAY      = TimeUnit.DAYS.toMillis(1);
    private static final long         START    = 1000 * DAY;
    private static final RentTerms    TERMS    = new RentTerms(100, 10, RentPeriod.DAY);
    private static final RentSettings SETTINGS = new RentSettings("vault", 1, 7, 3, 3);

    private static RentContract contract() {
        return RentContract.start(RENTER, START, RentPeriod.DAY, Map.of());
    }

    private static ChunkRent rent(long changedAt, RentContract contract) {
        return new ChunkRent(new RentKey(new ClaimKey("lands", "minecraft:overworld", "a"), 1, 2), TERMS, changedAt,
            contract);
    }

    @Test
    void theFirstRentIsDueAfterOnePeriod() {
        assertFalse(contract().isDue(START + DAY - 1));
        assertTrue(contract().isDue(START + DAY));
    }

    @Test
    void aPaymentCoversOnePeriodEvenWhenItIsLate() {
        RentContract paid = contract().paid(START + DAY + 500, 10, RentPeriod.DAY);

        assertEquals(START + 2 * DAY, paid.nextPaymentAt());
        assertEquals(START + DAY + 500, paid.lastPaymentAt());
        assertEquals(10, paid.lastPaymentAmount());
    }

    @Test
    void onlyOneRentIsDueAfterTheServerWasOff() {
        long now = START + 10 * DAY;
        RentContract contract = contract().skipMissed(now, RentPeriod.DAY);

        assertTrue(contract.isDue(now));
        assertFalse(contract.paid(now, 10, RentPeriod.DAY).isDue(now));
        assertEquals(contract(), contract().skipMissed(START + DAY + 1, RentPeriod.DAY));
    }

    @Test
    void someoneWhoIsLateOwesEveryPeriod() {
        long now = START + 3 * DAY;
        RentContract late = contract().unpaid();
        assertEquals(late, late.skipMissed(now, RentPeriod.DAY));

        RentContract first = late.paid(now, 10, RentPeriod.DAY);
        RentContract second = first.paid(now, 10, RentPeriod.DAY);
        RentContract third = second.paid(now, 10, RentPeriod.DAY);
        assertTrue(first.late());
        assertTrue(second.late());
        assertFalse(third.late());
        assertEquals(START + 4 * DAY, third.nextPaymentAt());
    }

    @Test
    void aRenterLosesTheChunkOnlyWhenLateForTooLong() {
        long end = START + DAY + SETTINGS.lateMillis();

        assertFalse(contract().isLost(end, SETTINGS.lateMillis()));
        assertFalse(contract().unpaid().isLost(end - 1, SETTINGS.lateMillis()));
        assertTrue(contract().unpaid().isLost(end, SETTINGS.lateMillis()));
    }

    @Test
    void termsAreFixedForSomeDays() {
        assertEquals(0, rent(START, null).termsFixedUntil(SETTINGS));
        assertEquals(START + 7 * DAY, rent(START - 1, contract()).termsFixedUntil(SETTINGS));
        assertEquals(START + 7 * DAY, rent(START + DAY, contract()).termsFixedUntil(SETTINGS));
        assertEquals(START + 11 * DAY, rent(START + 8 * DAY, contract()).termsFixedUntil(SETTINGS));
    }

    @Test
    void knowsWhenTheNextRentIsAnotherOne() {
        RentContract paid = contract().paid(START + 9 * DAY, 10, RentPeriod.DAY);

        assertFalse(rent(START - 1, contract()).hasNewTerms());
        assertTrue(rent(START + 8 * DAY, contract()).hasNewTerms());
        assertFalse(rent(START + 8 * DAY, paid).hasNewTerms());
    }

    @Test
    void ownersOnlyChooseLongEnoughPeriods() {
        assertEquals(List.of(RentPeriod.DAY, RentPeriod.WEEK, RentPeriod.MONTH), SETTINGS.periods());
        assertEquals(List.of(RentPeriod.WEEK, RentPeriod.MONTH), new RentSettings("", 2, 0, 0, 0).periods());
        assertEquals(List.of(RentPeriod.MONTH), new RentSettings("", 99, 0, 0, 0).periods());
    }

    @Test
    void readsPrices() {
        assertEquals(OptionalDouble.of(12.35), RentTerms.parsePrice(" 12,345 "));
        assertEquals(OptionalDouble.of(0), RentTerms.parsePrice("0"));
        for (String text : new String[]{null, "", "-1", "NaN", "abc", "1e99"}) {
            assertTrue(RentTerms.parsePrice(text).isEmpty(), text);
        }
    }

    private static final UUID OWNER = new UUID(0, 2);

    @Test
    void theRenterAnswersEachRuleOnItsOwn() {
        Map<String, String> land = Map.of("a", "true", "b", "true");
        RentContract asked = contract().unpaid().ask(OWNER, START, List.of("a", "b"), land);
        assertEquals(2, asked.waitingRequests().size());
        assertEquals(Map.of(), asked.rules());

        RentContract accepted = asked.answer(RENTER, START + 1, asked.requests().subList(0, 1), State.ACCEPTED);
        assertEquals(Map.of("a", "true"), accepted.rules());
        assertTrue(accepted.late());
        assertEquals(RENTER, accepted.requests().getFirst().answeredBy());
        assertEquals(List.of("b"), accepted.waitingRequests().stream().map(RuleRequest::rule).toList());

        RentContract refused = accepted.answer(RENTER, START + 2, accepted.waitingRequests(), State.REFUSED);
        assertEquals(Map.of("a", "true"), refused.rules());
        assertEquals(List.of(State.ACCEPTED, State.REFUSED), refused.requests().stream().map(RuleRequest::state).toList());
    }

    @Test
    void acceptingTheDefaultValueRemovesTheRule() {
        RentContract contract = RentContract.start(RENTER, START, RentPeriod.DAY, Map.of("a", "true"));
        RentContract asked = contract.ask(OWNER, START, contract.rulesToAsk(Map.of()), Map.of());

        assertEquals("true", asked.requests().getFirst().oldValue());
        assertEquals(Map.of(), asked.answer(RENTER, START, asked.requests(), State.ACCEPTED).rules());
    }

    @Test
    void theOwnerOnlyAsksForWhatIsNew() {
        Map<String, String> land = Map.of("a", "true");
        RentContract asked = contract().ask(OWNER, START, contract().rulesToAsk(land), land);
        assertEquals(List.of(), asked.rulesToAsk(land));

        RentContract refused = asked.answer(RENTER, START, asked.requests(), State.REFUSED);
        assertEquals(List.of(), refused.rulesToAsk(land));
        assertTrue(refused.canAskAgain(refused.requests().getFirst(), land));
        assertFalse(refused.canAskAgain(refused.requests().getFirst(), Map.of("a", "1")));

        RentContract takenBack = asked.answer(OWNER, START, asked.requests(), State.TAKEN_BACK);
        assertEquals(List.of("a"), takenBack.rulesToAsk(land));
    }

    @Test
    void aNewerRequestReplacesTheOneThatWaits() {
        RentContract asked = contract().ask(OWNER, START, List.of("a"), Map.of("a", "1"));
        assertEquals(List.of("a"), asked.rulesToAsk(Map.of("a", "2")));

        RentContract again = asked.ask(OWNER, START + 1, List.of("a"), Map.of("a", "2"));
        assertEquals(List.of(State.TAKEN_BACK, State.WAITING), again.requests().stream().map(RuleRequest::state).toList());
        assertEquals("2", again.waitingRequests().getFirst().newValue());
    }
}
