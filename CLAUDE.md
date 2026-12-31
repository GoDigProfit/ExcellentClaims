# ExcellentClaims (Go Dig Profit fork)

Paper plugin (Java 25) that protects land: players claim chunks, invite members with ranks, and set rules. This is a fork of NightExpress's plugin. It adds storage in the MariaDB of the web server. `README.md` has the setup of the database and its tables. Documentation of the plugin: https://nightexpressdev.com/excellentclaims/

## Commands

There is no Gradle wrapper in the repo. Use Gradle 9.9 with a JDK 25, which the build asks for.

- `gradle build`: compile, test and make `plugin/build/libs/ExcellentClaims-<version>-premium.jar`, the full version. This is the one on the server
- `gradle -Plite :plugin:shadowJar`: the free version (`-lite.jar`), without Regions and Wilderness
- `gradle :core:test`: tests only. They need no server and no database

With a newer JDK only, pass an init script (`-I`) that sets the toolchain to that JDK and `options.release` to 25.

## Structure

- `api`: what other plugins use. `core`: the shared base of all claims. `plugin`: the main class (`ExcellentClaimsPlugin`) and the engine that starts the modules, loads worlds and saves changes
- `module-lands`: claims of chunks. `module-regions`: claims of a box, with the selection wand. `module-wilderness`: the rules of unclaimed land
- `module-ranks`: ranks of members, from `config/ranks/ranks.yml`. `module-rules`: the rules. `module-admin`: admin mode. `module-highlight` and `integration-*`: borders, which need ProtocolLib or packetevents
- `premium`: its presence in the jar turns on the paid features

### Database: `core`, package `su.nightexpress.excellentclaims.gdp`

- `GdpConfiguration`: reads `config/database.yml` (`DatabaseSettings`) and starts the storage. When it is off, the plugin uses files as before
- `ClaimStorage`: keeps changes in memory until its own thread has saved them, and copies old claim files to the database once
- `ClaimDatabase`: the tables. The only class with SQL
- `ClaimRecord`: everything saved about a claim. `ClaimRecordMapper`: translates between it and the content of a claim file, which the plugin's own codecs read and write (`MemoryConfig`)
- `ChangeLimiter`: how many changes a player can make in a period. `RuleChangeGuard` (in `module-rules`, package `gdp.rules`) uses it for the rules menu
- `RulesAPIProvider` saves a changed rule at once when the database is on
- `AbstractDataService.saveLand` saves new claims and changed chunks at once when the database is on
- `ClaimAutoSaveController` saves the other changes every second when the database is on
- `AbstractClaimIOService` chooses between files and database for all kinds of claims

## Rules

- Keep our code in the `gdp` package and change the original files as little as possible, so that updates of the original plugin are easy to merge.
- The main server thread never waits for a save. It only waits for the database when the plugin starts and when a world loads.
- Never go on without the claims when the database can not be read: land would lose its protection, and others could claim it.
- A new value in a claim needs its path in `ClaimRecordMapper`, a column or table in `ClaimDatabase`, and a test. Otherwise it is lost with the database on. A new rule needs nothing.
- `CREATE TABLE IF NOT EXISTS` does not change existing tables: a change needs an `ALTER TABLE` for databases that already have them.
- The plugin only uses the rows of its own `server_id`. The tables are only read when a world loads, so other programs must not write to them.
- The config files are the source of the ranks (`config/ranks/ranks.yml`) and of the names, descriptions and icons of the rules (`rules/`). The database only has a copy, made at each start and reload.
- The MySQL driver comes from Paper.
- The code is written for nightcore 2.17.2, the version on the server. Check `MemoryConfig` after an update: it depends on how nightcore's `FileConfig` works.
- Keep `README.md` and this file up to date.

## Testing on a server

Use a separate throwaway server and database, never the real ones. Compare all claims before and after a restart, and also test the copy of files, a deleted claim, a database that goes away while the server runs, and one that is off at the start.
