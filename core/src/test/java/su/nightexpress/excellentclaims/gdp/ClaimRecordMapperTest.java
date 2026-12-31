package su.nightexpress.excellentclaims.gdp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import su.nightexpress.excellentclaims.gdp.ClaimRecord.Box;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.ChunkPosition;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.Position;

class ClaimRecordMapperTest {

    private static final ClaimKey KEY = new ClaimKey("lands", "minecraft:overworld", "steve_1_2_3");

    // The format of the plugin's own files.
    private static final String FILE = """
        Settings:
          SpawnPos: 10.5,64.0,-3.0,12.5,90.0
          DisplayName: Steve's Land
          Description:
          - first, "line"
          - second
          Priority: 5
          Icon:
            Material: minecraft:grass_block
            Amount: 2
        Properties:
          0b5e9c0e-7f0c-4a57-8a26-2ad0a9c8b0a1:
            rule: excellentclaims:pvp
            value: false
          1b5e9c0e-7f0c-4a57-8a26-2ad0a9c8b0a1:
            rule: excellentclaims:mobs
            value:
              Mode: WHITELIST
              Entries:
              - minecraft:cow
              - minecraft:pig
          2b5e9c0e-7f0c-4a57-8a26-2ad0a9c8b0a1:
            rule: excellentclaims:limit
            value: 3
          3b5e9c0e-7f0c-4a57-8a26-2ad0a9c8b0a1:
            rule: excellentclaims:speed
            value: 2.0
        Members:
          Owners:
          - 069a79f4-44e9-4726-a5be-fca90e38aaf5
          Childrens:
            '0':
              UUID: 853c80ef-3c37-49fd-aa49-938b674adae6
              Rank: trusted
        Boundaries:
          Chunks:
          - 1,2
          - -4,0
        """;

    private static ClaimRecord read(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return ClaimRecordMapper.read(KEY, config);
    }

    @Test
    void readsAClaimFile() throws Exception {
        ClaimRecord claim = read(FILE);

        assertEquals("Steve's Land", claim.name());
        assertEquals(new Position(10.5, 64, -3, 90, 12.5), claim.spawn());
        assertEquals("trusted", claim.members().values().iterator().next());
        assertEquals(1, claim.owners().size());
        assertEquals(Set.of(new ChunkPosition(1, 2), new ChunkPosition(-4, 0)), claim.chunks());
        assertEquals("false", claim.rules().get("excellentclaims:pvp"));
        assertEquals("{\"Mode\":\"WHITELIST\",\"Entries\":[\"minecraft:cow\",\"minecraft:pig\"]}",
            claim.rules().get("excellentclaims:mobs"));
        assertNull(claim.box());
    }

    @Test
    void writesWhatItRead() throws Exception {
        ClaimRecord claim = read(FILE);
        YamlConfiguration config = new YamlConfiguration();
        ClaimRecordMapper.write(claim, config);

        assertEquals(claim, ClaimRecordMapper.read(KEY, config));
        assertEquals(claim, read(config.saveToString()));
        assertEquals(2, config.getInt("Settings.Icon.Amount"));
        assertEquals("WHITELIST", config.getString("Properties.1.value.Mode"));
        assertEquals(3, config.getInt("Properties.2.value"));
        assertEquals(2.0, config.get("Properties.3.value"));
    }

    @Test
    void keepsTheBoxOfARegion() throws Exception {
        ClaimRecord claim = read("""
            BoundingBox:
              lowest: -5,-64,3
              highest: 20,319,40
            """);
        assertEquals(new Box(-5, -64, 3, 20, 319, 40), claim.box());

        YamlConfiguration config = new YamlConfiguration();
        ClaimRecordMapper.write(claim, config);
        assertEquals("-5,-64,3", config.getString("BoundingBox.lowest"));
        assertEquals(claim, ClaimRecordMapper.read(KEY, config));
    }

    @Test
    void keepsAListWithSpecialCharacters() {
        List<String> lines = List.of("a \"b\", c", "<red>é</red>", "");
        assertEquals(lines, ClaimRecordMapper.listFromJson(ClaimRecordMapper.toJson(lines)));
    }

    @Test
    void rulesAreTheSameTextWhateverTheOrderOfTheirLists() {
        Map<String, String> rules = Map.of("a.b", "true", "c", "{\"mode\":\"x\",\"entries\":[\"b\",\"a\"]}");

        Map<String, String> read = ClaimRecordMapper.rulesFromJson(ClaimRecordMapper.rulesToJson(rules));

        assertEquals(Map.of("a.b", "true", "c", "{\"entries\":[\"a\",\"b\"],\"mode\":\"x\"}"), read);
    }
}
