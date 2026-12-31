package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.service.ActionResult;
import su.nightexpress.excellentclaims.gdp.RuleChangeGuard;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentContract;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentMoney;
import su.nightexpress.excellentclaims.gdp.rent.RentService;
import su.nightexpress.excellentclaims.gdp.rent.RuleRequest;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.locale.entry.IconLocale;
import su.nightexpress.nightcore.ui.inventory.action.ActionContext;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractObjectMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.userdata.UserData;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.nightcore.util.time.TimeFormatType;
import su.nightexpress.nightcore.util.time.TimeFormats;

/** The menu of /land rent, for the owner of the chunk, its renter, and players who could rent it. */
@NullMarked
final class RentMenu extends AbstractObjectMenu<RentView> {

    private static final int LEFT   = 11;
    private static final int MIDDLE = 13;
    private static final int RIGHT  = 15;
    private static final int BACK   = 22;
    /** Below the rules of the owner. */
    private static final int HISTORY = 24;

    private final RentUI      ui;
    private final RentService service;
    private final RentMoney   money;
    private final RuleTexts   ruleTexts;
    /** Asking for rules makes requests in the database, so owners can not do it too fast. */
    private final RuleChangeGuard guard;

    RentMenu(ClaimPlugin plugin, RentUI ui, RentService service, RentMoney money, RuleTexts ruleTexts,
             RuleChangeGuard guard) {
        super(plugin, MenuType.GENERIC_9X3, "Rent of chunk " + RentLang.CHUNK, RentView.class);
        this.ui = ui;
        this.service = service;
        this.money = money;
        this.ruleTexts = ruleTexts;
        this.guard = guard;
    }

    @Override
    protected String getRawTitle(ViewerContext context) {
        PlaceholderContext.Builder placeholders = PlaceholderContext.builder();
        this.placeholders(this.getObject(context)).accept(placeholders);
        return placeholders.build().apply(super.getRawTitle(context));
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.GRAY_STAINED_GLASS_PANE, IntStream.range(0, 27).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView inventoryView, Inventory inventory,
                          List<MenuItem> items) {
        RentView view = this.getObject(context);
        switch (view.role()) {
            case OWNER -> this.addOwnerItems(view, items);
            case RENTER -> this.addRenterItems(view, items);
            case VISITOR -> this.addVisitorItems(view, items);
        }

        if (view.fromManager()) {
            NightItem icon = NightItem.fromType(Material.ARROW).setDisplayName(RentLang.BACK.text());
            items.add(MenuItem.custom().defaultState(icon, click -> this.ui.openManager(click.getPlayer()))
                .slots(BACK).build());
        }
    }

    private void addOwnerItems(RentView view, List<MenuItem> items) {
        ChunkRent rent = view.rent();
        Consumer<ActionContext> edit = click -> {
            ActionResult allowed = this.service.canChangeTerms(rent);
            if (allowed.success()) this.ui.dialogs().showTerms(click.getPlayer(), view);
            else this.ui.finish(click.getPlayer(), view, allowed);
        };
        if (rent == null) {
            items.add(this.item(view, Material.EMERALD, RentLang.OWNER_NO_OFFER, MIDDLE, edit));
            return;
        }

        items.add(this.item(view, Material.EMERALD, RentLang.OWNER_TERMS, LEFT, edit));

        RentContract contract = rent.contract();
        if (contract == null) {
            items.add(this.item(view, Material.SKELETON_SKULL, RentLang.OWNER_NO_RENTER, MIDDLE, null));
            items.add(this.item(view, Material.BARRIER, RentLang.OWNER_STOP, RIGHT, click -> this.ui.finish(
                click.getPlayer(), view, this.service.stopOffer(click.getPlayer(), view.place(), rent))));
            return;
        }

        items.add(this.item(view, this.head(view), RentLang.OWNER_RENTER, MIDDLE, null));
        if (contract.rulesToAsk(view.rules()).isEmpty()) {
            items.add(this.item(view, Material.WRITTEN_BOOK, RentLang.OWNER_RULES_SAME, RIGHT, null));
        }
        else {
            items.add(this.item(view, Material.WRITABLE_BOOK, RentLang.OWNER_RULES_DIFFERENT, RIGHT, click -> {
                if (!this.guard.allows(click.getPlayer())) return;
                this.ui.finish(click.getPlayer(), view, this.service.askRules(click.getPlayer(), view.place(), rent));
            }));
        }
        if (!contract.requests().isEmpty()) {
            items.add(this.item(view, Material.BOOKSHELF, RentLang.OWNER_HISTORY, HISTORY, this.openHistory(view)));
        }
    }

    private Consumer<ActionContext> openHistory(RentView view) {
        return click -> this.ui.open(click.getPlayer(), view.place(), view.fromManager(), true);
    }

    private void addRenterItems(RentView view, List<MenuItem> items) {
        ChunkRent rent = view.rent();
        if (rent == null || rent.contract() == null) return;

        items.add(this.item(view, this.head(view), RentLang.RENTER_TERMS, LEFT, null));
        boolean asked = !rent.contract().waitingRequests().isEmpty();
        items.add(this.item(view, asked ? Material.WRITABLE_BOOK : Material.WRITTEN_BOOK,
            asked ? RentLang.RENTER_ASKED_RULES : RentLang.RENTER_RULES, MIDDLE, this.openHistory(view)));
        items.add(this.item(view, Material.OAK_DOOR, RentLang.RENTER_LEAVE, RIGHT,
            click -> this.ui.dialogs().confirmLeave(click.getPlayer(), view, rent)));
    }

    private void addVisitorItems(RentView view, List<MenuItem> items) {
        ChunkRent rent = view.rent();
        if (rent == null) return;

        items.add(this.item(view, this.head(view), RentLang.OFFER_TERMS, LEFT, null));
        items.add(this.item(view, Material.WRITTEN_BOOK, RentLang.OFFER_RULES, MIDDLE, null));
        items.add(this.item(view, Material.EMERALD, RentLang.OFFER_RENT, RIGHT,
            click -> this.ui.dialogs().confirmRent(click.getPlayer(), view, rent)));
    }

    private MenuItem item(RentView view, Material material, IconLocale text, int slot,
                          @Nullable Consumer<ActionContext> action) {
        return this.item(view, NightItem.fromType(material), text, slot, action);
    }

    private MenuItem item(RentView view, NightItem icon, IconLocale text, int slot,
                          @Nullable Consumer<ActionContext> action) {
        icon.localized(text).hideAllComponents().replace(this.placeholders(view));
        return MenuItem.custom().defaultState(icon, action == null ? null : action::accept).slots(slot).build();
    }

    private NightItem head(RentView view) {
        NightItem head = NightItem.fromType(Material.PLAYER_HEAD);
        UserData user = view.other();
        return user == null ? head : head.setPlayerProfile(user.getEffectiveProfile());
    }

    private Consumer<PlaceholderContext.Builder> placeholders(RentView view) {
        ChunkRent rent = view.rent();
        RentContract contract = rent == null ? null : rent.contract();
        UserData other = view.other();

        return ctx -> {
            ctx.with(view.place().land().placeholders())
                .with(RentLang.CHUNK, () -> view.place().chunk().getX() + ", " + view.place().chunk().getZ())
                .with(RentLang.STATE, () -> RentLang.state(rent))
                .with(RentLang.OWNER, () -> other == null ? "?" : other.getName())
                .with(CommonPlaceholders.GENERIC_NAME, () -> other == null ? "?" : other.getName())
                .with(RentLang.MONEY, () -> this.money.format(view.otherMoney()))
                .with(RentLang.LAST_SEEN, () -> lastSeen(other))
                .with(RentLang.RULES, () -> String.join("\n", this.rules(view)));
            if (rent != null) {
                ctx.with(RentLang.PURCHASE_PRICE, () -> this.money.format(rent.terms().purchasePrice()))
                    .with(RentLang.RENT_PRICE, () -> this.money.format(rent.terms().rentPrice()))
                    .with(RentLang.PERIOD, () -> RentLang.period(rent.terms().period()).text());
            }
            if (contract != null) {
                ctx.with(CommonPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(contract.waitingRequests().size()))
                    .with(RentLang.NEXT_PAYMENT, () -> TimeFormats.formatDateTime(contract.nextPaymentAt()))
                    .with(RentLang.LAST_PAYMENT, () -> contract.lastPaymentAt() == null ? RentLang.NEVER.text()
                        : this.money.format(contract.lastPaymentAmount()) + ", " +
                            TimeFormats.formatDateTime(contract.lastPaymentAt()));
            }
        };
    }

    private static String lastSeen(@Nullable UserData user) {
        if (user == null) return "?";
        Player online = Bukkit.getPlayer(user.getId());
        if (online != null) return RentLang.ONLINE.text();

        // nightcore does not know it for everybody.
        long time = Math.max(user.getLastSeen(), Bukkit.getOfflinePlayer(user.getId()).getLastSeen());
        return time <= 0 ? "?" : TimeFormats.formatDateTime(time) + " (" +
            TimeFormats.formatSince(time, TimeFormatType.LITERAL) + ")";
    }

    private List<String> rules(RentView view) {
        ChunkRent rent = view.rent();
        RentContract contract = rent == null ? null : rent.contract();
        if (contract == null) return this.ruleTexts.all(view.rules());
        if (view.role() == RentView.Role.OWNER) {
            return this.ruleTexts.differences(contract.rules(), view.rules(), contract.rulesToAsk(view.rules()));
        }

        List<RuleRequest> asked = contract.waitingRequests();
        if (asked.isEmpty()) return this.ruleTexts.all(contract.rules());
        Map<String, String> wanted = new HashMap<>();
        for (RuleRequest request : asked) {
            if (request.newValue() != null) wanted.put(request.rule(), request.newValue());
        }
        return this.ruleTexts.differences(contract.rules(), wanted, asked.stream().map(RuleRequest::rule).toList());
    }

    @Override
    public void registerActions() {

    }

    @Override
    public void registerConditions() {

    }

    @Override
    protected void onLoad(FileConfig config) {

    }

    @Override
    protected void onClick(ViewerContext context, InventoryClickEvent event) {

    }

    @Override
    protected void onDrag(ViewerContext context, InventoryDragEvent event) {

    }

    @Override
    protected void onClose(ViewerContext context, InventoryCloseEvent event) {

    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {

    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {

    }
}
