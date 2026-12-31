package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import org.jspecify.annotations.NullMarked;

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

    List<String> differences(Map<String, String> before, Map<String, String> after) {
        ClaimRules old = RuleSnapshot.toRules(before);
        ClaimRules now = RuleSnapshot.toRules(after);
        TreeSet<String> changed = new TreeSet<>(before.keySet());
        changed.addAll(after.keySet());
        changed.removeIf(id -> Objects.equals(before.get(id), after.get(id)));

        List<String> lines = new ArrayList<>();
        for (ClaimRule<?> rule : this.rules.getRegistry().values()) {
            if (!changed.contains(rule.key().asString())) continue;
            lines.add(line(rule, summary(rule, old) + TagWrappers.GRAY.wrap(" → ") + summary(rule, now)));
        }
        return shorten(lines);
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
