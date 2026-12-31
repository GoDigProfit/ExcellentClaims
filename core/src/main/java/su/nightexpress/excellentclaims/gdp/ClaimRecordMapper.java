package su.nightexpress.excellentclaims.gdp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.ToNumberPolicy;

import su.nightexpress.excellentclaims.gdp.ClaimRecord.Box;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.ChunkPosition;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.Position;

/**
 * Translates between the content of a claim file and a {@link ClaimRecord}. The plugin's own codecs read and write that
 * content, so rules and items need no code here. The paths are those of the codecs in {@code core.claim.codec}, and of
 * the IO services of lands and regions.
 */
@NullMarked
public final class ClaimRecordMapper {

    private static final String NAME        = "Settings.DisplayName";
    private static final String DESCRIPTION = "Settings.Description";
    private static final String PRIORITY    = "Settings.Priority";
    private static final String ICON        = "Settings.Icon";
    private static final String SPAWN       = "Settings.SpawnPos";
    private static final String RULES       = "Properties";
    private static final String OWNERS      = "Members.Owners";
    private static final String MEMBERS     = "Members.Childrens";
    private static final String CHUNKS      = "Boundaries.Chunks";
    private static final String BOX_MIN     = "BoundingBox.lowest";
    private static final String BOX_MAX     = "BoundingBox.highest";

    // Without this policy, whole numbers would come back as decimals.
    private static final Gson GSON = new GsonBuilder()
        .disableHtmlEscaping()
        .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE)
        .create();

    private ClaimRecordMapper() {
    }

    public static ClaimRecord read(ClaimKey key, ConfigurationSection config) {
        return new ClaimRecord(key,
            config.getString(NAME, "Claim"),
            List.copyOf(config.getStringList(DESCRIPTION)),
            config.getInt(PRIORITY),
            readJson(config, ICON),
            readSpawn(config),
            readOwners(config),
            readMembers(config),
            readRules(config),
            readChunks(config),
            readBox(config));
    }

    public static void write(ClaimRecord claim, ConfigurationSection config) {
        config.set(NAME, claim.name());
        config.set(DESCRIPTION, claim.description());
        config.set(PRIORITY, claim.priority());
        if (claim.icon() != null) writeJson(config, ICON, claim.icon());

        Position spawn = claim.spawn();
        config.set(SPAWN, spawn.x() + "," + spawn.y() + "," + spawn.z() + "," + spawn.pitch() + "," + spawn.yaw());

        config.set(OWNERS, claim.owners().stream().map(UUID::toString).toList());

        int index = 0;
        for (Map.Entry<UUID, String> member : claim.members().entrySet()) {
            String path = MEMBERS + "." + index++;
            config.set(path + ".UUID", member.getKey().toString());
            config.set(path + ".Rank", member.getValue());
        }

        writeRules(claim.rules(), config);

        config.set(CHUNKS, claim.chunks().stream().map(chunk -> chunk.x() + "," + chunk.z()).toList());

        Box box = claim.box();
        if (box != null) {
            config.set(BOX_MIN, box.minX() + "," + box.minY() + "," + box.minZ());
            config.set(BOX_MAX, box.maxX() + "," + box.maxY() + "," + box.maxZ());
        }
    }

    /** @param rules the value of each rule as JSON, by its id */
    public static void writeRules(Map<String, String> rules, ConfigurationSection config) {
        // A rule id can contain dots, so it can not be a part of the path.
        config.createSection(RULES);
        int index = 0;
        for (Map.Entry<String, String> rule : rules.entrySet()) {
            String path = RULES + "." + index++;
            config.set(path + ".rule", rule.getKey());
            writeJson(config, path + ".value", rule.getValue());
        }
    }

    /** One JSON object with the values of these rules. */
    public static String rulesToJson(Map<String, String> rules) {
        JsonObject object = new JsonObject();
        rules.forEach((id, value) -> object.add(id, JsonParser.parseString(value)));
        return GSON.toJson(object);
    }

    public static Map<String, String> rulesFromJson(String json) {
        Map<String, String> rules = new TreeMap<>();
        JsonParser.parseString(json).getAsJsonObject().asMap()
            .forEach((id, value) -> rules.put(id, sortLists(GSON.toJson(value))));
        return rules;
    }

    /** Lists in rules have no order. Sorted, two equal values are also equal as text. */
    public static String sortLists(String json) {
        return GSON.toJson(sortLists(JsonParser.parseString(json)));
    }

    private static JsonElement sortLists(JsonElement value) {
        if (value.isJsonArray()) {
            JsonArray sorted = new JsonArray();
            value.getAsJsonArray().asList().stream()
                .map(ClaimRecordMapper::sortLists)
                .sorted(Comparator.comparing(JsonElement::toString))
                .forEach(sorted::add);
            return sorted;
        }
        if (value.isJsonObject()) {
            JsonObject sorted = new JsonObject();
            new TreeMap<>(value.getAsJsonObject().asMap()).forEach((name, child) -> sorted.add(name, sortLists(child)));
            return sorted;
        }
        return value;
    }

    public static String toJson(List<String> list) {
        return GSON.toJson(list);
    }

    public static List<String> listFromJson(String json) {
        return List.of(GSON.fromJson(json, String[].class));
    }

    private static Position readSpawn(ConfigurationSection config) {
        String[] parts = config.getString(SPAWN, "").split(",");
        if (parts.length < 5) return new Position(0, 0, 0, 0, 0);

        // The plugin writes the pitch before the yaw.
        return new Position(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
            Double.parseDouble(parts[4]), Double.parseDouble(parts[3]));
    }

    private static Set<UUID> readOwners(ConfigurationSection config) {
        Set<UUID> owners = new LinkedHashSet<>();
        config.getStringList(OWNERS).forEach(id -> owners.add(UUID.fromString(id)));
        return owners;
    }

    private static Map<UUID, String> readMembers(ConfigurationSection config) {
        Map<UUID, String> members = new LinkedHashMap<>();
        for (ConfigurationSection member : children(config, MEMBERS)) {
            String id = member.getString("UUID");
            if (id != null) members.put(UUID.fromString(id), member.getString("Rank", ""));
        }
        return members;
    }

    public static Map<String, String> readRules(ConfigurationSection config) {
        Map<String, String> rules = new LinkedHashMap<>();
        for (ConfigurationSection rule : children(config, RULES)) {
            String id = rule.getString("rule");
            String value = readJson(rule, "value");
            if (id != null && value != null) rules.put(id, value);
        }
        return rules;
    }

    private static Set<ChunkPosition> readChunks(ConfigurationSection config) {
        Set<ChunkPosition> chunks = new LinkedHashSet<>();
        for (String chunk : config.getStringList(CHUNKS)) {
            int[] parts = numbers(chunk);
            chunks.add(new ChunkPosition(parts[0], parts[1]));
        }
        return chunks;
    }

    private static @Nullable Box readBox(ConfigurationSection config) {
        String min = config.getString(BOX_MIN);
        String max = config.getString(BOX_MAX);
        if (min == null || max == null) return null;

        int[] low = numbers(min);
        int[] high = numbers(max);
        return new Box(low[0], low[1], low[2], high[0], high[1], high[2]);
    }

    private static int[] numbers(String text) {
        String[] parts = text.split(",");
        int[] numbers = new int[parts.length];
        for (int index = 0; index < parts.length; index++) {
            numbers[index] = Integer.parseInt(parts[index].trim());
        }
        return numbers;
    }

    private static List<ConfigurationSection> children(ConfigurationSection config, String path) {
        List<ConfigurationSection> children = new ArrayList<>();
        ConfigurationSection parent = config.getConfigurationSection(path);
        if (parent == null) return children;

        for (String name : parent.getKeys(false)) {
            ConfigurationSection child = parent.getConfigurationSection(name);
            if (child != null) children.add(child);
        }
        return children;
    }

    static @Nullable String readJson(ConfigurationSection config, String path) {
        Object value = config.get(path);
        return value == null ? null : GSON.toJson(toPlain(value));
    }

    /** Gson can not write a section, so it becomes a map. */
    private static Object toPlain(Object value) {
        if (value instanceof ConfigurationSection section) {
            Map<String, Object> map = new LinkedHashMap<>();
            section.getValues(false).forEach((name, child) -> map.put(name, toPlain(child)));
            return map;
        }
        return value;
    }

    private static void writeJson(ConfigurationSection config, String path, String json) {
        Object value = GSON.fromJson(json, Object.class);
        if (value instanceof Map<?, ?> map) {
            // Codecs only find values inside sections, not inside maps.
            config.createSection(path, map);
        }
        else {
            config.set(path, value);
        }
    }
}
