package su.nightexpress.excellentclaims.gdp;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.codec.ConfigCodecs;
import su.nightexpress.nightcore.configuration.property.ConfigProperty;

/** How fast a player can change rules in the menu. */
@NullMarked
public record RuleChangeLimit(int maxChanges, int seconds, int messageSeconds) {

    private static final ConfigProperty<Integer> MAX_CHANGES = ConfigProperty.of(ConfigCodecs.INT,
        "Rule-Change-Limit.Max-Changes",
        10,
        "How many rule changes a player can make in the menu during the time below.",
        "Set to 0 to turn the limit off."
    );

    private static final ConfigProperty<Integer> SECONDS = ConfigProperty.of(ConfigCodecs.INT,
        "Rule-Change-Limit.Seconds",
        10,
        "The time of the limit above, in seconds."
    );

    private static final ConfigProperty<Integer> MESSAGE_SECONDS = ConfigProperty.of(ConfigCodecs.INT,
        "Rule-Change-Limit.Message-Seconds",
        1,
        "How often the chat message can come while a player keeps clicking too fast, in seconds.",
        "Set to 0 to send it for every refused click."
    );

    public static RuleChangeLimit read(FileConfig config) {
        return new RuleChangeLimit(config.getOrSet(MAX_CHANGES), config.getOrSet(SECONDS),
            config.getOrSet(MESSAGE_SECONDS));
    }
}
