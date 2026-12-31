package su.nightexpress.excellentclaims.gdp.rent;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * One rule that the owner wants to change on a rented chunk. The renter answers each one on its own. Those with an
 * answer stay as the history. All times are in milliseconds since 1970.
 *
 * @param askedBy    the owner, or an admin
 * @param rule       the id of the rule
 * @param oldValue   the value on the chunk at that time, as JSON. Null for the default one
 * @param newValue   the value that the owner wants. Null for the default one
 * @param answeredBy who accepted, refused or took it back. Null while nobody did
 */
@NullMarked
public record RuleRequest(UUID id,
                          UUID askedBy,
                          long askedAt,
                          String rule,
                          @Nullable String oldValue,
                          @Nullable String newValue,
                          State state,
                          @Nullable UUID answeredBy,
                          @Nullable Long answeredAt) {

    /** The database has these names. */
    public enum State {
        WAITING, ACCEPTED, REFUSED, TAKEN_BACK,
        /** The player stopped renting the chunk before an answer. */
        ENDED
    }

    public static RuleRequest ask(UUID player, long now, String rule, @Nullable String oldValue,
                                  @Nullable String newValue) {
        return new RuleRequest(UUID.randomUUID(), player, now, rule, oldValue, newValue, State.WAITING, null, null);
    }

    public boolean isWaiting() {
        return this.state == State.WAITING;
    }

    public RuleRequest close(State state, @Nullable UUID player, long now) {
        return new RuleRequest(this.id, this.askedBy, this.askedAt, this.rule, this.oldValue, this.newValue, state,
            player, now);
    }
}
