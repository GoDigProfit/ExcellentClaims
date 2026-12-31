package su.nightexpress.excellentclaims.gdp;

import org.jspecify.annotations.NullMarked;

/**
 * Identifies a claim in the database.
 *
 * @param module the kind of claim: lands, regions or wilderness
 * @param world  the key of the world, like minecraft:overworld
 */
@NullMarked
public record ClaimKey(String module, String world, String id) {

    @Override
    public String toString() {
        return this.module + "/" + this.world + "/" + this.id;
    }
}
