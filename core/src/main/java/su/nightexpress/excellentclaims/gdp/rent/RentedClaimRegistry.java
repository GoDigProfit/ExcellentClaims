package su.nightexpress.excellentclaims.gdp.rent;

import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimRegistry;
import su.nightexpress.excellentclaims.api.claim.Claim;
import su.nightexpress.nightcore.bridge.key.AdaptedKey;
import su.nightexpress.nightcore.util.geodata.pos.BlockPos;

/** The claims as the rules see them: a rented chunk is a claim of its renter, not a part of the land. */
@NullMarked
public final class RentedClaimRegistry extends ClaimRegistry {

    private final RentRegistry rents;

    public RentedClaimRegistry(ClaimRegistry claims, RentRegistry rents) {
        super(claims);
        this.rents = rents;
    }

    @Override
    public Set<Claim> getAt(Location location) {
        return this.resolve(super.getAt(location), location.getBlockX(), location.getBlockZ());
    }

    @Override
    public Set<Claim> getAt(Block block) {
        return this.resolve(super.getAt(block), block.getX(), block.getZ());
    }

    @Override
    public Set<Claim> getAt(World world, BlockPos position) {
        return this.resolve(super.getAt(world, position), position.getX(), position.getZ());
    }

    @Override
    public Set<Claim> getAt(AdaptedKey world, BlockPos position) {
        return this.resolve(super.getAt(world, position), position.getX(), position.getZ());
    }

    private Set<Claim> resolve(Set<Claim> claims, int blockX, int blockZ) {
        if (claims.isEmpty()) return claims;

        return claims.stream()
            .map(claim -> this.rents.resolve(claim, blockX >> 4, blockZ >> 4))
            .collect(Collectors.toSet());
    }
}
