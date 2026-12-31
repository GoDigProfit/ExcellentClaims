package su.nightexpress.excellentclaims.gdp.rent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Location;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.claim.ClaimRules;
import su.nightexpress.excellentclaims.api.land.Land;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimIdentity;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimMembers;
import su.nightexpress.excellentclaims.core.claim.base.AbstractOwnedClaim;
import su.nightexpress.excellentclaims.core.util.ChunkUtil;
import su.nightexpress.nightcore.util.geodata.Cuboid;
import su.nightexpress.nightcore.util.geodata.pos.BlockPos;
import su.nightexpress.nightcore.util.geodata.pos.ChunkPos;
import su.nightexpress.nightcore.util.placeholder.PlaceholderResolver;

/**
 * A rented chunk, as the rules see it: a claim of its own. The renter owns it, the owner and the members of the land are
 * strangers, and its rules are those of the contract. It is never saved, and the menus never show it, so the renter can
 * not change its rules.
 */
@NullMarked
public final class RentedChunkClaim extends AbstractOwnedClaim {

    private final Land     land;
    private final ChunkPos chunk;

    RentedChunkClaim(Land land, ChunkPos chunk, UUID renter, ClaimRules rules) {
        super(new DefaultClaimIdentity(land.getId(), land.getWorldKey(), land.getModuleKey()), land.definition(), rules,
            new DefaultClaimMembers(Set.of(renter), Map.of()));
        this.land = land;
        this.chunk = chunk;
    }

    Land land() {
        return this.land;
    }

    @Override
    public PlaceholderResolver placeholders() {
        return this.land.placeholders();
    }

    @Override
    @Deprecated
    public boolean isEmpty() {
        return false;
    }

    @Override
    public boolean isBackgroundClaim() {
        return this.land.isBackgroundClaim();
    }

    @Override
    public boolean isSupportingUnsetRules() {
        return this.land.isSupportingUnsetRules();
    }

    @Override
    public boolean contains(Location location) {
        return location.getWorld() != null && this.isWorld(location.getWorld())
            && this.contains(BlockPos.from(location));
    }

    @Override
    public boolean contains(BlockPos position) {
        return this.chunk.equals(ChunkPos.from(position));
    }

    @Override
    public boolean isIntersecting(Cuboid cuboid) {
        return cuboid.getIntersectingChunkPositions().contains(this.chunk);
    }

    @Override
    public Set<Long> getEffectiveChunkKeys() {
        return Set.of(ChunkUtil.getChunkKey(this.chunk));
    }
}
