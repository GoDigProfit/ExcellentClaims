package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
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
import su.nightexpress.excellentclaims.api.rule.ClaimRule;
import su.nightexpress.excellentclaims.gdp.RuleChangeGuard;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentContract;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentService;
import su.nightexpress.excellentclaims.gdp.rent.RuleRequest;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.ui.inventory.action.ActionContext;
import su.nightexpress.nightcore.ui.inventory.item.ItemPopulator;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractObjectMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers;
import su.nightexpress.nightcore.util.time.TimeFormats;

/**
 * The rule changes that the owner of a rented chunk asked for: who, when, and the answer. The renter answers them here,
 * and the owner takes them back or asks again.
 */
@NullMarked
final class RequestsMenu extends AbstractObjectMenu<RentView> {

    private static final int BACK = 49;
    private static final int NONE = 22;
    private static final int ALL  = 53;

    /** The newest first. An answer moves nothing, so that a double click does not answer the next one too. */
    private static final Comparator<RuleRequest> ORDER = Comparator.comparingLong(RuleRequest::askedAt).reversed()
        .thenComparing(RuleRequest::rule);

    private final RentUI          ui;
    private final RentService     service;
    private final RuleTexts       ruleTexts;
    private final RuleChangeGuard guard;

    RequestsMenu(ClaimPlugin plugin, RentUI ui, RentService service, RuleTexts ruleTexts, RuleChangeGuard guard) {
        super(plugin, MenuType.GENERIC_9X6, "Asked rule changes", RentView.class);
        this.ui = ui;
        this.service = service;
        this.ruleTexts = ruleTexts;
        this.guard = guard;
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        this.addNextPageButton(50);
        this.addPreviousPageButton(48);
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView inventoryView, Inventory inventory,
                          List<MenuItem> items) {
        RentView view = this.getObject(context);
        NightItem back = NightItem.fromType(Material.ARROW).setDisplayName(RentLang.BACK.text());
        items.add(MenuItem.custom().defaultState(back,
            click -> this.ui.open(click.getPlayer(), view.place(), view.fromManager())).slots(BACK).build());

        ChunkRent rent = view.rent();
        RentContract contract = rent == null ? null : rent.contract();
        if (contract == null) return;

        if (contract.requests().isEmpty()) {
            NightItem none = NightItem.fromType(Material.BARRIER).localized(RentLang.REQUESTS_NONE);
            items.add(MenuItem.custom().defaultState(none).slots(NONE).build());
            return;
        }

        ItemPopulator.builder(RuleRequest.class)
            .slots(IntStream.range(0, 45).toArray())
            .itemProvider((viewer, request) -> this.icon(view, contract, request))
            .actionProvider(request -> click -> this.click(click, view, rent, contract, request))
            .build()
            .populateTo(context, contract.requests().stream().sorted(ORDER).toList(), items);

        List<RuleRequest> waiting = contract.waitingRequests();
        if (view.role() == RentView.Role.RENTER && waiting.size() > 1) {
            NightItem all = NightItem.fromType(Material.WRITABLE_BOOK).localized(RentLang.REQUESTS_ALL)
                .hideAllComponents().replace(ctx -> ctx
                    .with(CommonPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(waiting.size())));
            items.add(MenuItem.custom().defaultState(all, click -> this.answer(click, view, rent, waiting))
                .slots(ALL).build());
        }
    }

    private void click(ActionContext click, RentView view, ChunkRent rent, RentContract contract, RuleRequest request) {
        if (view.role() == RentView.Role.RENTER) {
            if (request.isWaiting()) this.answer(click, view, rent, List.of(request));
            return;
        }

        Player player = click.getPlayer();
        if (request.isWaiting()) {
            this.ui.finish(player, view, this.service.takeBack(player, view.place(), rent, request));
        }
        else if (contract.canAskAgain(request, view.rules()) && this.guard.allows(player)) {
            this.ui.finish(player, view, this.service.askAgain(player, view.place(), rent, request));
        }
    }

    private void answer(ActionContext click, RentView view, ChunkRent rent, List<RuleRequest> requests) {
        InventoryClickEvent event = click.getEvent();
        if (!event.isLeftClick() && !event.isRightClick()) return;

        this.ui.finish(click.getPlayer(), view, this.service.answerRules(click.getPlayer(), view.place(), rent,
            requests, event.isLeftClick()));
    }

    private NightItem icon(RentView view, RentContract contract, RuleRequest request) {
        ClaimRule<?> rule = this.ruleTexts.find(request.rule());
        NightItem icon = rule == null ? NightItem.fromType(Material.PAPER) : rule.getIcon().copy();

        List<String> lore = new ArrayList<>();
        if (rule != null) {
            lore.add(RentLang.REQUEST_CHANGE.text()
                .replace(RentLang.OLD_VALUE, this.ruleTexts.value(rule, request.oldValue()))
                .replace(RentLang.NEW_VALUE, this.ruleTexts.value(rule, request.newValue())));
        }
        lore.add(who(RentLang.REQUEST_ASKED, request.askedBy(), request.askedAt()));
        lore.add(switch (request.state()) {
            case WAITING, ENDED -> RentLang.REQUEST_WAITING.text();
            case ACCEPTED -> who(RentLang.REQUEST_ACCEPTED, request.answeredBy(), request.answeredAt());
            case REFUSED -> who(RentLang.REQUEST_REFUSED, request.answeredBy(), request.answeredAt());
            case TAKEN_BACK -> who(RentLang.REQUEST_TAKEN_BACK, request.answeredBy(), request.answeredAt());
        });

        List<String> clicks = new ArrayList<>();
        if (view.role() == RentView.Role.RENTER) {
            if (request.isWaiting()) {
                clicks.add(RentLang.CLICK_ACCEPT.text());
                clicks.add(RentLang.CLICK_REFUSE.text());
            }
        }
        else if (request.isWaiting()) clicks.add(RentLang.CLICK_TAKE_BACK.text());
        else if (contract.canAskAgain(request, view.rules())) clicks.add(RentLang.CLICK_ASK_AGAIN.text());
        if (!clicks.isEmpty()) lore.add("");
        lore.addAll(clicks);

        return icon.hideAllComponents().setEnchantGlint(request.isWaiting()).setLore(lore)
            .setDisplayName(TagWrappers.YELLOW.wrap(rule == null ? request.rule() : rule.getDisplayName()));
    }

    private static String who(TextLocale text, @Nullable UUID player, @Nullable Long time) {
        String name = player == null ? null : Bukkit.getOfflinePlayer(player).getName();
        return text.text()
            .replace(CommonPlaceholders.GENERIC_NAME, name == null ? "?" : name)
            .replace(CommonPlaceholders.GENERIC_TIME, time == null ? "?" : TimeFormats.formatDateTime(time));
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
