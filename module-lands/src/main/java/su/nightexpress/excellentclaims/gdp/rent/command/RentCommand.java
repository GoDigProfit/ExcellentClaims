package su.nightexpress.excellentclaims.gdp.rent.command;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.command.CommandExtension;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentPerms;
import su.nightexpress.excellentclaims.gdp.rent.RentPlace;
import su.nightexpress.excellentclaims.gdp.rent.ui.RentUI;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.excellentclaims.land.data.model.LandClaim;
import su.nightexpress.nightcore.commands.Commands;
import su.nightexpress.nightcore.commands.context.CommandContext;
import su.nightexpress.nightcore.commands.context.ParsedArguments;
import su.nightexpress.nightcore.commands.exceptions.CommandSyntaxException;
import su.nightexpress.nightcore.commands.tree.ExecutableNode;
import su.nightexpress.nightcore.util.geodata.pos.ChunkPos;

/** /land rent: the rent of the chunk where the player stands. */
@NullMarked
public final class RentCommand implements CommandExtension {

    private final LandsRepository lands;
    private final RentUI          ui;

    public RentCommand(LandsRepository lands, RentUI ui) {
        this.lands = lands;
        this.ui = ui;
    }

    @Override
    public ExecutableNode createCommand() {
        return Commands.literal("rent", builder -> builder
            .playerOnly()
            .description(RentLang.COMMAND_RENT)
            .permission(RentPerms.RENT)
            .executes(this::run));
    }

    private boolean run(CommandContext context, ParsedArguments arguments) throws CommandSyntaxException {
        Player player = context.getPlayerOrThrow();
        ChunkPos chunk = ChunkPos.from(player.getChunk());
        LandClaim land = this.lands.getPrioritizedClaim(player.getWorld(), chunk);
        if (land == null) throw CommandSyntaxException.custom(RentLang.NOT_RENTABLE);

        this.ui.open(player, new RentPlace(land, chunk), false);
        return true;
    }
}
