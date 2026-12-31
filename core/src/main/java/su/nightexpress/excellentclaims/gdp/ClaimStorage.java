package su.nightexpress.excellentclaims.gdp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.core.LifecycleComponent;
import su.nightexpress.excellentclaims.api.rank.Rank;
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.util.FileUtil;

/**
 * Keeps the claims in the database. Changes wait in memory until a thread of its own has saved them, so the game never
 * waits for a save, and none is lost while the database is away for a moment. Only loading a world waits.
 */
@NullMarked
public final class ClaimStorage implements LifecycleComponent {

    private static final long RETRY_SECONDS         = 10;
    private static final long SHUTDOWN_WAIT_SECONDS = 30;
    private static final int  LOAD_ATTEMPTS         = 3;

    private final Logger                   logger;
    private final ClaimDatabase            database;
    private final ScheduledExecutorService worker;

    /** The last state of each changed claim. Empty when the claim was deleted. */
    private final Map<ClaimKey, Optional<ClaimRecord>> pending = new LinkedHashMap<>();
    /** The changes whose failure is already in the log. */
    private final Set<Object>                          reported = new HashSet<>();
    /** Copies of config files that are not in the database yet, by what they contain. */
    private final Map<String, Work>                    pendingCopies = new LinkedHashMap<>();

    public ClaimStorage(Logger logger, ClaimDatabase database) {
        this.logger = logger;
        this.database = database;
        this.worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "ExcellentClaims database");
            thread.setDaemon(true);
            return thread;
        });
        this.worker.scheduleWithFixedDelay(this::flush, RETRY_SECONDS, RETRY_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public void start() {

    }

    @Override
    public void reload() {

    }

    /** Saves what is left. The claims must be saved into this storage before. */
    @Override
    public void shutdown() {
        this.worker.shutdown();
        try {
            if (!this.worker.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) this.worker.shutdownNow();
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }

        this.flush();
        synchronized (this.pending) {
            if (!this.pending.isEmpty()) {
                this.logger.severe("The database is not reachable. The last changes of these claims are lost: "
                    + this.pending.keySet());
            }
        }
        this.database.close();
    }

    public void save(ClaimRecord claim) {
        this.change(claim.key(), Optional.of(claim));
    }

    public void delete(ClaimKey key) {
        this.change(key, Optional.empty());
    }

    private void change(ClaimKey key, Optional<ClaimRecord> claim) {
        synchronized (this.pending) {
            this.pending.put(key, claim);
        }
        this.flushSoon();
    }

    public void saveRanks(Collection<Rank> ranks) {
        List<RankRecord> records = ranks.stream().map(RankRecord::of).toList();
        this.copy("the member ranks", () -> this.database.saveRanks(records));
    }

    public void saveRules(Collection<? extends ClaimRule<?>> rules) {
        List<RuleRecord> records = rules.stream().map(RuleRecord::of).toList();
        this.copy("the names and icons of the rules", () -> this.database.saveRules(records));
    }

    private void copy(String what, Work work) {
        synchronized (this.pending) {
            this.pendingCopies.put(what, work);
        }
        this.flushSoon();
    }

    private void flushSoon() {
        // After the shutdown began, shutdown() itself saves what is left.
        if (!this.worker.isShutdown()) this.worker.execute(this::flush);
    }

    private void flush() {
        Map<String, Work> copies;
        Map<ClaimKey, Optional<ClaimRecord>> changes;
        synchronized (this.pending) {
            copies = new LinkedHashMap<>(this.pendingCopies);
            changes = new LinkedHashMap<>(this.pending);
        }

        for (Map.Entry<String, Work> copy : copies.entrySet()) {
            if (this.attempt(copy.getKey(), copy.getValue())) {
                synchronized (this.pending) {
                    this.pendingCopies.remove(copy.getKey(), copy.getValue());
                }
            }
            else if (!this.database.isReachable()) return;
        }

        // Each claim on its own, so that one that can not be saved does not stop the others.
        for (Map.Entry<ClaimKey, Optional<ClaimRecord>> change : changes.entrySet()) {
            ClaimKey key = change.getKey();
            Optional<ClaimRecord> claim = change.getValue();
            boolean saved = this.attempt(key, () -> {
                if (claim.isPresent()) this.database.save(List.of(claim.get()));
                else this.database.delete(key);
            });
            if (!saved) {
                // Otherwise every claim would wait for its own timeout.
                if (!this.database.isReachable()) return;
                continue;
            }

            synchronized (this.pending) {
                // It stays when it changed again in the meantime.
                if (this.pending.get(key) == claim) this.pending.remove(key);
            }
        }
    }

    private interface Work {
        void run() throws SQLException;
    }

    private boolean attempt(Object what, Work work) {
        try {
            work.run();
            if (this.reported.remove(what)) this.logger.info("Saved " + what + " in the database after all.");
            return true;
        }
        catch (SQLException | RuntimeException exception) {
            if (this.reported.add(what)) {
                this.logger.log(Level.SEVERE, "Could not save " + what + " in the database. Trying again every "
                    + RETRY_SECONDS + " seconds.", exception);
            }
            return false;
        }
    }

    public boolean exists(ClaimKey key) {
        synchronized (this.pending) {
            Optional<ClaimRecord> change = this.pending.get(key);
            if (change != null) return change.isPresent();
        }
        return this.load("claim " + key, () -> this.database.exists(key));
    }

    /**
     * Reads the claims of one module in one world.
     *
     * @param files the folder where the plugin kept them before. Its claims are copied to the database once
     * @throws IllegalStateException if the database can not be read. Going on without the claims would leave them
     *                               without protection, and let players claim the same land again
     */
    public Collection<ClaimRecord> load(String module, String world, Path files) {
        Map<ClaimKey, Optional<ClaimRecord>> changes;
        synchronized (this.pending) {
            changes = new LinkedHashMap<>(this.pending);
        }

        Map<String, ClaimRecord> claims = this.load(module + " of " + world, () -> {
            Map<String, ClaimRecord> saved = this.database.load(module, world);
            this.importFiles(module, world, files, saved);
            return saved;
        });

        changes.forEach((key, claim) -> {
            if (!key.module().equals(module) || !key.world().equals(world)) return;

            if (claim.isPresent()) claims.put(key.id(), claim.get());
            else claims.remove(key.id());
        });
        return claims.values();
    }

    private interface Query<T> {
        T run() throws SQLException;
    }

    private <T> T load(String what, Query<T> query) {
        SQLException failure = null;
        for (int attempt = 0; attempt < LOAD_ATTEMPTS; attempt++) {
            try {
                return query.run();
            }
            catch (SQLException exception) {
                failure = exception;
            }
        }
        throw new IllegalStateException("Could not read the " + what + " from the database", failure);
    }

    private void importFiles(String module, String world, Path directory,
                             Map<String, ClaimRecord> saved) throws SQLException {
        if (!Files.isDirectory(directory)) return;

        List<ClaimRecord> imported = new ArrayList<>();
        for (Path file : FileUtil.findYamlFiles(directory)) {
            String id = FileUtil.getNameWithoutExtension(file);
            // The database is newer than the file.
            if (saved.containsKey(id)) continue;

            try {
                imported.add(ClaimRecordMapper.read(new ClaimKey(module, world, id), FileConfig.load(file)));
            }
            catch (RuntimeException exception) {
                this.logger.log(Level.SEVERE, "Could not copy the claim '" + file + "' to the database.", exception);
            }
        }

        this.database.save(imported);
        imported.forEach(claim -> saved.put(claim.key().id(), claim));
        this.logger.info("Copied " + imported.size() + " " + module + " of " + world + " from files to the database.");

        // Otherwise a claim that is deleted later would come back from its file.
        Path backup = directory.resolveSibling(directory.getFileName() + ".imported");
        if (Files.exists(backup)) backup = directory.resolveSibling(backup.getFileName() + "-" + System.currentTimeMillis());
        try {
            Files.move(directory, backup);
        }
        catch (IOException exception) {
            this.logger.log(Level.SEVERE, "Could not rename '" + directory + "'. Please move it away yourself: "
                + "claims that are deleted come back as long as it is there.", exception);
        }
    }
}
