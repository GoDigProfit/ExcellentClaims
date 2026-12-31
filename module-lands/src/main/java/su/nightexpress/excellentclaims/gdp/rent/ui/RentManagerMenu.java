package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentMoney;
import su.nightexpress.excellentclaims.gdp.rent.RentPlace;
import su.nightexpress.excellentclaims.gdp.rent.RentRegistry;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.inventory.item.ItemPopulator;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;

/** The menu of /land rentmanager: all chunks of the lands of a player, with their state. */
@NullMarked
final class RentManagerMenu extends AbstractMenu {

    private static final Comparator<RentPlace> ORDER = Comparator
        .comparing((RentPlace place) -> place.land().id().value())
        .thenComparingInt(place -> place.chunk().getX())
        .thenComparingInt(place -> place.chunk().getZ());

    private final RentUI          ui;
    private final LandsRepository lands;
    private final RentRegistry    rents;
    private final RentMoney       money;

    private final ItemPopulator<RentPlace> chunks;

    RentManagerMenu(ClaimPlugin plugin, RentUI ui, LandsRepository lands, RentRegistry rents, RentMoney money) {
        super(plugin, MenuType.GENERIC_9X6, "Rents of my chunks");
        this.ui = ui;
        this.lands = lands;
        this.rents = rents;
        this.money = money;
        this.chunks = ItemPopulator.builder(RentPlace.class)
            .slots(IntStream.range(0, 45).toArray())
            .itemProvider((context, place) -> this.icon(place))
            .actionProvider(place -> click -> this.ui.open(click.getPlayer(), place, true))
            .build();
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        this.addNextPageButton(50);
        this.addPreviousPageButton(48);
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> items) {
        List<RentPlace> places = this.lands.getByOwner(context.getPlayer()).stream()
            .flatMap(land -> land.getPositions().stream().map(chunk -> new RentPlace(land, chunk)))
            .sorted(ORDER)
            .toList();
        this.chunks.populateTo(context, places, items);
    }

    private NightItem icon(RentPlace place) {
        ChunkRent rent = this.rents.get(place.key());
        Material material = rent == null ? Material.GRAY_CONCRETE
            : rent.contract() == null ? Material.LIME_CONCRETE
            : rent.contract().late() ? Material.RED_CONCRETE : Material.YELLOW_CONCRETE;

        return NightItem.fromType(material).localized(RentLang.MANAGER_CHUNK).hideAllComponents().replace(ctx -> ctx
            .with(place.land().placeholders())
            .with(RentLang.CHUNK, () -> place.chunk().getX() + ", " + place.chunk().getZ())
            .with(RentLang.STATE, () -> RentLang.state(rent))
            .with(CommonPlaceholders.GENERIC_NAME, () -> {
                if (rent == null || rent.contract() == null) return "-";
                String name = Bukkit.getOfflinePlayer(rent.contract().renter()).getName();
                return name == null ? "?" : name;
            })
            .with(RentLang.RENT_PRICE, () -> rent == null ? "-" : RentLang.RENT_EVERY.text()
                .replace(RentLang.RENT_PRICE, this.money.format(rent.terms().rentPrice()))
                .replace(RentLang.PERIOD, RentLang.period(rent.terms().period()).text())));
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
