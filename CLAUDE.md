# ExcellentClaims (Go Dig Profit fork)

Paper plugin (Java 25) that protects land: players claim chunks, invite members with ranks, and set rules. This is a fork of NightExpress's plugin. It adds storage in the MariaDB of the web server, and chunks that players can rent. `README.md` has the setup, the tables and how renting works. Documentation of the plugin: https://nightexpressdev.com/excellentclaims/

## Commands

There is no Gradle wrapper in the repo. Use Gradle 9.9 with a JDK 25, which the build asks for.

- `gradle build`: compile, test and make `plugin/build/libs/ExcellentClaims-<original version>-GDP-<our version>.jar`, the full version. This is the one on the server
- `gradle -Plite :plugin:shadowJar`: the free version (`-lite.jar`), without Regions and Wilderness
- `gradle :core:test`: tests only. They need no server and no database

The version is `<original version>-GDP-<our version>`, such as `2.2.0-GDP-1.0.0`, in the jar name and in `plugin.yml`. Both parts are at the top of `build.gradle.kts`:

- `gdpVersion` is ours. Raise it with every version that goes on the server: the last number for a fix, the middle one for a new feature, the first one for a change that needs work on the server or in other programs
- `originalVersion` is the version of NightExpress's plugin. Change it only after merging a newer one, and keep counting `gdpVersion`

The jar name changes with each version, so remove the old jar from `plugins` when you add a new one. Two of them are the same plugin twice.

With a newer JDK only, pass an init script (`-I`) that sets the toolchain to that JDK and `options.release` to 25.

## Structure

- `api`: what other plugins use. `core`: the shared base of all claims. `plugin`: the main class (`ExcellentClaimsPlugin`) and the engine that starts the modules, loads worlds and saves changes
- `module-lands`: claims of chunks. `module-regions`: claims of a box, with the selection wand. `module-wilderness`: the rules of unclaimed land
- `module-ranks`: ranks of members, from `config/ranks/ranks.yml`. `module-rules`: the rules. `module-admin`: admin mode. `module-highlight` and `integration-*`: borders, which need ProtocolLib or packetevents
- `premium`: its presence in the jar turns on the paid features

### Our code: packages `su.nightexpress.excellentclaims.gdp`

- `GdpSettings`: everything in `config/gdp.yml`, the only config file for our features. It also moves the settings of older versions there (`database.yml` and `Rules.Change-Limit`)
- `GdpLang`: our messages. Those about renting are in `RentLang`
- `GdpConfiguration`: starts the settings and the storage. When the database is off, the plugin uses files as before
- `ClaimStorage`: keeps changes in memory until its own thread has saved them, and copies old claim files to the database once
- `ClaimDatabase`: the tables. The only class with SQL
- `ClaimRecord`: everything saved about a claim. `ClaimRecordMapper`: translates between it and the content of a claim file, which the plugin's own codecs read and write (`MemoryConfig`)
- `ChangeLimiter`: how many changes a player can make in a period. `RuleChangeGuard` uses it for the rules menu, and for owners who ask a renter for rules
- `RulesAPIProvider` saves a changed rule at once when the database is on
- `AbstractDataService.saveLand` saves new claims and changed chunks at once when the database is on
- `ClaimAutoSaveController` saves the other changes every second when the database is on
- `AbstractClaimIOService` chooses between files and database for all kinds of claims

### Renting: package `gdp.rent`, in `core` and `module-lands`

- In `core`: what a rent is, without Minecraft (`ChunkRent`, `RentContract`, `RentTerms`), with tests. `RentRegistry` has all rents in memory and saves each change
- `RentedClaimRegistry`: what the rules see. In a rented chunk they get a `RentedChunkClaim`, owned by the renter and with the rules of the contract. Everything else, such as menus, still gets the land, so the renter can not change rules
- `RuleSnapshot`: the rules of a contract. They are a copy, so changes of the land do not reach the chunk before the renter accepts them
- `RuleRequest`: one rule that the owner asked to change, with its answer. `RentContract` has all of them since the start of the contract, and decides which ones the owner can ask for. `RequestsMenu` shows them
- In `module-lands`: `RentService` has everything that players can do and the payments, `RentMoney` moves the money, `RentController` runs the payments and blocks the removal of rented chunks. `ui` has the menus and windows, `command` has `/land rent` and `/land rentmanager`

## Rules

- Keep our code in the `gdp` package and change the original files as little as possible, so that updates of the original plugin are easy to merge.
- The main server thread never waits for a save. It only waits for the database when the plugin starts and when a world loads.
- Never go on without the claims when the database can not be read: land would lose its protection, and others could claim it.
- Menus stay open while things change. A method of `RentService` gets what the player saw, and refuses when it is not true any more.
- A payment of a player who is offline ends later. `RentService.paying` keeps everything else from changing that rent until then.
- A new value in a claim needs its path in `ClaimRecordMapper`, a column or table in `ClaimDatabase`, and a test. Otherwise it is lost with the database on. A new rule needs nothing.
- `CREATE TABLE IF NOT EXISTS` does not change existing tables: a change needs an `ALTER TABLE` for databases that already have them.
- The plugin only uses the rows of its own `server_id`. The tables are only read when a world loads, so other programs must not write to them.
- The config files are the source of the ranks (`config/ranks/ranks.yml`) and of the names, descriptions and icons of the rules (`rules/`). The database only has a copy, made at each start and reload.
- The MySQL driver comes from Paper.
- The code is written for nightcore 2.17.2, the version on the server. Check `MemoryConfig` after an update: it depends on how nightcore's `FileConfig` works.
- Keep `README.md` and this file up to date.

## Testing on a server

Use a separate throwaway server and database, never the real ones. Compare all claims before and after a restart, and also test the copy of files, a deleted claim, a database that goes away while the server runs, and one that is off at the start.
