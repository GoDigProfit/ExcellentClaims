package su.nightexpress.excellentclaims.gdp.rent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import su.nightexpress.excellentclaims.gdp.ClaimKey;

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

    @Test
    void newRulesDoNotChangeThePayments() {
        RentContract changed = contract().unpaid().withRules(Map.of("a", "true"), null);

        assertTrue(changed.late());
        assertNull(changed.proposedRules());
        assertEquals(Map.of("a", "true"), changed.rules());
    }
}
