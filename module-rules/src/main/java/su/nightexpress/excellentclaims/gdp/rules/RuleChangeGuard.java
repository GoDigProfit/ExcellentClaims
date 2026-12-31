package su.nightexpress.excellentclaims.gdp.rules;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.gdp.ChangeLimiter;
import su.nightexpress.excellentclaims.rules.lang.RulesLang;
import su.nightexpress.excellentclaims.rules.settings.RulesSettings;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;

/** Stops players who change rules too fast in the menu, because each change is saved in the database at once. */
@NullMarked
public final class RuleChangeGuard {

    private final RulesSettings     settings;
    private final MessageDispatcher messages;
    private final ChangeLimiter     limiter = new ChangeLimiter();

    public RuleChangeGuard(RulesSettings settings, MessageDispatcher messages) {
        this.settings = settings;
        this.messages = messages;
    }

    /** Call it right before a change. When it is refused, the player is told why. */
    public boolean allows(Player player) {
        ChangeLimiter.Answer answer = this.limiter.ask(player.getUniqueId(), System.nanoTime() / 1_000_000,
            this.settings.getMaxRuleChanges(), this.settings.getRuleChangesSeconds() * 1000L,
            this.settings.getRuleChangesMessageSeconds() * 1000L);

        if (answer.tell()) {
            long seconds = Math.ceilDiv(answer.waitMillis(), 1000L);
            this.messages.send(RulesLang.RULE_CHANGES_TOO_FAST, player,
                builder -> builder.with(CommonPlaceholders.GENERIC_TIME, () -> String.valueOf(seconds)));
        }
        return answer.allowed();
    }
}
