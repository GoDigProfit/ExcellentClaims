package su.nightexpress.excellentclaims.gdp;

import java.util.List;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.nightcore.config.FileConfig;

/**
 * How a rule is shown to players.
 *
 * @param id   the same as in the rules of a claim
 * @param icon the item as JSON, in the same format as the icon of a claim
 */
@NullMarked
public record RuleRecord(String id, String name, List<String> description, String icon) {

    public static RuleRecord of(ClaimRule<?> rule) {
        FileConfig config = new MemoryConfig();
        config.set("Icon", rule.getIcon());
        String icon = ClaimRecordMapper.readJson(config, "Icon");

        return new RuleRecord(rule.key().asString(), rule.getDisplayName(), List.copyOf(rule.getDescription()),
            icon == null ? "{}" : icon);
    }
}
