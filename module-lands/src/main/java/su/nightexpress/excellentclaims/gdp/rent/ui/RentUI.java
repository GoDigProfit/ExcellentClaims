package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.api.core.LifecycleComponent;
import su.nightexpress.excellentclaims.api.core.MenuLoader;
import su.nightexpress.excellentclaims.api.rule.RulesAPI;
import su.nightexpress.excellentclaims.api.service.ActionResult;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.excellentclaims.gdp.RuleChangeGuard;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentContract;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentMoney;
import su.nightexpress.excellentclaims.gdp.rent.RentPlace;
import su.nightexpress.excellentclaims.gdp.rent.RentRegistry;
import su.nightexpress.excellentclaims.gdp.rent.RentService;
import su.nightexpress.excellentclaims.gdp.rent.RuleSnapshot;
import su.nightexpress.excellentclaims.gdp.rent.ui.RentView.Role;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.nightcore.userdata.UserData;
import su.nightexpress.nightcore.userdata.UserDataManager;

/** Opens the menus and windows of renting. */
@NullMarked
public final class RentUI implements LifecycleComponent {

    private final ClaimPlugin       plugin;
    private final Logger            logger;
    private final Path              menuDir;
    private final UserDataManager   users;
    private final RentService       service;
    private final RentMoney         money;
    private final MessageDispatcher messages;

    private final RentMenu        menu;
    private final RequestsMenu    requests;
    private final RentManagerMenu manager;
    private final RentDialogs     dialogs;

    public RentUI(ClaimPlugin plugin,
                  Logger logger,
                  Path menuDir,
                  UserDataManager users,
                  LandsRepository lands,
                  RentRegistry rents,
                  RentService service,
                  RentMoney money,
                  RulesAPI rules,
                  GdpSettings settings,
                  MessageDispatcher messages) {
        this.plugin = plugin;
        this.logger = logger;
        this.menuDir = menuDir;
        this.users = users;
        this.service = service;
        this.money = money;
        this.messages = messages;

        RuleTexts ruleTexts = new RuleTexts(rules);
        RuleChangeGuard guard = new RuleChangeGuard(settings, messages);
        this.menu = new RentMenu(plugin, this, service, money, ruleTexts, guard);
        this.requests = new RequestsMenu(plugin, this, service, ruleTexts, guard);
        this.manager = new RentManagerMenu(plugin, this, lands, rents, money);
        this.dialogs = new RentDialogs(this, service, money, settings);
    }

    @Override
    public void start() {
        MenuLoader.load(this.menuDir, "gdp_rent.yml", this.menu);
        MenuLoader.load(this.menuDir, "gdp_rent_rules.yml", this.requests);
        MenuLoader.load(this.menuDir, "gdp_rent_manager.yml", this.manager);
    }

    @Override
    public void reload() {
        this.start();
    }

    @Override
    public void shutdown() {

    }

    RentDialogs dialogs() {
        return this.dialogs;
    }

    public void openManager(Player player) {
        this.manager.show(player);
    }

    /** Opens the menu that fits the player, or says that the chunk is not rentable. */
    public void open(Player player, RentPlace place, boolean fromManager) {
        this.open(player, place, fromManager, false);
    }

    void open(Player player, RentPlace place, boolean fromManager, boolean history) {
        ChunkRent rent = this.service.get(place);
        RentContract contract = rent == null ? null : rent.contract();

        Role role;
        if (RentService.isRenter(player, rent)) role = Role.RENTER;
        else if (this.service.canManage(player, place.land())) role = Role.OWNER;
        else if (rent != null && contract == null) role = Role.VISITOR;
        else {
            this.messages.send(RentLang.NOT_RENTABLE, player);
            return;
        }

        UUID other = role != Role.OWNER ? place.land().getOwners().stream().findFirst().orElse(null)
            : contract == null ? null : contract.renter();
        Map<String, String> rules = RuleSnapshot.of(place.land().getRules());
        if (other == null) {
            this.show(player, new RentView(role, place, rent, rules, null, 0, fromManager, history));
            return;
        }

        // Both can need the database.
        CompletableFuture<Optional<UserData>> user = this.users.loadByIdAndCacheAsync(other);
        CompletableFuture<Double> balance = role == Role.OWNER ? this.money.balance(other)
            : CompletableFuture.completedFuture(0D);

        user.thenCombine(balance, (data, amount) ->
            new RentView(role, place, rent, rules, data.orElse(null), amount, fromManager, history))
            .thenAccept(view -> this.plugin.runTask(() -> {
                if (player.isOnline()) this.show(player, view);
            }))
            .exceptionally(exception -> {
                this.logger.log(Level.WARNING, "Could not open the menu of a rent.", exception);
                return null;
            });
    }

    private void show(Player player, RentView view) {
        // Only the owner and the renter of a rented chunk have a history.
        if (view.history() && view.role() != Role.VISITOR && view.rent() != null && view.rent().isRented()) {
            this.requests.show(player, view);
        }
        else this.menu.show(player, view);
    }

    /** After a click or a window: tells the result, and shows the menu again. */
    void finish(Player player, RentView view, @Nullable ActionResult result) {
        if (result != null) {
            result.handleFeedback((message, placeholders) -> this.messages.send(message, player, placeholders));
        }
        // Someone who left has nothing to see any more, unless the chunk can be rented.
        this.open(player, view.place(), view.fromManager(), view.history());
    }
}
