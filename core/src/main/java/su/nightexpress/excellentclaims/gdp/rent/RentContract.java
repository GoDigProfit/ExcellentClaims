package su.nightexpress.excellentclaims.gdp.rent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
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
 * @param requests          the rule changes that the owner asked for during this contract, the oldest first
 */
@NullMarked
public record RentContract(UUID renter,
                           long startedAt,
                           long nextPaymentAt,
                           @Nullable Long lastPaymentAt,
                           double lastPaymentAmount,
                           boolean late,
                           Map<String, String> rules,
                           List<RuleRequest> requests) {

    /** The purchase price covers the first period. */
    public static RentContract start(UUID renter, long now, RentPeriod period, Map<String, String> rules) {
        return new RentContract(renter, now, now + period.millis(), null, 0, false, rules, List.of());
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
            this.requests);
    }

    // Rules

    public List<RuleRequest> waitingRequests() {
        return this.requests.stream().filter(RuleRequest::isWaiting).toList();
    }

    private @Nullable RuleRequest lastRequest(String rule) {
        return this.requests.stream().filter(request -> request.rule().equals(rule)).reduce((first, last) -> last)
            .orElse(null);
    }

    /**
     * The rules that differ from those of the land, and that the renter did not get to see yet. A refused one is only
     * asked again when the owner chooses it.
     */
    public List<String> rulesToAsk(Map<String, String> land) {
        TreeSet<String> rules = new TreeSet<>(this.rules.keySet());
        rules.addAll(land.keySet());
        rules.removeIf(rule -> {
            if (Objects.equals(this.rules.get(rule), land.get(rule))) return true;

            RuleRequest last = this.lastRequest(rule);
            return last != null && (last.isWaiting() || last.state() == RuleRequest.State.REFUSED)
                && Objects.equals(last.newValue(), land.get(rule));
        });
        return List.copyOf(rules);
    }

    /** If the owner can ask for something again that was refused, because the land still has that value. */
    public boolean canAskAgain(RuleRequest request, Map<String, String> land) {
        return request.state() == RuleRequest.State.REFUSED && request.equals(this.lastRequest(request.rule()))
            && Objects.equals(request.newValue(), land.get(request.rule()))
            && !Objects.equals(request.newValue(), this.rules.get(request.rule()));
    }

    /** Asks for the values that the land has. Older requests for the same rules that still wait are taken back. */
    public RentContract ask(UUID player, long now, Collection<String> rules, Map<String, String> land) {
        List<RuleRequest> replaced = this.requests.stream()
            .filter(request -> request.isWaiting() && rules.contains(request.rule())).toList();
        List<RuleRequest> all = new ArrayList<>(this.answer(player, now, replaced, RuleRequest.State.TAKEN_BACK).requests);
        for (String rule : rules) {
            all.add(RuleRequest.ask(player, now, rule, this.rules.get(rule), land.get(rule)));
        }
        return this.withRules(this.rules, all);
    }

    /** Closes requests. Accepted ones change the rules of the chunk. */
    public RentContract answer(UUID player, long now, Collection<RuleRequest> answered, RuleRequest.State state) {
        Map<String, String> rules = new TreeMap<>(this.rules);
        if (state == RuleRequest.State.ACCEPTED) {
            for (RuleRequest request : answered) {
                if (request.newValue() == null) rules.remove(request.rule());
                else rules.put(request.rule(), request.newValue());
            }
        }
        return this.withRules(rules, this.requests.stream()
            .map(request -> answered.contains(request) ? request.close(state, player, now) : request)
            .toList());
    }

    private RentContract withRules(Map<String, String> rules, List<RuleRequest> requests) {
        return new RentContract(this.renter, this.startedAt, this.nextPaymentAt, this.lastPaymentAt,
            this.lastPaymentAmount, this.late, rules, List.copyOf(requests));
    }
}
