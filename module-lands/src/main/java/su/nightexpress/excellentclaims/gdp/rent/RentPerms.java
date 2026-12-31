package su.nightexpress.excellentclaims.gdp.rent;

import org.bukkit.permissions.Permission;

import su.nightexpress.excellentclaims.land.permission.LandPerms;

public final class RentPerms {

    public static final Permission RENT         = LandPerms.COMMAND.create("land.rent");
    public static final Permission RENT_MANAGER = LandPerms.COMMAND.create("land.rentmanager");

    private RentPerms() {
    }

    /** Makes the permissions, so that they are there when those of the lands are registered. */
    public static void load() {
    }
}
