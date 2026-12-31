package su.nightexpress.excellentclaims.gdp;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.codec.ConfigCodecs;
import su.nightexpress.nightcore.configuration.property.ConfigProperty;

@NullMarked
public record DatabaseSettings(boolean enabled,
                               int serverId,
                               String host,
                               int port,
                               String name,
                               String user,
                               String password) {

    private static final ConfigProperty<Boolean> ENABLED = ConfigProperty.of(ConfigCodecs.BOOLEAN,
        "Database.Enabled",
        false,
        "Saves claims and member ranks in a MariaDB or MySQL database instead of files.",
        "Claims that are still in files are copied to the database once. Their folder is then renamed to '<world>.imported'.",
        "If the database is not reachable when the server starts, the plugin does not start and claims are NOT protected.",
        "A change of the database settings needs a restart of the server."
    );

    private static final ConfigProperty<Integer> SERVER_ID = ConfigProperty.of(ConfigCodecs.INT,
        "Database.Server-Id",
        1,
        "Identifies this Minecraft server in the database: the same number as in the config of GDPResources.",
        "Give each server that uses the same database another number."
    );

    private static final ConfigProperty<String> HOST = ConfigProperty.of(ConfigCodecs.STRING,
        "Database.Host", "127.0.0.1");

    private static final ConfigProperty<Integer> PORT = ConfigProperty.of(ConfigCodecs.INT,
        "Database.Port", 3306);

    private static final ConfigProperty<String> NAME = ConfigProperty.of(ConfigCodecs.STRING,
        "Database.Name", "godigprofit");

    private static final ConfigProperty<String> USER = ConfigProperty.of(ConfigCodecs.STRING,
        "Database.User", "godigprofit");

    private static final ConfigProperty<String> PASSWORD = ConfigProperty.of(ConfigCodecs.STRING,
        "Database.Password", "");

    public static DatabaseSettings read(FileConfig config) {
        return new DatabaseSettings(
            config.getOrSet(ENABLED),
            config.getOrSet(SERVER_ID),
            config.getOrSet(HOST),
            config.getOrSet(PORT),
            config.getOrSet(NAME),
            config.getOrSet(USER),
            config.getOrSet(PASSWORD));
    }

    /** Without the password, so that it never reaches a log. */
    @Override
    public String toString() {
        return this.user + "@" + this.host + ":" + this.port + "/" + this.name;
    }
}
