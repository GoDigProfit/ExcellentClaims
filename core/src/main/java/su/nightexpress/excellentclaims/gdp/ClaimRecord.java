package su.nightexpress.excellentclaims.gdp;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Everything that is saved about a claim. It never changes, so another thread can save it while the game goes on.
 *
 * @param icon    the item as JSON
 * @param members the rank of each member. Owners are not in it
 * @param rules   the value of each rule as JSON
 * @param chunks  the chunks of a land. Empty for other claims
 * @param box     the blocks of a region. Null for other claims
 */
@NullMarked
public record ClaimRecord(ClaimKey key,
                          String name,
                          List<String> description,
                          int priority,
                          @Nullable String icon,
                          Position spawn,
                          Set<UUID> owners,
                          Map<UUID, String> members,
                          Map<String, String> rules,
                          Set<ChunkPosition> chunks,
                          @Nullable Box box) {

    public record Position(double x, double y, double z, double yaw, double pitch) {
    }

    public record ChunkPosition(int x, int z) {
    }

    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }
}
