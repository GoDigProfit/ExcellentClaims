package su.nightexpress.excellentclaims.gdp.rent;

import java.nio.file.Path;
import java.util.logging.Logger;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.ClaimsConstants;
import su.nightexpress.excellentclaims.api.MessageDispatcher;
import su.nightexpress.excellentclaims.api.claim.ClaimPermissionAPI;
import su.nightexpress.excellentclaims.api.command.CommandRegistry;
import su.nightexpress.excellentclaims.api.core.DependencyContainer;
import su.nightexpress.excellentclaims.api.rule.RulesAPI;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.excellentclaims.gdp.rent.command.RentCommand;
import su.nightexpress.excellentclaims.gdp.rent.command.RentManagerCommand;
import su.nightexpress.excellentclaims.gdp.rent.ui.RentUI;
import su.nightexpress.excellentclaims.land.LandsModule;
import su.nightexpress.excellentclaims.land.LandsRepository;
import su.nightexpress.nightcore.userdata.UserDataManager;

/** Adds the renting of chunks to the lands. It needs the database. */
@NullMarked
public final class RentConfiguration {

    private RentConfiguration() {
    }

    public static void configure(LandsModule module, DependencyContainer container) {
        Logger logger = container.get(Logger.class);
        RentRegistry rents = container.getOrNull(RentRegistry.class);
        if (rents == null) {
            logger.info("Chunks can not be rented, because the database is off in config/" + GdpSettings.FILE + ".");
            return;
        }

        ClaimPlugin plugin = container.get(ClaimPlugin.class);
        GdpSettings settings = container.get(GdpSettings.class);
        LandsRepository lands = container.get(LandsRepository.class);
        MessageDispatcher messages = container.get(MessageDispatcher.class);
        plugin.injectLang(RentLang.class);

        RentMoney money = new RentMoney(plugin, settings, logger);
        RentService service = new RentService(rents, settings, lands, container.get(ClaimPermissionAPI.class), money,
            container.get(RulesAPI.class), messages);

        Path menuDir = plugin.dataPath().resolve(ClaimsConstants.DIR_MENU);
        RentUI ui = new RentUI(plugin, logger, menuDir, container.get(UserDataManager.class), lands, rents, service,
            money, container.get(RulesAPI.class), settings, messages);
        module.addComponent(ui);
        module.addComponent(new RentController(plugin, service, messages));

        CommandRegistry commands = container.get(CommandRegistry.class);
        commands.registerCommand(new RentCommand(lands, ui));
        commands.registerCommand(new RentManagerCommand(lands, ui));
    }
}
