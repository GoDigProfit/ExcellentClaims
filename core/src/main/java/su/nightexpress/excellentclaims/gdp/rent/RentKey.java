package su.nightexpress.excellentclaims.gdp.rent;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.gdp.ClaimKey;

/** Identifies a chunk of a land that can be rented. */
@NullMarked
public record RentKey(ClaimKey land, int chunkX, int chunkZ) {

    @Override
    public String toString() {
        return "the rent of chunk " + this.chunkX + "," + this.chunkZ + " of " + this.land;
    }
}
