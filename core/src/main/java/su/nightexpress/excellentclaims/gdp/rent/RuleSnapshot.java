package su.nightexpress.excellentclaims.gdp.rent;

import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.claim.ClaimRules;
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimRules;
import su.nightexpress.excellentclaims.gdp.ClaimRecordMapper;
import su.nightexpress.excellentclaims.gdp.MemoryConfig;

/** Copies the rules of a claim into a form that can be kept and compared, and back. */
@NullMarked
public final class RuleSnapshot {

    private RuleSnapshot() {
    }

    /**
     * The rules of a claim that are not the default ones, by their id, with their value as JSON. A rule that was changed
     * and changed back is left out, so that it does not look like a difference.
     */
    public static Map<String, String> of(ClaimRules rules) {
        Map<String, String> snapshot = read(rules);
        if (rules instanceof DefaultClaimRules changed) {
            DefaultClaimRules defaults = new DefaultClaimRules();
            changed.getRuleMap().values().forEach(stored -> setDefault(defaults, stored.rule()));
            snapshot.entrySet().removeAll(read(defaults).entrySet());
        }
        return snapshot;
    }

    private static <T> void setDefault(ClaimRules rules, ClaimRule<T> rule) {
        rules.set(rule, rule.getDefaultValue());
    }

    private static Map<String, String> read(ClaimRules rules) {
        MemoryConfig config = new MemoryConfig();
        config.set("Properties", rules);

        Map<String, String> values = new TreeMap<>();
        ClaimRecordMapper.readRules(config).forEach((id, value) -> values.put(id, ClaimRecordMapper.sortLists(value)));
        return values;
    }

    /** The rules must be registered already. Those that do not exist any more are left out. */
    public static ClaimRules toRules(Map<String, String> snapshot) {
        MemoryConfig config = new MemoryConfig();
        ClaimRecordMapper.writeRules(snapshot, config);
        return config.getOrSet("Properties", DefaultClaimRules.class, new DefaultClaimRules());
    }
}
