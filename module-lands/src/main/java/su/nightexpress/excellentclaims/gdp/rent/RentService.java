package su.nightexpress.excellentclaims.gdp.rent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.api.claim.ClaimPermissionAPI;
import su.nightexpress.excellentclaims.api.core.id.Identifier;
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.excellentclaims.api.rule.RulesAPI;
import su.nightexpress.excellentclaims.api.service.ActionResult;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.excellentclaims.gdp.rent.RentPayment.Kind;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.excellentclaims.land.data.model.LandClaim;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.util.geodata.pos.ChunkPos;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.nightcore.util.time.TimeFormatType;
import su.nightexpress.nightcore.util.time.TimeFormats;

/**
 * Everything that owners and renters can do with a rent, and the payments. A menu can be open for long, so the methods
 * take what the player saw in it, and refuse when that is not true any more.
 */
@NullMarked
public final class RentService {

    /** How long to wait before asking a renter without enough money again. */
    private static final long RETRY_MILLIS = TimeUnit.MINUTES.toMillis(5);

    /** The most rules that a chat message names. */
    private static final int MAX_NAMES = 5;

    private final RentRegistry       rents;
    private final GdpSettings        settings;
    private final LandsRepository    lands;
    private final ClaimPermissionAPI permissions;
    private final RentMoney          money;
    private final RulesAPI           rules;
    private final MessageDispatcher  messages;

    /** The rents with a payment that is not finished. Nothing else can change them. */
    private final Set<RentKey>       paying  = new HashSet<>();
    private final Map<RentKey, Long> retryAt = new HashMap<>();

    public RentService(RentRegistry rents,
                       GdpSettings settings,
                       LandsRepository lands,
                       ClaimPermissionAPI permissions,
                       RentMoney money,
                       RulesAPI rules,
                       MessageDispatcher messages) {
        this.rents = rents;
        this.settings = settings;
        this.lands = lands;
        this.permissions = permissions;
        this.money = money;
        this.rules = rules;
        this.messages = messages;
    }

    public @Nullable ChunkRent get(RentPlace place) {
        return this.rents.get(place.key());
    }

    /** Admins in admin mode can manage every land. */
    public boolean canManage(Player player, LandClaim land) {
        return land.isOwner(player) || this.permissions.hasBypass(player);
    }

    /** If this is still what the player saw. */
    private boolean isCurrent(RentPlace place, @Nullable ChunkRent seen) {
        return this.lands.get(place.land().id()) == place.land() && place.land().contains(place.chunk())
            && this.get(place) == seen && !this.paying.contains(place.key());
    }

    // For the owner

    public ActionResult setTerms(Player player, RentPlace place, @Nullable ChunkRent seen, RentTerms terms) {
        if (!this.isCurrent(place, seen)) return ActionResult.fail(RentLang.CHANGED);
        if (!this.canManage(player, place.land())) return ActionResult.fail(RentLang.NOT_OWNER);

        long now = System.currentTimeMillis();
        ChunkRent rent = seen;
        if (rent == null) rent = new ChunkRent(place.key(), terms, now, null);
        if (seen != null && seen.terms().equals(terms)) return ActionResult.ok();

        boolean samePeriod = seen != null && seen.terms().period() == terms.period();
        if (!samePeriod && !this.settings.rent().periods().contains(terms.period())) {
            return ActionResult.fail(RentLang.PERIOD_TOO_SHORT);
        }
        ActionResult allowed = this.canChangeTerms(seen);
        if (!allowed.success()) return allowed;

        this.rents.put(rent.withTerms(terms, now));
        if (seen != null && seen.contract() != null) {
            this.tell(seen.contract().renter(), RentLang.RENTER_NEW_TERMS, place, terms.rentPrice());
        }
        return ActionResult.ok(RentLang.TERMS_SAVED, this.about(place, terms.rentPrice()));
    }

    public ActionResult canChangeTerms(@Nullable ChunkRent rent) {
        long until = rent == null ? 0 : rent.termsFixedUntil(this.settings.rent());
        if (until <= System.currentTimeMillis()) return ActionResult.ok();

        return ActionResult.fail(RentLang.TERMS_FIXED, ctx -> ctx
            .with(CommonPlaceholders.GENERIC_TIME, () -> TimeFormats.formatDuration(until, TimeFormatType.LITERAL)));
    }

    public ActionResult stopOffer(Player player, RentPlace place, ChunkRent seen) {
        if (!this.isCurrent(place, seen) || seen.isRented()) return ActionResult.fail(RentLang.CHANGED);
        if (!this.canManage(player, place.land())) return ActionResult.fail(RentLang.NOT_OWNER);

        this.rents.remove(place.key());
        return ActionResult.ok(RentLang.OFFER_STOPPED, this.about(place, 0));
    }

    /** Asks the renter for each rule that the land has now and the chunk not. */
    public ActionResult askRules(Player player, RentPlace place, ChunkRent seen) {
        RentContract contract = seen.contract();
        if (contract == null) return ActionResult.fail(RentLang.CHANGED);

        return this.askRules(player, place, seen, contract, contract.rulesToAsk(RuleSnapshot.of(place.land().getRules())));
    }

    /** Asks once more for a rule that the renter refused. */
    public ActionResult askAgain(Player player, RentPlace place, ChunkRent seen, RuleRequest request) {
        RentContract contract = seen.contract();
        if (contract == null || !contract.canAskAgain(request, RuleSnapshot.of(place.land().getRules()))) {
            return ActionResult.fail(RentLang.CHANGED);
        }
        return this.askRules(player, place, seen, contract, List.of(request.rule()));
    }

    private ActionResult askRules(Player player, RentPlace place, ChunkRent seen, RentContract contract,
                                  List<String> rules) {
        if (!this.isCurrent(place, seen) || rules.isEmpty()) return ActionResult.fail(RentLang.CHANGED);
        if (!this.canManage(player, place.land())) return ActionResult.fail(RentLang.NOT_OWNER);

        this.rents.put(seen.withContract(contract.ask(player.getUniqueId(), System.currentTimeMillis(), rules,
            RuleSnapshot.of(place.land().getRules()))));
        this.tell(contract.renter(), RentLang.RENTER_NEW_RULES, place, 0);
        return ActionResult.ok(RentLang.RULES_ASKED, this.about(place, 0).andThen(ctx -> ctx
            .with(RentLang.RULES, () -> this.namesOf(rules))));
    }

    public ActionResult takeBack(Player player, RentPlace place, ChunkRent seen, RuleRequest request) {
        RentContract contract = seen.contract();
        if (!this.isCurrent(place, seen) || contract == null || !request.isWaiting()) {
            return ActionResult.fail(RentLang.CHANGED);
        }
        if (!this.canManage(player, place.land())) return ActionResult.fail(RentLang.NOT_OWNER);

        this.rents.put(seen.withContract(contract.answer(player.getUniqueId(), System.currentTimeMillis(),
            List.of(request), RuleRequest.State.TAKEN_BACK)));
        return ActionResult.ok(RentLang.RULES_TAKEN_BACK, this.about(place, 0).andThen(ctx -> ctx
            .with(RentLang.RULES, () -> this.namesOf(List.of(request.rule())))));
    }

    // For the renter

    /** @param rules the rules of the chunk that the player saw */
    public void rent(Player player, RentPlace place, ChunkRent seen, Map<String, String> rules,
                     Consumer<ActionResult> then) {
        UUID renter = player.getUniqueId();
        LandClaim land = place.land();
        if (!this.isCurrent(place, seen) || seen.isRented() || !RuleSnapshot.of(land.getRules()).equals(rules)) {
            then.accept(ActionResult.fail(RentLang.CHANGED));
            return;
        }
        UUID owner = ownerOf(land);
        if (owner == null || land.isOwner(renter)) {
            then.accept(ActionResult.fail(RentLang.NOT_RENTABLE));
            return;
        }

        double price = seen.terms().purchasePrice();
        this.pay(place.key(), renter, owner, price, result -> {
            if (result != RentMoney.Result.PAID) {
                then.accept(result == RentMoney.Result.ERROR ? ActionResult.fail(RentLang.MONEY_ERROR)
                    : ActionResult.fail(RentLang.NOT_ENOUGH_MONEY, this.about(place, price)));
                return;
            }

            long now = System.currentTimeMillis();
            this.rents.put(seen.withContract(RentContract.start(renter, now, seen.terms().period(), rules)));
            this.rents.log(new RentPayment(UUID.randomUUID(), place.key(), renter, owner, Kind.PURCHASE, price, now));
            this.tell(owner, RentLang.OWNER_RENTED, place, price, player.getName());
            then.accept(ActionResult.ok(RentLang.RENTED, this.about(place, price)));
        });
    }

    public ActionResult leave(Player player, RentPlace place, ChunkRent seen) {
        if (!this.isCurrent(place, seen) || !isRenter(player, seen)) return ActionResult.fail(RentLang.CHANGED);

        this.rents.put(seen.withContract(null));
        this.tellOwner(RentLang.OWNER_LEFT, place, player.getName());
        return ActionResult.ok(RentLang.LEFT, this.about(place, 0));
    }

    /** @param requests those that the renter answers now. The others keep waiting */
    public ActionResult answerRules(Player player, RentPlace place, ChunkRent seen, List<RuleRequest> requests,
                                    boolean accept) {
        RentContract contract = seen.contract();
        if (!this.isCurrent(place, seen) || contract == null || !isRenter(player, seen) || requests.isEmpty()
            || !requests.stream().allMatch(RuleRequest::isWaiting)) {
            return ActionResult.fail(RentLang.CHANGED);
        }

        this.rents.put(seen.withContract(contract.answer(player.getUniqueId(), System.currentTimeMillis(), requests,
            accept ? RuleRequest.State.ACCEPTED : RuleRequest.State.REFUSED)));

        Consumer<PlaceholderContext.Builder> about = this.about(place, 0).andThen(ctx -> ctx
            .with(CommonPlaceholders.GENERIC_NAME, player::getName)
            .with(RentLang.RULES, () -> this.namesOf(requests.stream().map(RuleRequest::rule).toList())));
        UUID ownerId = ownerOf(place.land());
        Player owner = ownerId == null ? null : Bukkit.getPlayer(ownerId);
        if (owner != null) {
            this.messages.send(accept ? RentLang.OWNER_RULES_ACCEPTED : RentLang.OWNER_RULES_REFUSED, owner, about);
        }
        return ActionResult.ok(accept ? RentLang.RULES_ACCEPTED : RentLang.RULES_REFUSED, about);
    }

    private String namesOf(List<String> ids) {
        List<String> names = new ArrayList<>();
        for (ClaimRule<?> rule : this.rules.getRegistry().values()) {
            if (ids.contains(rule.key().asString())) names.add(rule.getDisplayName());
        }
        names.sort(null);
        if (names.size() <= MAX_NAMES) return String.join(", ", names);

        return String.join(", ", names.subList(0, MAX_NAMES)) + " " + RentLang.MORE_RULES.text()
            .replace(CommonPlaceholders.GENERIC_AMOUNT, String.valueOf(names.size() - MAX_NAMES));
    }

    public static boolean isRenter(Player player, @Nullable ChunkRent rent) {
        return rent != null && rent.contract() != null && rent.contract().renter().equals(player.getUniqueId());
    }

    // Payments

    /** Takes the rents that are due. */
    public void collect() {
        long now = System.currentTimeMillis();
        this.retryAt.values().removeIf(time -> time <= now);

        for (ChunkRent rent : this.rents.values()) {
            RentContract contract = rent.contract();
            RentPlace place = contract == null ? null : this.find(rent.key());
            // The land of a world that is not loaded is not there. Its renter can not use the chunk, so does not pay.
            if (contract == null || place == null || this.paying.contains(rent.key())) continue;

            if (place.land().isOwner(contract.renter())) {
                // The renter got the whole land.
                this.rents.put(rent.withContract(null));
                continue;
            }
            this.collect(place, rent, contract.skipMissed(now, rent.terms().period()), now);
        }
    }

    private void collect(RentPlace place, ChunkRent rent, RentContract contract, long now) {
        UUID owner = ownerOf(place.land());
        if (owner == null || !contract.isDue(now)) return;

        long lateMillis = this.settings.rent().lateMillis();
        if (this.retryAt.containsKey(rent.key()) && !contract.isLost(now, lateMillis)) return;

        UUID renter = contract.renter();
        double price = rent.terms().rentPrice();
        this.pay(rent.key(), renter, owner, price, result -> {
            // Without the economy plugin nobody can pay, and that is not the fault of the renter.
            if (result == RentMoney.Result.ERROR) {
                this.retryAt.put(rent.key(), now + RETRY_MILLIS);
                return;
            }

            if (result == RentMoney.Result.PAID) {
                this.rents.log(new RentPayment(UUID.randomUUID(), rent.key(), renter, owner, Kind.RENT, price, now));
                // An admin can have removed the chunk while the payment ran.
                if (this.rents.get(rent.key()) != rent) return;

                this.rents.put(rent.withContract(contract.paid(now, price, rent.terms().period())));
                this.tell(renter, RentLang.RENTER_PAID, place, price);
                this.tell(owner, RentLang.OWNER_PAID, place, price, nameOf(renter));
                return;
            }

            if (this.rents.get(rent.key()) != rent) return;
            if (contract.isLost(now, lateMillis)) {
                this.rents.put(rent.withContract(null));
                this.tell(renter, RentLang.RENTER_LOST, place, price);
                this.tell(owner, RentLang.OWNER_LOST, place, price, nameOf(renter));
                return;
            }

            this.retryAt.put(rent.key(), now + RETRY_MILLIS);
            if (!contract.late()) {
                this.rents.put(rent.withContract(contract.unpaid()));
                this.tellLate(place, contract, price);
                this.tell(owner, RentLang.OWNER_LATE, place, price, nameOf(renter));
            }
        });
    }

    private void pay(RentKey key, UUID from, UUID to, double amount, Consumer<RentMoney.Result> then) {
        this.paying.add(key);
        this.money.pay(from, to, amount, result -> {
            this.paying.remove(key);
            then.accept(result);
        });
    }

    public void finishPayments() {
        this.money.finishAll();
    }

    /** Tells a renter who joins what happened while they were away. */
    public void remind(Player player) {
        for (ChunkRent rent : this.rents.ofRenter(player.getUniqueId())) {
            RentPlace place = this.find(rent.key());
            RentContract contract = rent.contract();
            if (place == null || contract == null) continue;

            double price = rent.terms().rentPrice();
            if (contract.late()) this.tellLate(place, contract, price);
            if (!contract.waitingRequests().isEmpty()) {
                this.tell(player.getUniqueId(), RentLang.RENTER_NEW_RULES, place, price);
            }
            if (rent.hasNewTerms()) this.tell(player.getUniqueId(), RentLang.RENTER_NEW_TERMS, place, price);
        }
    }

    // Changes of the land

    public boolean hasRented(LandClaim land) {
        return this.rents.ofLand(land).stream().anyMatch(ChunkRent::isRented);
    }

    public void forget(LandClaim land) {
        this.rents.ofLand(land).forEach(rent -> this.rents.remove(rent.key()));
    }

    public void forget(RentPlace place) {
        this.rents.remove(place.key());
    }

    public boolean hasBypass(Player player) {
        return this.permissions.hasBypass(player);
    }

    // Helpers

    private @Nullable RentPlace find(RentKey key) {
        LandClaim land = this.lands.get(Identifier.of(key.land().id()));
        ChunkPos chunk = new ChunkPos(key.chunkX(), key.chunkZ());
        return land == null || !RentRegistry.keyOf(land).equals(key.land()) || !land.contains(chunk) ? null
            : new RentPlace(land, chunk);
    }

    private static @Nullable UUID ownerOf(LandClaim land) {
        return land.getOwners().stream().findFirst().orElse(null);
    }

    private static String nameOf(UUID player) {
        String name = Bukkit.getOfflinePlayer(player).getName();
        return name == null ? "?" : name;
    }

    private void tellOwner(MessageLocale message, RentPlace place, String name) {
        UUID owner = ownerOf(place.land());
        if (owner != null) this.tell(owner, message, place, 0, name);
    }

    private void tellLate(RentPlace place, RentContract contract, double price) {
        Player renter = Bukkit.getPlayer(contract.renter());
        if (renter == null) return;

        long end = contract.endsAt(this.settings.rent().lateMillis());
        this.messages.send(RentLang.RENTER_LATE, renter, this.about(place, price).andThen(ctx -> ctx
            .with(CommonPlaceholders.GENERIC_TIME, () -> TimeFormats.formatDateTime(end))));
    }

    private void tell(UUID player, MessageLocale message, RentPlace place, double amount) {
        this.tell(player, message, place, amount, "");
    }

    /** Only reaches players who are online. */
    private void tell(UUID player, MessageLocale message, RentPlace place, double amount, String name) {
        Player online = Bukkit.getPlayer(player);
        if (online == null) return;

        this.messages.send(message, online, this.about(place, amount).andThen(ctx -> ctx
            .with(CommonPlaceholders.GENERIC_NAME, () -> name)));
    }

    private Consumer<PlaceholderContext.Builder> about(RentPlace place, double amount) {
        return ctx -> ctx
            .with(place.land().placeholders())
            .with(RentLang.CHUNK, () -> place.chunk().getX() + ", " + place.chunk().getZ())
            .with(CommonPlaceholders.GENERIC_AMOUNT, () -> this.money.format(amount));
    }
}
