package su.nightexpress.excellentclaims.core.claim.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.World;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.claim.Claim;
import su.nightexpress.excellentclaims.api.core.id.Identifier;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimDefinition;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimIdentity;
import su.nightexpress.excellentclaims.core.claim.DefaultClaimRules;
import su.nightexpress.excellentclaims.gdp.ClaimKey;
import su.nightexpress.excellentclaims.gdp.ClaimRecord;
import su.nightexpress.excellentclaims.gdp.ClaimRecordMapper;
import su.nightexpress.excellentclaims.gdp.ClaimStorage;
import su.nightexpress.excellentclaims.gdp.MemoryConfig;
import su.nightexpress.nightcore.bridge.BukkitKeys;
import su.nightexpress.nightcore.bridge.key.AdaptedKey;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.exception.ModelLoadException;
import su.nightexpress.nightcore.util.FileUtil;

@NullMarked
public abstract class AbstractClaimIOService<T extends Claim, B extends AbstractClaimBuilder<T, B>> {

    protected final Logger     logger;
    protected final Path       directory;
    protected final Identifier domain;

    /** The database, or null to use files. */
    @Nullable
    private ClaimStorage storage;

    public AbstractClaimIOService(Logger logger, Path directory, Identifier domain) {
        this.logger = logger;
        this.directory = directory;
        this.domain = domain;
    }

    public void setStorage(@Nullable ClaimStorage storage) {
        this.storage = storage;
    }

    public boolean hasDatabase() {
        return this.storage != null;
    }

    private ClaimKey getClaimKey(String id, AdaptedKey worldKey) {
        return new ClaimKey(this.domain.value(), worldKey.asString(), id);
    }

    protected abstract B createBuilder(DefaultClaimIdentity identity);

    public Path getClaimsDirectory(AdaptedKey worldKey) {
        return this.directory.resolve(worldKey.namespace()).resolve(worldKey.value());
    }

    public Path getClaimFile(@NonNull T claim) {
        String id = claim.id().value();
        AdaptedKey worldKey = claim.getWorldKey();

        return this.getClaimFile(id, worldKey);
    }

    public Path getClaimFile(String id, AdaptedKey worldKey) {
        return this.getClaimsDirectory(worldKey).resolve(FileConfig.withExtension(id));
    }

    public Collection<T> readClaims(AdaptedKey worldKey) {
        Path worldDir = this.getClaimsDirectory(worldKey);
        if (this.storage != null) {
            return this.readClaims(worldKey, this.storage.load(this.domain.value(), worldKey.asString(), worldDir));
        }
        if (!Files.exists(worldDir)) return List.of();

        List<T> claims = new ArrayList<>();

        FileUtil.findYamlFiles(worldDir).forEach(file -> {
            try {
                T claim = this.loadClaim(worldKey, file);
                claims.add(claim);
            }
            catch (ModelLoadException exception) {
                this.logger.log(Level.SEVERE, "Claim '%s' can not be loaded.".formatted(file));
                this.logger.log(Level.SEVERE, "Reason: ", exception);
            }
        });

        return claims;
    }

    private Collection<T> readClaims(AdaptedKey worldKey, Collection<ClaimRecord> records) {
        List<T> claims = new ArrayList<>();
        for (ClaimRecord record : records) {
            try {
                FileConfig config = new MemoryConfig();
                ClaimRecordMapper.write(record, config);
                claims.add(this.loadClaim(worldKey, record.key().id(), config));
            }
            catch (ModelLoadException exception) {
                this.logger.log(Level.SEVERE, "Claim '%s' can not be loaded.".formatted(record.key()), exception);
            }
        }
        return claims;
    }

    public boolean claimExists(String id, AdaptedKey worldKey) {
        // With a database, a file is a claim that is not copied to it yet.
        if (Files.exists(this.getClaimFile(id, worldKey))) return true;

        return this.storage != null && this.storage.exists(this.getClaimKey(id, worldKey));
    }

    public T loadClaim(AdaptedKey worldKey, Path file) throws ModelLoadException {
        return this.loadClaim(worldKey, FileUtil.getNameWithoutExtension(file), FileConfig.load(file));
    }

    private T loadClaim(AdaptedKey worldKey, String id, FileConfig config) throws ModelLoadException {
        Identifier claimKey = Identifier.parse(id).orElseThrow(() -> {
            return new ModelLoadException("Invalid claim file name");
        });

        DefaultClaimDefinition definition = config.getOrSet("Settings", DefaultClaimDefinition.class,
            new DefaultClaimDefinition());
        DefaultClaimRules properties = config.getOrSet("Properties", DefaultClaimRules.class, new DefaultClaimRules());

        B builder = this.createBuilder(new DefaultClaimIdentity(claimKey, worldKey, this.domain));
        builder.definition(definition);
        builder.properties(properties);
        this.loadAdditionalData(builder, config);

        return builder.build();
    }

    protected abstract void loadAdditionalData(@NonNull B builder, FileConfig config) throws ModelLoadException;

    public T createClaim(Identifier id, World world) {
        AdaptedKey worldKey = BukkitKeys.getKey(world);

        B builder = this.createBuilder(new DefaultClaimIdentity(id, worldKey, this.domain));
        builder.definition(new DefaultClaimDefinition());
        builder.properties(new DefaultClaimRules());
        this.createAdditionalData(builder);

        return builder.build();
    }

    protected abstract void createAdditionalData(@NonNull B builder);

    public boolean deleteClaimFile(@NonNull T claim) {
        if (this.storage != null) {
            this.storage.delete(this.getClaimKey(claim.id().value(), claim.getWorldKey()));
            return true;
        }

        Path file = this.getClaimFile(claim);

        try {
            Files.deleteIfExists(file);
            return true;
        }
        catch (IOException exception) {
            this.logger.log(Level.WARNING, "Could not delete '%s' claim".formatted(claim.id()), exception);
            return false;
        }
    }

    public void writeClaim(@NonNull T claim) {
        if (this.storage != null) {
            FileConfig config = new MemoryConfig();
            this.saveData(claim, config);
            this.storage.save(ClaimRecordMapper.read(this.getClaimKey(claim.id().value(), claim.getWorldKey()), config));
            return;
        }

        Path file = this.getClaimFile(claim);

        FileConfig.load(file).edit(config -> this.saveData(claim, config));
    }

    private void saveData(@NonNull T claim, FileConfig config) {
        this.saveCommonData(claim, config);
        this.saveAdditionalData(claim, config);
    }

    protected void saveCommonData(@NonNull T claim, FileConfig config) {
        config.set("Settings", claim.definition());
        config.set("Properties", claim.getRules());
    }

    protected abstract void saveAdditionalData(@NonNull T claim, FileConfig config);
}
