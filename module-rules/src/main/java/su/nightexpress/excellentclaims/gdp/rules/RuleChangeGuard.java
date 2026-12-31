package su.nightexpress.excellentclaims.gdp.rules;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.gdp.ChangeLimiter;
import su.nightexpress.excellentclaims.gdp.GdpLang;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.excellentclaims.gdp.RuleChangeLimit;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;

/** Stops players who change rules too fast in the menu, because each change is saved in the database at once. */
@NullMarked
public final class RuleChangeGuard {

    private final GdpSettings       settings;
    private final MessageDispatcher messages;
    private final ChangeLimiter     limiter = new ChangeLimiter();

    public RuleChangeGuard(GdpSettings settings, MessageDispatcher messages) {
        this.settings = settings;
        this.messages = messages;
    }

    /** Call it right before a change. When it is refused, the player is told why. */
    public boolean allows(Player player) {
        RuleChangeLimit limit = this.settings.ruleChangeLimit();
        ChangeLimiter.Answer answer = this.limiter.ask(player.getUniqueId(), System.nanoTime() / 1_000_000,
            limit.maxChanges(), limit.seconds() * 1000L, limit.messageSeconds() * 1000L);

        if (answer.tell()) {
            long seconds = Math.ceilDiv(answer.waitMillis(), 1000L);
            this.messages.send(GdpLang.RULE_CHANGES_TOO_FAST, player,
                builder -> builder.with(CommonPlaceholders.GENERIC_TIME, () -> String.valueOf(seconds)));
        }
        return answer.allowed();
    }
}
