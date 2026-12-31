package su.nightexpress.excellentclaims.rules.editor.impl;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.claim.Claim;
import su.nightexpress.excellentclaims.api.claim.ClaimRules;
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.excellentclaims.api.rule.EditorContext;
import su.nightexpress.excellentclaims.api.rule.RuleUIEditor;
import su.nightexpress.excellentclaims.gdp.rules.RuleChangeGuard;

@NullMarked
public class BooleanEditor implements RuleUIEditor<Boolean> {

    private final RuleChangeGuard guard;

    public BooleanEditor(RuleChangeGuard guard) {
        this.guard = guard;
    }

    @Override
    public void onClick(Player player, Claim claim, ClaimRule<Boolean> rule, EditorContext context) {
        if (!this.guard.allows(player)) return;

        ClaimRules rules = claim.getRules();
        boolean current = rules.getOrDefault(rule);

        rules.set(rule, !current);
        context.markDirty();
        context.callback();
    }
}
