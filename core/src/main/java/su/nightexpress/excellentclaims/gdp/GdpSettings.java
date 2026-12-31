package su.nightexpress.excellentclaims.gdp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.core.LifecycleComponent;
import su.nightexpress.excellentclaims.gdp.rent.RentSettings;
import su.nightexpress.nightcore.config.FileConfig;

/** Everything in config/gdp.yml: the settings of all features that this fork adds. */
@NullMarked
public final class GdpSettings implements LifecycleComponent {

    public static final String FILE = "gdp.yml";

    private static final String OLD_DATABASE_FILE = "database.yml";
    private static final String OLD_RULES_FILE    = "rules/settings.yml";
    private static final String OLD_CHANGE_LIMIT  = "Rules.Change-Limit";

    private final Path             file;
    private final DatabaseSettings database;

    // Rules can be evaluated on other threads.
    private volatile RuleChangeLimit ruleChangeLimit;
    private volatile RentSettings    rent;

    /** @param directory the config folder of the plugin */
    public GdpSettings(Path directory, Logger logger) {
        this.file = directory.resolve(FILE);
        if (!Files.exists(this.file)) moveOldSettings(directory, this.file, logger);

        FileConfig config = this.read();
        this.database = DatabaseSettings.read(config);
        this.ruleChangeLimit = RuleChangeLimit.read(config);
        this.rent = RentSettings.read(config);
    }

    private FileConfig read() {
        FileConfig config = FileConfig.load(this.file);
        // nightcore only writes the comments of settings that exist, so a new file needs a second time.
        for (int time = 0; time < 2; time++) {
            DatabaseSettings.read(config);
            RuleChangeLimit.read(config);
            RentSettings.read(config);
        }
        config.saveChanges();
        return config;
    }

    /**
     * Before, these settings were in two other files. Without this, an updated server would start with the database
     * turned off, and so without its claims.
     */
    static void moveOldSettings(Path directory, Path file, Logger logger) {
        Path oldDatabase = directory.resolve(OLD_DATABASE_FILE);
        Path oldRules = directory.resolve(OLD_RULES_FILE);
        FileConfig rules = Files.exists(oldRules) ? FileConfig.load(oldRules) : null;
        boolean hasLimit = rules != null && rules.contains(OLD_CHANGE_LIMIT);
        if (!Files.exists(oldDatabase) && !hasLimit) return;

        FileConfig config = FileConfig.load(file);
        if (Files.exists(oldDatabase)) {
            FileConfig database = FileConfig.load(oldDatabase);
            for (String name : new String[]{"Enabled", "Server-Id"}) {
                copy(database, name, config, "Database." + name);
            }
            for (String name : new String[]{"Host", "Port", "Name", "User", "Password"}) {
                copy(database, "Database." + name, config, "Database." + name);
            }
        }
        if (hasLimit) {
            for (String name : new String[]{"Max-Changes", "Seconds", "Message-Seconds"}) {
                copy(rules, OLD_CHANGE_LIMIT + "." + name, config, "Rule-Change-Limit." + name);
            }
        }
        config.save();

        if (hasLimit) {
            rules.remove(OLD_CHANGE_LIMIT);
            rules.save();
        }
        if (Files.exists(oldDatabase)) {
            try {
                Files.move(oldDatabase, directory.resolve(OLD_DATABASE_FILE + ".old"));
            }
            catch (IOException exception) {
                logger.log(Level.WARNING, "Could not rename config/" + OLD_DATABASE_FILE + ". It is not used any more.",
                    exception);
            }
        }
        logger.info("The settings of the database and of the rule changes are now in config/" + FILE + ".");
    }

    private static void copy(FileConfig from, String path, FileConfig to, String newPath) {
        Object value = from.get(path);
        if (value != null) to.set(newPath, value);
    }

    @Override
    public void start() {

    }

    /** The database settings stay the same until a restart. */
    @Override
    public void reload() {
        FileConfig config = this.read();
        this.ruleChangeLimit = RuleChangeLimit.read(config);
        this.rent = RentSettings.read(config);
    }

    @Override
    public void shutdown() {

    }

    public DatabaseSettings database() {
        return this.database;
    }

    public RuleChangeLimit ruleChangeLimit() {
        return this.ruleChangeLimit;
    }

    public RentSettings rent() {
        return this.rent;
    }
}
