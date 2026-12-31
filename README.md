<h1 align="center" style="border-bottom: none">
    <b>
        <a href="https://nightexpressdev.com/excellentclaims">ExcellentClaims</a><br>
    </b>
    The Open Source Claims Plugin<br>
</h1>

<p align="center">
ExcellentClaims is an open-source, lightweight 3-in-1 claim & grief protection solution for your server. 
</p>

<p align="center">
    <a href="https://nightexpressdev.com/excellentclaims"><b>Website</b></a> •
    <a href="https://nightexpressdev.com/discord"><b>Discord</b></a> •
    <a href="https://ko-fi.com/nightexpress"><b>Donate</b></a>
</p>

<p align="center"><img src="https://nightexpressdev.com/excellentclaims/img/feat_3in1.png" alt="The 3-in-1 Solution"  /></p>
<p align="center"><img src="https://nightexpressdev.com/excellentclaims/img/feat_guis.png" alt="GUI Driven"  /></p>
<p align="center"><img src="https://nightexpressdev.com/excellentclaims/img/feat_highlight.png" alt="Borders Highlight"  /></p>
<p align="center"><img src="https://nightexpressdev.com/excellentclaims/img/feat_roles.png" alt="Member Roles" /></p>
<p align="center"><img src="https://nightexpressdev.com/excellentclaims/img/feat_rules.png" alt="Rules System"  /></p>

## Getting Started

Please view the [documentation](https://nightexpressdev.com/excellentclaims) for installation instructions

## Releases

Please see the [changelog](https://nightexpressdev.com/excellentclaims/releases) for more details about a given release.

## Database (Go Dig Profit fork)

All settings that this fork adds are in `plugins/ExcellentClaims/config/gdp.yml`. An update moves them there from the older `database.yml` and `rules/settings.yml`.

This fork can save its data in a MariaDB or MySQL database instead of files. The code is in the package `su.nightexpress.excellentclaims.gdp`, in `core`.

1. Start the server once, then stop it.
2. Fill in `plugins/ExcellentClaims/config/gdp.yml` and set `Database.Enabled: true`. Use the same `Server-Id` and database as in the config of GDPResources.
3. Start the server. The claims that are in files are copied to the database once, and their folders are renamed to `<world>.imported`.

If the database is not reachable when the server starts, the plugin does not start and claims are not protected. If it goes away later, changes wait in memory and are saved when it is back. They are lost if the server stops before that.

A rule that is changed in the menu is saved at once, and so are new claims and claimed or removed chunks. Other changes, such as a new name, are saved every second (`Claim.Auto-Save.Interval` is only for files). `Rule-Change-Limit` in `config/gdp.yml` limits how many rules a player can change in the menu: 10 in 10 seconds at first. While a player keeps clicking too fast, a chat message comes at most every second (`Message-Seconds`).

| Table | What it has |
| --- | --- |
| `claims_claims` | Each claim: name, description, icon, priority and spawn, and the box (`min_x` to `max_z`) of a region |
| `claims_chunks` | The chunks of each land |
| `claims_owners`, `claims_members` | The players of each claim, and the rank of each member |
| `claims_rules` | The rules that were changed in each claim, with their value as JSON |
| `claims_rule_definitions` | The name, description and icon of every rule, a copy of the files in `rules`. Names and descriptions can contain the plugin's formatting tags, like `<red>` |
| `claims_ranks`, `claims_rank_permissions` | A copy of `config/ranks/ranks.yml`. A rank also has the permissions of all ranks with a lower priority |
| `claims_rents` | Chunks that are for rent (without `renter_id`) or rented, with their prices, payments and rules |
| `claims_rent_payments` | Every payment of a renter to an owner. It stays when the land is removed |
| `claims_rent_rule_requests` | Every rule change that an owner asked a renter for: the old and new value (`NULL` is the default one), who asked and when, and the answer. `state` is `WAITING`, `ACCEPTED`, `REFUSED`, `TAKEN_BACK`, or `ENDED` when the player stopped renting before an answer. It stays when the land is removed |

`module` is `lands`, `regions` or `wilderness`. The plugin only reads claims when a world loads, so do not change these tables while the server runs: the plugin does not see it and can write over it. Change ranks in `ranks.yml` and rule names in the files in `rules`, not in the database. `/claimsreload` copies them again.

## Renting chunks (Go Dig Profit fork)

The owner of a land can rent its chunks to other players. This needs the database.

| Command | Permission | What it does |
| --- | --- | --- |
| `/land rent` | `excellentclaims.lands.command.land.rent` | The rent of the chunk where the player stands: for its owner, its renter, or someone who can rent it |
| `/land rentmanager` | `excellentclaims.lands.command.land.rentmanager` | All chunks of the player: not for rent, rentable or rented |

Like the other commands, only operators have these permissions until you give them to players.

- The renter pays a purchase price once, and then the rent after every day, week or month (30 days). The money goes to the owner, also when a player is offline.
- Only the renter can build in the chunk. The owner and the members of the land are strangers there.
- The chunk keeps the rules it had when it was rented. The renter can not change them.
- When the land gets other rules, the owner can ask the renter for them in `/land rent`. The renter accepts or refuses each rule on its own, also later: a message comes at each join until all have an answer.
- `/land rent` also has the history of these rule changes, with who asked, when, and the answer. There, the owner can take back a change that waits, or ask again for one that was refused. The menu only shows the time of the current renter.
- The owner can not send the renter away, unclaim the chunk or remove the land. The renter can leave at any time. An admin in admin mode can remove everything.
- A renter who can not pay has some days left, and then loses the chunk. It is for rent again.
- While the server is off, at most one rent becomes due.

`Rent` in `config/gdp.yml` has the currency, the shortest period, how often the owner can change the rent of a rented chunk, and how long a renter can be late.
