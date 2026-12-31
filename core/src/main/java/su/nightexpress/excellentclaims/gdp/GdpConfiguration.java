package su.nightexpress.excellentclaims.gdp;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.logging.Logger;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.ClaimsConstants;
import su.nightexpress.excellentclaims.api.core.DependencyContainer;
import su.nightexpress.nightcore.config.FileConfig;

/** Turns on the database when config/database.yml says so. Without it, the plugin keeps using files. */
@NullMarked
public final class GdpConfiguration {

    private static final String CONFIG_FILE = "database.yml";

    private GdpConfiguration() {
    }

    /**
     * Registers the {@link ClaimStorage}, if the database is enabled.
     *
     * @throws IllegalStateException if the database is enabled but not reachable. Starting with files instead would
     *                               split the claims over two places
     */
    public static @Nullable ClaimStorage configure(DependencyContainer container) {
        Path file = container.get(ClaimPlugin.class).dataPath().resolve(ClaimsConstants.DIR_CONFIG).resolve(CONFIG_FILE);
        FileConfig config = FileConfig.load(file);
        DatabaseSettings.read(config);
        // nightcore only writes the comments of settings that exist, so a new file needs a second time.
        DatabaseSettings settings = DatabaseSettings.read(config);
        config.saveChanges();

        if (!settings.enabled()) return null;

        Logger logger = container.get(Logger.class);
        try {
            ClaimStorage storage = new ClaimStorage(logger, new ClaimDatabase(settings));
            container.register(ClaimStorage.class, storage);
            logger.info("Claims are saved in the database " + settings + ".");
            return storage;
        }
        catch (SQLException exception) {
            throw new IllegalStateException("Could not connect to the database " + settings
                + ". Claims are NOT protected until this is fixed: see config/" + CONFIG_FILE, exception);
        }
    }
}
