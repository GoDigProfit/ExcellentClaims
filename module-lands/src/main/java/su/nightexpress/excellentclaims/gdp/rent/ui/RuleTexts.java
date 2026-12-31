package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.claim.ClaimRules;
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.excellentclaims.api.rule.RulesAPI;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RuleSnapshot;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers;

/** Shows rules as lines of a menu item. */
@NullMarked
final class RuleTexts {

    private static final int MAX_LINES = 15;

    private final RulesAPI rules;

    RuleTexts(RulesAPI rules) {
        this.rules = rules;
    }

    /** The rules that are not the default ones. */
    List<String> all(Map<String, String> snapshot) {
        ClaimRules values = RuleSnapshot.toRules(snapshot);
        List<String> lines = new ArrayList<>();
        for (ClaimRule<?> rule : this.rulesOf(snapshot)) {
            lines.add(line(rule, summary(rule, values)));
        }
        return lines.isEmpty() ? List.of(TagWrappers.GRAY.wrap(RentLang.DEFAULT_RULES.text())) : shorten(lines);
    }

    /** The old and the new value of some rules. */
    List<String> differences(Map<String, String> before, Map<String, String> after, Collection<String> ids) {
        ClaimRules old = RuleSnapshot.toRules(before);
        ClaimRules now = RuleSnapshot.toRules(after);
        List<String> lines = new ArrayList<>();
        for (ClaimRule<?> rule : this.rules.getRegistry().values()) {
            if (!ids.contains(rule.key().asString())) continue;
            lines.add(line(rule, summary(rule, old) + TagWrappers.GRAY.wrap(" → ") + summary(rule, now)));
        }
        return shorten(lines);
    }

    /** Null when the rule does not exist any more. */
    @Nullable ClaimRule<?> find(String id) {
        for (ClaimRule<?> rule : this.rules.getRegistry().values()) {
            if (rule.key().asString().equals(id)) return rule;
        }
        return null;
    }

    /** @param value as in a {@link RuleSnapshot}. Null for the default one */
    String value(ClaimRule<?> rule, @Nullable String value) {
        return summary(rule, RuleSnapshot.toRules(value == null ? Map.of() : Map.of(rule.key().asString(), value)));
    }

    private List<ClaimRule<?>> rulesOf(Map<String, String> snapshot) {
        List<ClaimRule<?>> found = new ArrayList<>();
        for (ClaimRule<?> rule : this.rules.getRegistry().values()) {
            if (snapshot.containsKey(rule.key().asString())) found.add(rule);
        }
        return found;
    }

    private static String line(ClaimRule<?> rule, String value) {
        return TagWrappers.GRAY.wrap(rule.getDisplayName() + ": ") + TagWrappers.WHITE.wrap(value);
    }

    private static <T> String summary(ClaimRule<T> rule, ClaimRules values) {
        return rule.getType().formatSummary(values.getOrDefault(rule));
    }

    private static List<String> shorten(List<String> lines) {
        lines.sort(null);
        if (lines.size() <= MAX_LINES) return lines;

        List<String> shown = new ArrayList<>(lines.subList(0, MAX_LINES));
        shown.add(TagWrappers.GRAY.wrap(RentLang.MORE_RULES.text()
            .replace(CommonPlaceholders.GENERIC_AMOUNT, String.valueOf(lines.size() - MAX_LINES))));
        return shown;
    }
}
