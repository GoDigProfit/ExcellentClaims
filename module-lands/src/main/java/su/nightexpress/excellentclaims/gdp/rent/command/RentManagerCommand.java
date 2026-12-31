package su.nightexpress.excellentclaims.gdp.rent.command;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.command.CommandExtension;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentPerms;
import su.nightexpress.excellentclaims.gdp.rent.ui.RentUI;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.nightcore.commands.Commands;
import su.nightexpress.nightcore.commands.context.CommandContext;
import su.nightexpress.nightcore.commands.context.ParsedArguments;
import su.nightexpress.nightcore.commands.exceptions.CommandSyntaxException;
import su.nightexpress.nightcore.commands.tree.ExecutableNode;

/** /land rentmanager: the rents of all chunks of the player. */
@NullMarked
public final class RentManagerCommand implements CommandExtension {

    private final LandsRepository lands;
    private final RentUI          ui;

    public RentManagerCommand(LandsRepository lands, RentUI ui) {
        this.lands = lands;
        this.ui = ui;
    }

    @Override
    public ExecutableNode createCommand() {
        return Commands.literal("rentmanager", builder -> builder
            .playerOnly()
            .description(RentLang.COMMAND_MANAGER)
            .permission(RentPerms.RENT_MANAGER)
            .executes(this::run));
    }

    private boolean run(CommandContext context, ParsedArguments arguments) throws CommandSyntaxException {
        Player player = context.getPlayerOrThrow();
        if (this.lands.getByOwner(player).isEmpty()) throw CommandSyntaxException.custom(RentLang.NO_LANDS);

        this.ui.openManager(player);
        return true;
    }
}
