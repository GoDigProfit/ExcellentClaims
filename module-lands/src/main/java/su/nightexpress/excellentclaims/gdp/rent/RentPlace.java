package su.nightexpress.excellentclaims.gdp.rent;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.land.data.model.LandClaim;
import su.nightexpress.nightcore.util.geodata.pos.ChunkPos;

/** A chunk of a land that is loaded. */
@NullMarked
public record RentPlace(LandClaim land, ChunkPos chunk) {

    public RentKey key() {
        return RentRegistry.keyOf(this.land, this.chunk);
    }
}
