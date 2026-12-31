package su.nightexpress.excellentclaims.gdp;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.logging.Logger;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.ClaimsConstants;
import su.nightexpress.excellentclaims.api.core.ComponentCore;
import su.nightexpress.excellentclaims.api.core.DependencyContainer;
import su.nightexpress.excellentclaims.gdp.rent.RentRegistry;

/** Starts what the features of this fork share: their settings, and the database when it is turned on. */
@NullMarked
public final class GdpConfiguration {

    private GdpConfiguration() {
    }

    /**
     * Registers the {@link GdpSettings}. With the database also the {@link ClaimStorage} and the {@link RentRegistry}.
     * Without it, the plugin keeps using files.
     * <p>
     * Call it before anything else is registered in the core: the first component shuts down last, after all claims
     * were saved into the storage.
     *
     * @throws IllegalStateException if the database is enabled but not reachable. Starting with files instead would
     *                               split the claims over two places
     */
    public static void configure(DependencyContainer container, ComponentCore core) {
        ClaimPlugin plugin = container.get(ClaimPlugin.class);
        Logger logger = container.get(Logger.class);
        plugin.injectLang(GdpLang.class);

        Path directory = plugin.dataPath().resolve(ClaimsConstants.DIR_CONFIG);
        GdpSettings settings = new GdpSettings(directory, logger);
        container.register(GdpSettings.class, settings);
        core.register(settings);

        DatabaseSettings database = settings.database();
        if (!database.enabled()) return;

        ClaimStorage storage;
        try {
            storage = new ClaimStorage(logger, new ClaimDatabase(database));
        }
        catch (SQLException exception) {
            throw new IllegalStateException("Could not connect to the database " + database
                + ". Claims are NOT protected until this is fixed: see config/" + GdpSettings.FILE, exception);
        }
        container.register(ClaimStorage.class, storage);
        core.register(storage);
        container.register(RentRegistry.class, new RentRegistry(storage));
        logger.info("Claims are saved in the database " + database + ".");
    }
}
