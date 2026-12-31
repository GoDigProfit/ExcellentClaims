package su.nightexpress.excellentclaims.gdp.rent;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.claim.Claim;
import su.nightexpress.excellentclaims.api.land.Land;
import su.nightexpress.excellentclaims.gdp.ClaimKey;
import su.nightexpress.excellentclaims.gdp.ClaimStorage;
import su.nightexpress.nightcore.util.geodata.pos.ChunkPos;

/** The chunks that are for rent or rented. Changes are saved in the database at once. */
@NullMarked
public final class RentRegistry {

    private final ClaimStorage storage;

    // The rules also read these on other threads.
    private final Map<RentKey, ChunkRent>        rents = new ConcurrentHashMap<>();
    /** The rented chunks as claims, made when the rules first need them. */
    private final Map<RentKey, RentedChunkClaim> claims = new ConcurrentHashMap<>();

    /** Reads all rents, and waits for the database. */
    public RentRegistry(ClaimStorage storage) {
        this.storage = storage;
        storage.loadRents().forEach(rent -> this.rents.put(rent.key(), rent));
    }

    public static ClaimKey keyOf(Claim claim) {
        return new ClaimKey(claim.getModuleKey().value(), claim.getWorldKey().asString(), claim.getId().value());
    }

    public static RentKey keyOf(Claim land, ChunkPos chunk) {
        return new RentKey(keyOf(land), chunk.getX(), chunk.getZ());
    }

    public Collection<ChunkRent> values() {
        return List.copyOf(this.rents.values());
    }

    public List<ChunkRent> ofLand(Claim land) {
        ClaimKey key = keyOf(land);
        return this.rents.values().stream().filter(rent -> rent.key().land().equals(key)).toList();
    }

    public List<ChunkRent> ofRenter(UUID player) {
        return this.rents.values().stream()
            .filter(rent -> rent.contract() != null && rent.contract().renter().equals(player))
            .toList();
    }

    public @Nullable ChunkRent get(RentKey key) {
        return this.rents.get(key);
    }

    public void put(ChunkRent rent) {
        ChunkRent before = this.rents.put(rent.key(), rent);
        this.claims.remove(rent.key());
        this.storage.saveRent(rent);
        this.saveRequests(rent.key(), before == null ? null : before.contract(), rent.contract());
    }

    /** Saves what is new in the rule requests of a chunk. Those that still wait end with the contract. */
    private void saveRequests(RentKey key, @Nullable RentContract before, @Nullable RentContract after) {
        if (after != null) {
            Set<RuleRequest> known = before == null ? Set.of() : Set.copyOf(before.requests());
            after.requests().stream().filter(request -> !known.contains(request))
                .forEach(request -> this.storage.saveRequest(new SavedRequest(key, after.renter(), request)));
        }
        else if (before != null) {
            long now = System.currentTimeMillis();
            before.waitingRequests().forEach(request -> this.storage.saveRequest(
                new SavedRequest(key, before.renter(), request.close(RuleRequest.State.ENDED, null, now))));
        }
    }

    /** Makes a chunk not for rent. */
    public void remove(RentKey key) {
        ChunkRent before = this.rents.remove(key);
        if (before == null) return;

        this.claims.remove(key);
        this.storage.deleteRent(key);
        this.saveRequests(key, before.contract(), null);
    }

    public void log(RentPayment payment) {
        this.storage.savePayment(payment);
    }

    /** The claim that the rules use in a chunk: another one than the land when the chunk is rented. */
    public Claim resolve(Claim claim, int chunkX, int chunkZ) {
        if (this.rents.isEmpty() || !(claim instanceof Land land)) return claim;

        ChunkPos chunk = new ChunkPos(chunkX, chunkZ);
        RentKey key = keyOf(land, chunk);
        ChunkRent rent = this.rents.get(key);
        RentContract contract = rent == null ? null : rent.contract();
        if (contract == null) return claim;

        // Always the same one, because some rules compare the claims of two blocks. A world that
        // loads again makes new lands.
        return this.claims.compute(key, (id, known) -> known != null && known.land() == land ? known
            : new RentedChunkClaim(land, chunk, contract.renter(), RuleSnapshot.toRules(contract.rules())));
    }
}
