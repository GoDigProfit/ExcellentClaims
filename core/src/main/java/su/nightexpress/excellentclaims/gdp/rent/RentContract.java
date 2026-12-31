package su.nightexpress.excellentclaims.gdp.rent;

import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A chunk that is rented. All times are in milliseconds since 1970.
 *
 * @param nextPaymentAt     when the next rent is due. In the past when the renter is late
 * @param lastPaymentAt     when the last rent was paid, or null when none was yet
 * @param lastPaymentAmount how much that was
 * @param late              if the renter could not pay the rent that is due
 * @param rules             the rules on the chunk, by their id, with their value as JSON. They stay the same whatever
 *                          the owner changes in the land
 * @param proposedRules     the rules that the owner wants instead, or null. They need the agreement of the renter
 */
@NullMarked
public record RentContract(UUID renter,
                           long startedAt,
                           long nextPaymentAt,
                           @Nullable Long lastPaymentAt,
                           double lastPaymentAmount,
                           boolean late,
                           Map<String, String> rules,
                           @Nullable Map<String, String> proposedRules) {

    /** The purchase price covers the first period. */
    public static RentContract start(UUID renter, long now, RentPeriod period, Map<String, String> rules) {
        return new RentContract(renter, now, now + period.millis(), null, 0, false, rules, null);
    }

    public boolean isDue(long now) {
        return now >= this.nextPaymentAt;
    }

    /**
     * Forgives the periods that passed while the server was off. Only one rent is due then, not all of them at once.
     * Someone who is late keeps owing each period.
     */
    public RentContract skipMissed(long now, RentPeriod period) {
        if (this.late || this.nextPaymentAt + period.millis() > now) return this;
        return this.withPayment(now, this.lastPaymentAt, this.lastPaymentAmount, false);
    }

    /** After the rent that is due was paid. */
    public RentContract paid(long now, double amount, RentPeriod period) {
        long next = this.nextPaymentAt + period.millis();
        return this.withPayment(next, now, amount, this.late && next <= now);
    }

    /** After the renter could not pay. */
    public RentContract unpaid() {
        return this.withPayment(this.nextPaymentAt, this.lastPaymentAt, this.lastPaymentAmount, true);
    }

    /** When the renter loses the chunk without a payment. */
    public long endsAt(long lateMillis) {
        return this.nextPaymentAt + lateMillis;
    }

    public boolean isLost(long now, long lateMillis) {
        return this.late && now >= this.endsAt(lateMillis);
    }

    private RentContract withPayment(long next, @Nullable Long lastAt, double lastAmount, boolean late) {
        return new RentContract(this.renter, this.startedAt, next, lastAt, lastAmount, late, this.rules,
            this.proposedRules);
    }

    public RentContract withRules(Map<String, String> rules, @Nullable Map<String, String> proposedRules) {
        return new RentContract(this.renter, this.startedAt, this.nextPaymentAt, this.lastPaymentAt,
            this.lastPaymentAmount, this.late, rules, proposedRules);
    }
}
