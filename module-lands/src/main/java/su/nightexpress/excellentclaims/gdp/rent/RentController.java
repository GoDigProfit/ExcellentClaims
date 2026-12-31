package su.nightexpress.excellentclaims.gdp.rent;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.api.core.AbstractController;
import su.nightexpress.excellentclaims.api.event.land.LandChunkUnclaimEvent;
import su.nightexpress.excellentclaims.api.event.land.LandChunkUnclaimedEvent;
import su.nightexpress.excellentclaims.api.event.land.LandRemoveEvent;
import su.nightexpress.excellentclaims.api.event.land.LandRemovedEvent;
import su.nightexpress.excellentclaims.land.data.model.LandClaim;

/** Collects the rents, and keeps owners from removing chunks that are rented. */
@NullMarked
public final class RentController extends AbstractController {

    private static final int COLLECT_SECONDS = 20;

    private final RentService       service;
    private final MessageDispatcher messages;

    public RentController(ClaimPlugin plugin, RentService service, MessageDispatcher messages) {
        super(plugin);
        this.service = service;
        this.messages = messages;
    }

    @Override
    protected void onStart() {
        this.addSecondsTask(this.service::collect, COLLECT_SECONDS);
    }

    @Override
    protected void onReload() {

    }

    @Override
    protected void onShutdown() {
        this.service.finishPayments();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.service.remind(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUnclaim(LandChunkUnclaimEvent event) {
        Player player = event.getPlayer();
        if (!(event.getLand() instanceof LandClaim land) || this.service.hasBypass(player)) return;

        ChunkRent rent = this.service.get(new RentPlace(land, event.getChunk()));
        if (rent == null || !rent.isRented()) return;

        event.setCancelled(true);
        this.messages.send(RentLang.CAN_NOT_UNCLAIM, player);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRemove(LandRemoveEvent event) {
        Player player = event.getPlayer();
        if (!(event.getLand() instanceof LandClaim land) || this.service.hasBypass(player)) return;
        if (!this.service.hasRented(land)) return;

        event.setCancelled(true);
        this.messages.send(RentLang.CAN_NOT_REMOVE, player);
    }

    @EventHandler
    public void onUnclaimed(LandChunkUnclaimedEvent event) {
        if (event.getLand() instanceof LandClaim land) this.service.forget(new RentPlace(land, event.getChunk()));
    }

    @EventHandler
    public void onRemoved(LandRemovedEvent event) {
        if (event.getLand() instanceof LandClaim land) this.service.forget(land);
    }
}
