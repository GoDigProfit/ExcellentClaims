package su.nightexpress.excellentclaims.gdp;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.gdp.ClaimRecord.Box;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.ChunkPosition;
import su.nightexpress.excellentclaims.gdp.ClaimRecord.Position;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentContract;
import su.nightexpress.excellentclaims.gdp.rent.RentKey;
import su.nightexpress.excellentclaims.gdp.rent.RentPayment;
import su.nightexpress.excellentclaims.gdp.rent.RentPeriod;
import su.nightexpress.excellentclaims.gdp.rent.RentTerms;
import su.nightexpress.excellentclaims.gdp.rent.RuleRequest;
import su.nightexpress.excellentclaims.gdp.rent.SavedRequest;

/**
 * The tables of this plugin. Several Minecraft servers can share them: this only reads and writes the rows of one
 * server. It keeps one connection, and makes a new one when that is lost.
 */
@NullMarked
public final class ClaimDatabase implements AutoCloseable {

    private static final int VALID_TIMEOUT_SECONDS = 5;

    private static final String CLAIM_KEY = """
          server_id INT NOT NULL,
          module VARCHAR(32) NOT NULL,
          world VARCHAR(128) NOT NULL,
          claim_id VARCHAR(128) NOT NULL,
        """;
    private static final String CLAIM_REFERENCE = """
          FOREIGN KEY (server_id, module, world, claim_id)
            REFERENCES claims_claims (server_id, module, world, claim_id) ON DELETE CASCADE
        """;
    private static final String OPTIONS = ") ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin";
    private static final String[] TABLES = {
        "CREATE TABLE IF NOT EXISTS claims_claims (" + CLAIM_KEY + """
              name TEXT NOT NULL,
              description JSON NOT NULL,
              priority INT NOT NULL,
              icon JSON NULL,
              spawn_x DOUBLE NOT NULL,
              spawn_y DOUBLE NOT NULL,
              spawn_z DOUBLE NOT NULL,
              spawn_yaw DOUBLE NOT NULL,
              spawn_pitch DOUBLE NOT NULL,
              min_x INT NULL,
              min_y INT NULL,
              min_z INT NULL,
              max_x INT NULL,
              max_y INT NULL,
              max_z INT NULL,
              PRIMARY KEY (server_id, module, world, claim_id)
            """ + OPTIONS,
        "CREATE TABLE IF NOT EXISTS claims_chunks (" + CLAIM_KEY + """
              chunk_x INT NOT NULL,
              chunk_z INT NOT NULL,
              PRIMARY KEY (server_id, module, world, claim_id, chunk_x, chunk_z),
              KEY claims_chunks_position (server_id, world, chunk_x, chunk_z),
            """ + CLAIM_REFERENCE + OPTIONS,
        "CREATE TABLE IF NOT EXISTS claims_owners (" + CLAIM_KEY + """
              player_id CHAR(36) NOT NULL,
              PRIMARY KEY (server_id, module, world, claim_id, player_id),
              KEY claims_owners_player (player_id),
            """ + CLAIM_REFERENCE + OPTIONS,
        "CREATE TABLE IF NOT EXISTS claims_members (" + CLAIM_KEY + """
              player_id CHAR(36) NOT NULL,
              rank_id VARCHAR(128) NOT NULL,
              PRIMARY KEY (server_id, module, world, claim_id, player_id),
              KEY claims_members_player (player_id),
            """ + CLAIM_REFERENCE + OPTIONS,
        "CREATE TABLE IF NOT EXISTS claims_rules (" + CLAIM_KEY + """
              rule_id VARCHAR(128) NOT NULL,
              value JSON NOT NULL,
              PRIMARY KEY (server_id, module, world, claim_id, rule_id),
            """ + CLAIM_REFERENCE + OPTIONS,
        """
            CREATE TABLE IF NOT EXISTS claims_ranks (
              server_id INT NOT NULL,
              rank_id VARCHAR(128) NOT NULL,
              name TEXT NOT NULL,
              priority INT NOT NULL,
              PRIMARY KEY (server_id, rank_id)
            """ + OPTIONS,
        """
            CREATE TABLE IF NOT EXISTS claims_rank_permissions (
              server_id INT NOT NULL,
              rank_id VARCHAR(128) NOT NULL,
              permission VARCHAR(64) NOT NULL,
              PRIMARY KEY (server_id, rank_id, permission),
              FOREIGN KEY (server_id, rank_id) REFERENCES claims_ranks (server_id, rank_id) ON DELETE CASCADE
            """ + OPTIONS,
        """
            CREATE TABLE IF NOT EXISTS claims_rule_definitions (
              server_id INT NOT NULL,
              rule_id VARCHAR(128) NOT NULL,
              name TEXT NOT NULL,
              description JSON NOT NULL,
              icon JSON NOT NULL,
              PRIMARY KEY (server_id, rule_id)
            """ + OPTIONS,
        // Not linked to claims_chunks: those rows are made again each time a claim is saved.
        "CREATE TABLE IF NOT EXISTS claims_rents (" + CLAIM_KEY + """
              chunk_x INT NOT NULL,
              chunk_z INT NOT NULL,
              purchase_price DOUBLE NOT NULL,
              rent_price DOUBLE NOT NULL,
              period_days INT NOT NULL,
              terms_changed_at DATETIME(3) NOT NULL,
              renter_id CHAR(36) NULL,
              started_at DATETIME(3) NULL,
              next_payment_at DATETIME(3) NULL,
              last_payment_at DATETIME(3) NULL,
              last_payment_amount DOUBLE NULL,
              late BOOLEAN NOT NULL,
              rules JSON NULL,
              PRIMARY KEY (server_id, module, world, claim_id, chunk_x, chunk_z),
              KEY claims_rents_renter (renter_id),
            """ + CLAIM_REFERENCE + OPTIONS,
        // Not linked to a claim, so that the history stays when the land is removed.
        "CREATE TABLE IF NOT EXISTS claims_rent_payments (payment_id CHAR(36) NOT NULL," + CLAIM_KEY + """
              chunk_x INT NOT NULL,
              chunk_z INT NOT NULL,
              renter_id CHAR(36) NOT NULL,
              owner_id CHAR(36) NOT NULL,
              kind VARCHAR(16) NOT NULL,
              amount DOUBLE NOT NULL,
              paid_at DATETIME(3) NOT NULL,
              PRIMARY KEY (payment_id),
              KEY claims_rent_payments_renter (renter_id, paid_at),
              KEY claims_rent_payments_owner (owner_id, paid_at)
            """ + OPTIONS,
        "CREATE TABLE IF NOT EXISTS claims_rent_rule_requests (request_id CHAR(36) NOT NULL," + CLAIM_KEY + """
              chunk_x INT NOT NULL,
              chunk_z INT NOT NULL,
              renter_id CHAR(36) NOT NULL,
              rule_id VARCHAR(128) NOT NULL,
              old_value JSON NULL,
              new_value JSON NULL,
              asked_by CHAR(36) NOT NULL,
              asked_at DATETIME(3) NOT NULL,
              state VARCHAR(16) NOT NULL,
              answered_by CHAR(36) NULL,
              answered_at DATETIME(3) NULL,
              PRIMARY KEY (request_id),
              KEY claims_rent_rule_requests_chunk (server_id, module, world, claim_id, chunk_x, chunk_z),
              KEY claims_rent_rule_requests_renter (renter_id, asked_at)
            """ + OPTIONS,
    };

    private static final String THIS_CLAIM = " WHERE server_id = ? AND module = ? AND world = ? AND claim_id = ?";
    private static final String THIS_WORLD = " WHERE server_id = ? AND module = ? AND world = ?";

    private final DatabaseSettings settings;
    private final int              serverId;

    private @Nullable Connection connection;

    /** Connects, and makes the tables when they do not exist yet. */
    public ClaimDatabase(DatabaseSettings settings) throws SQLException {
        this.settings = settings;
        this.serverId = settings.serverId();

        try (Statement statement = this.connect().createStatement()) {
            for (String table : TABLES) statement.execute(table);
        }
        catch (SQLException exception) {
            this.close();
            throw exception;
        }
    }

    private Connection connect() throws SQLException {
        Connection current = this.connection;
        if (current != null) {
            if (current.isValid(VALID_TIMEOUT_SECONDS)) return current;
            this.close();
        }

        try {
            // Paper contains this driver.
            Class.forName("com.mysql.cj.jdbc.Driver");
        }
        catch (ClassNotFoundException exception) {
            throw new SQLException("This server does not contain the MySQL driver", exception);
        }

        Properties options = new Properties();
        options.setProperty("user", this.settings.user());
        options.setProperty("password", this.settings.password());
        options.setProperty("sslMode", "PREFERRED");
        options.setProperty("allowPublicKeyRetrieval", "true");
        options.setProperty("connectTimeout", "5000");
        options.setProperty("socketTimeout", "20000");
        // Sends many rows at once, which matters when the database is far away.
        options.setProperty("rewriteBatchedStatements", "true");

        Connection opened = DriverManager.getConnection("jdbc:mysql://" + this.settings.host() + ":"
            + this.settings.port() + "/" + this.settings.name(), options);
        this.connection = opened;
        return opened;
    }

    public synchronized boolean isReachable() {
        try {
            this.connect();
            return true;
        }
        catch (SQLException exception) {
            return false;
        }
    }

    public synchronized boolean exists(ClaimKey key) throws SQLException {
        try (PreparedStatement query = this.connect().prepareStatement("SELECT 1 FROM claims_claims" + THIS_CLAIM)) {
            this.setKey(query, key);
            try (ResultSet row = query.executeQuery()) {
                return row.next();
            }
        }
    }

    /** The claims of one module in one world, by their id. */
    public synchronized Map<String, ClaimRecord> load(String module, String world) throws SQLException {
        Connection connection = this.connect();
        Map<String, ClaimRecord> claims = new LinkedHashMap<>();

        this.select(connection, "SELECT claim_id, name, description, priority, icon, spawn_x, spawn_y, spawn_z, "
            + "spawn_yaw, spawn_pitch, min_x, min_y, min_z, max_x, max_y, max_z FROM claims_claims", module, world,
            row -> {
                String id = row.getString(1);
                claims.put(id, new ClaimRecord(new ClaimKey(module, world, id),
                    row.getString(2),
                    ClaimRecordMapper.listFromJson(row.getString(3)),
                    row.getInt(4),
                    row.getString(5),
                    new Position(row.getDouble(6), row.getDouble(7), row.getDouble(8), row.getDouble(9),
                        row.getDouble(10)),
                    new LinkedHashSet<>(),
                    new LinkedHashMap<>(),
                    new LinkedHashMap<>(),
                    new LinkedHashSet<>(),
                    readBox(row)));
            });

        this.select(connection, "SELECT claim_id, chunk_x, chunk_z FROM claims_chunks", module, world, row -> {
            ClaimRecord claim = claims.get(row.getString(1));
            if (claim != null) claim.chunks().add(new ChunkPosition(row.getInt(2), row.getInt(3)));
        });
        this.select(connection, "SELECT claim_id, player_id FROM claims_owners", module, world, row -> {
            ClaimRecord claim = claims.get(row.getString(1));
            if (claim != null) claim.owners().add(UUID.fromString(row.getString(2)));
        });
        this.select(connection, "SELECT claim_id, player_id, rank_id FROM claims_members", module, world, row -> {
            ClaimRecord claim = claims.get(row.getString(1));
            if (claim != null) claim.members().put(UUID.fromString(row.getString(2)), row.getString(3));
        });
        this.select(connection, "SELECT claim_id, rule_id, value FROM claims_rules", module, world, row -> {
            ClaimRecord claim = claims.get(row.getString(1));
            if (claim != null) claim.rules().put(row.getString(2), row.getString(3));
        });

        return claims;
    }

    private static @Nullable Box readBox(ResultSet row) throws SQLException {
        int minX = row.getInt(11);
        if (row.wasNull()) return null;

        return new Box(minX, row.getInt(12), row.getInt(13), row.getInt(14), row.getInt(15), row.getInt(16));
    }

    private interface RowReader {
        void read(ResultSet row) throws SQLException;
    }

    private void select(Connection connection, String sql, String module, String world,
                        RowReader reader) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(sql + THIS_WORLD)) {
            query.setInt(1, this.serverId);
            query.setString(2, module);
            query.setString(3, world);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) reader.read(row);
            }
        }
    }

    /** Saves these claims, all or none. */
    public synchronized void save(Collection<ClaimRecord> claims) throws SQLException {
        this.inTransaction(connection -> {
            for (ClaimRecord claim : claims) this.save(connection, claim);
        });
    }

    private void save(Connection connection, ClaimRecord claim) throws SQLException {
        ClaimKey key = claim.key();

        try (PreparedStatement save = connection.prepareStatement("""
            INSERT INTO claims_claims (server_id, module, world, claim_id, name, description, priority, icon,
              spawn_x, spawn_y, spawn_z, spawn_yaw, spawn_pitch, min_x, min_y, min_z, max_x, max_y, max_z)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description),
              priority = VALUES(priority), icon = VALUES(icon), spawn_x = VALUES(spawn_x), spawn_y = VALUES(spawn_y),
              spawn_z = VALUES(spawn_z), spawn_yaw = VALUES(spawn_yaw), spawn_pitch = VALUES(spawn_pitch),
              min_x = VALUES(min_x), min_y = VALUES(min_y), min_z = VALUES(min_z), max_x = VALUES(max_x),
              max_y = VALUES(max_y), max_z = VALUES(max_z)""")) {
            this.setKey(save, key);
            save.setString(5, claim.name());
            save.setString(6, ClaimRecordMapper.toJson(claim.description()));
            save.setInt(7, claim.priority());
            save.setString(8, claim.icon());
            save.setDouble(9, claim.spawn().x());
            save.setDouble(10, claim.spawn().y());
            save.setDouble(11, claim.spawn().z());
            save.setDouble(12, claim.spawn().yaw());
            save.setDouble(13, claim.spawn().pitch());
            setBox(save, claim.box());
            save.executeUpdate();
        }

        this.replace(connection, key, "claims_chunks", "chunk_x, chunk_z", claim.chunks(), (save, chunk) -> {
            save.setInt(5, chunk.x());
            save.setInt(6, chunk.z());
        });
        this.replace(connection, key, "claims_owners", "player_id", claim.owners(),
            (save, owner) -> save.setString(5, owner.toString()));
        this.replace(connection, key, "claims_members", "player_id, rank_id", claim.members().entrySet(),
            (save, member) -> {
                save.setString(5, member.getKey().toString());
                save.setString(6, member.getValue());
            });
        this.replace(connection, key, "claims_rules", "rule_id, value", claim.rules().entrySet(), (save, rule) -> {
            save.setString(5, rule.getKey());
            save.setString(6, rule.getValue());
        });
    }

    private static void setBox(PreparedStatement save, @Nullable Box box) throws SQLException {
        if (box == null) {
            for (int column = 14; column <= 19; column++) save.setNull(column, Types.INTEGER);
            return;
        }
        save.setInt(14, box.minX());
        save.setInt(15, box.minY());
        save.setInt(16, box.minZ());
        save.setInt(17, box.maxX());
        save.setInt(18, box.maxY());
        save.setInt(19, box.maxZ());
    }

    private interface RowWriter<T> {
        void write(PreparedStatement save, T value) throws SQLException;
    }

    /** Makes the rows of a claim in one table the same as the values. */
    private <T> void replace(Connection connection, ClaimKey key, String table, String columns, Collection<T> values,
                             RowWriter<T> writer) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM " + table + THIS_CLAIM)) {
            this.setKey(delete, key);
            delete.executeUpdate();
        }
        if (values.isEmpty()) return;

        String marks = ", ?".repeat(columns.split(",").length);
        try (PreparedStatement save = connection.prepareStatement("INSERT INTO " + table
            + " (server_id, module, world, claim_id, " + columns + ") VALUES (?, ?, ?, ?" + marks + ")")) {
            for (T value : values) {
                this.setKey(save, key);
                writer.write(save, value);
                save.addBatch();
            }
            save.executeBatch();
        }
    }

    /** The rows of the other tables are deleted with the claim. */
    public synchronized void delete(ClaimKey key) throws SQLException {
        try (PreparedStatement delete = this.connect().prepareStatement("DELETE FROM claims_claims" + THIS_CLAIM)) {
            this.setKey(delete, key);
            delete.executeUpdate();
        }
    }

    /** Makes the ranks in the database the same as these. */
    public synchronized void saveRanks(List<RankRecord> ranks) throws SQLException {
        this.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM claims_ranks WHERE server_id = ?")) {
                delete.setInt(1, this.serverId);
                delete.executeUpdate();
            }
            try (PreparedStatement saveRank = connection.prepareStatement(
                "INSERT INTO claims_ranks (server_id, rank_id, name, priority) VALUES (?, ?, ?, ?)");
                 PreparedStatement savePermission = connection.prepareStatement(
                     "INSERT INTO claims_rank_permissions (server_id, rank_id, permission) VALUES (?, ?, ?)")) {
                for (RankRecord rank : ranks) {
                    saveRank.setInt(1, this.serverId);
                    saveRank.setString(2, rank.id());
                    saveRank.setString(3, rank.name());
                    saveRank.setInt(4, rank.priority());
                    saveRank.addBatch();
                    for (String permission : rank.permissions()) {
                        savePermission.setInt(1, this.serverId);
                        savePermission.setString(2, rank.id());
                        savePermission.setString(3, permission);
                        savePermission.addBatch();
                    }
                }
                saveRank.executeBatch();
                savePermission.executeBatch();
            }
        });
    }

    /** Makes the rule definitions in the database the same as these. */
    public synchronized void saveRules(List<RuleRecord> rules) throws SQLException {
        this.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM claims_rule_definitions WHERE server_id = ?")) {
                delete.setInt(1, this.serverId);
                delete.executeUpdate();
            }
            try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO claims_rule_definitions (server_id, rule_id, name, description, icon)
                VALUES (?, ?, ?, ?, ?)""")) {
                for (RuleRecord rule : rules) {
                    save.setInt(1, this.serverId);
                    save.setString(2, rule.id());
                    save.setString(3, rule.name());
                    save.setString(4, ClaimRecordMapper.toJson(rule.description()));
                    save.setString(5, rule.icon());
                    save.addBatch();
                }
                save.executeBatch();
            }
        });
    }

    public synchronized List<ChunkRent> loadRents() throws SQLException {
        Map<RentKey, List<RuleRequest>> requests = this.loadRequests();
        List<ChunkRent> rents = new ArrayList<>();
        try (PreparedStatement query = this.connect().prepareStatement("""
            SELECT module, world, claim_id, chunk_x, chunk_z, purchase_price, rent_price, period_days, terms_changed_at,
              renter_id, started_at, next_payment_at, last_payment_at, last_payment_amount, late, rules
            FROM claims_rents WHERE server_id = ?""")) {
            query.setInt(1, this.serverId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) rents.add(readRent(row, requests));
            }
        }
        return rents;
    }

    private static ChunkRent readRent(ResultSet row, Map<RentKey, List<RuleRequest>> requests) throws SQLException {
        RentKey key = new RentKey(new ClaimKey(row.getString(1), row.getString(2), row.getString(3)), row.getInt(4),
            row.getInt(5));
        RentTerms terms = new RentTerms(row.getDouble(6), row.getDouble(7), RentPeriod.ofDays(row.getInt(8)));

        String renter = row.getString(10);
        RentContract contract = null;
        if (renter != null) {
            contract = new RentContract(UUID.fromString(renter), readTime(row, 11), readTime(row, 12),
                row.getObject(13) == null ? null : readTime(row, 13), row.getDouble(14), row.getBoolean(15),
                ClaimRecordMapper.rulesFromJson(row.getString(16)),
                List.copyOf(requests.getOrDefault(key, List.of())));
        }
        return new ChunkRent(key, terms, readTime(row, 9), contract);
    }

    /** The rule requests of the players who rent a chunk now. Those of earlier renters stay in the database. */
    private Map<RentKey, List<RuleRequest>> loadRequests() throws SQLException {
        Map<RentKey, List<RuleRequest>> requests = new HashMap<>();
        try (PreparedStatement query = this.connect().prepareStatement("""
            SELECT module, world, claim_id, chunk_x, chunk_z, request_id, asked_by, asked_at, rule_id, old_value,
              new_value, state, answered_by, answered_at
            FROM claims_rent_rule_requests JOIN claims_rents
              USING (server_id, module, world, claim_id, chunk_x, chunk_z, renter_id)
            WHERE server_id = ? AND asked_at >= started_at ORDER BY asked_at, rule_id""")) {
            query.setInt(1, this.serverId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    RentKey key = new RentKey(new ClaimKey(row.getString(1), row.getString(2), row.getString(3)),
                        row.getInt(4), row.getInt(5));
                    String answeredBy = row.getString(13);
                    requests.computeIfAbsent(key, chunk -> new ArrayList<>()).add(new RuleRequest(
                        UUID.fromString(row.getString(6)), UUID.fromString(row.getString(7)), readTime(row, 8),
                        row.getString(9), row.getString(10), row.getString(11),
                        RuleRequest.State.valueOf(row.getString(12)),
                        answeredBy == null ? null : UUID.fromString(answeredBy),
                        row.getObject(14) == null ? null : readTime(row, 14)));
                }
            }
        }
        return requests;
    }

    /** The database has times in UTC, whatever the time zone of the server is. */
    private static long readTime(ResultSet row, int column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static LocalDateTime toTime(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC);
    }

    public synchronized void saveRent(ChunkRent rent) throws SQLException {
        try (PreparedStatement save = this.connect().prepareStatement("""
            REPLACE INTO claims_rents (server_id, module, world, claim_id, chunk_x, chunk_z, purchase_price, rent_price,
              period_days, terms_changed_at, renter_id, started_at, next_payment_at, last_payment_at,
              last_payment_amount, late, rules)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
            this.setKey(save, rent.key());
            save.setDouble(7, rent.terms().purchasePrice());
            save.setDouble(8, rent.terms().rentPrice());
            save.setInt(9, rent.terms().period().days());
            save.setObject(10, toTime(rent.termsChangedAt()));

            RentContract contract = rent.contract();
            for (int column = 11; column <= 17; column++) save.setObject(column, null);
            save.setBoolean(16, contract != null && contract.late());
            if (contract != null) {
                save.setString(11, contract.renter().toString());
                save.setObject(12, toTime(contract.startedAt()));
                save.setObject(13, toTime(contract.nextPaymentAt()));
                if (contract.lastPaymentAt() != null) {
                    save.setObject(14, toTime(contract.lastPaymentAt()));
                    save.setDouble(15, contract.lastPaymentAmount());
                }
                save.setString(17, ClaimRecordMapper.rulesToJson(contract.rules()));
            }
            save.executeUpdate();
        }
    }

    public synchronized void deleteRent(RentKey key) throws SQLException {
        try (PreparedStatement delete = this.connect().prepareStatement(
            "DELETE FROM claims_rents" + THIS_CLAIM + " AND chunk_x = ? AND chunk_z = ?")) {
            this.setKey(delete, key);
            delete.executeUpdate();
        }
    }

    public synchronized void savePayment(RentPayment payment) throws SQLException {
        // It can be there already, when the connection was lost right after it was saved.
        try (PreparedStatement save = this.connect().prepareStatement("""
            INSERT IGNORE INTO claims_rent_payments (server_id, module, world, claim_id, chunk_x, chunk_z, payment_id,
              renter_id, owner_id, kind, amount, paid_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
            this.setKey(save, payment.key());
            save.setString(7, payment.id().toString());
            save.setString(8, payment.renter().toString());
            save.setString(9, payment.owner().toString());
            save.setString(10, payment.kind().name());
            save.setDouble(11, payment.amount());
            save.setObject(12, toTime(payment.paidAt()));
            save.executeUpdate();
        }
    }

    public synchronized void saveRequest(SavedRequest saved) throws SQLException {
        RuleRequest request = saved.request();
        try (PreparedStatement save = this.connect().prepareStatement("""
            REPLACE INTO claims_rent_rule_requests (server_id, module, world, claim_id, chunk_x, chunk_z, request_id,
              renter_id, rule_id, old_value, new_value, asked_by, asked_at, state, answered_by, answered_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
            this.setKey(save, saved.key());
            save.setString(7, request.id().toString());
            save.setString(8, saved.renter().toString());
            save.setString(9, request.rule());
            save.setString(10, request.oldValue());
            save.setString(11, request.newValue());
            save.setString(12, request.askedBy().toString());
            save.setObject(13, toTime(request.askedAt()));
            save.setString(14, request.state().name());
            save.setString(15, request.answeredBy() == null ? null : request.answeredBy().toString());
            save.setObject(16, request.answeredAt() == null ? null : toTime(request.answeredAt()));
            save.executeUpdate();
        }
    }

    private void setKey(PreparedStatement statement, RentKey key) throws SQLException {
        this.setKey(statement, key.land());
        statement.setInt(5, key.chunkX());
        statement.setInt(6, key.chunkZ());
    }

    private void setKey(PreparedStatement statement, ClaimKey key) throws SQLException {
        statement.setInt(1, this.serverId);
        statement.setString(2, key.module());
        statement.setString(3, key.world());
        statement.setString(4, key.id());
    }

    private interface Work {
        void run(Connection connection) throws SQLException;
    }

    private void inTransaction(Work work) throws SQLException {
        Connection connection = this.connect();
        try {
            connection.setAutoCommit(false);
            work.run(connection);
            connection.commit();
            connection.setAutoCommit(true);
        }
        catch (SQLException | RuntimeException exception) {
            // The database undoes an unfinished transaction when its connection closes.
            this.close();
            throw exception;
        }
    }

    @Override
    public synchronized void close() {
        Connection current = this.connection;
        this.connection = null;
        if (current == null) return;

        try {
            current.close();
        }
        catch (SQLException ignored) {
            // It was already lost.
        }
    }
}
