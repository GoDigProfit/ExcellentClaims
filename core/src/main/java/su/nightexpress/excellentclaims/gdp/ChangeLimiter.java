package su.nightexpress.excellentclaims.gdp;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Lets each player make only some changes in a period. Refused changes do not count. */
@NullMarked
public final class ChangeLimiter {

    /**
     * @param waitMillis how long until the next change is allowed, or 0 when this one is
     * @param tell       if it is time to tell the player about the refusal (again)
     */
    public record Answer(long waitMillis, boolean tell) {

        public boolean allowed() {
            return this.waitMillis == 0;
        }
    }

    private static final class History {
        /** When the last changes were made, the oldest first. */
        private final Deque<Long> changes = new ArrayDeque<>();
        /** When the player was last told about a refusal, or null when not since the last allowed change. */
        private @Nullable Long toldAt;
    }

    private final Map<UUID, History> players = new HashMap<>();

    /**
     * Asks for one change.
     *
     * @param now          the time in milliseconds, from a clock that never goes back
     * @param maxChanges   how many changes are allowed in a period. 0 or less allows all
     * @param periodMillis how long the period is
     * @param tellMillis   the shortest time between two messages about refusals. 0 tells about each one
     */
    public synchronized Answer ask(UUID player, long now, int maxChanges, long periodMillis,
                                   long tellMillis) {
        this.players.values().removeIf(history -> now - history.changes.getLast() >= periodMillis);
        if (maxChanges <= 0 || periodMillis <= 0) return new Answer(0, false);

        History history = this.players.computeIfAbsent(player, id -> new History());
        while (!history.changes.isEmpty() && now - history.changes.getFirst() >= periodMillis) {
            history.changes.removeFirst();
        }

        // More than one too many when the limit was lowered in the meantime.
        if (history.changes.size() >= maxChanges) {
            long oldest = history.changes.stream().skip(history.changes.size() - maxChanges).findFirst().orElseThrow();
            boolean tell = history.toldAt == null || now - history.toldAt >= tellMillis;
            if (tell) history.toldAt = now;
            return new Answer(oldest + periodMillis - now, tell);
        }

        history.changes.addLast(now);
        history.toldAt = null;
        return new Answer(0, false);
    }
}
