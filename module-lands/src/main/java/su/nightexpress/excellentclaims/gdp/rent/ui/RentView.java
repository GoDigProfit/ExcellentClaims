package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.Map;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentPlace;
import su.nightexpress.nightcore.userdata.UserData;

/**
 * What the menu of a chunk shows. It stays the same while the menu is open.
 *
 * @param rent        null when the chunk is not for rent
 * @param rules       the rules of the land
 * @param other       the renter for the owner, and the owner for everybody else
 * @param otherMoney  how much money the renter has
 * @param fromManager if the back button goes to the manager
 * @param history     if the player looks at the asked rule changes, not at the menu of the chunk
 */
@NullMarked
public record RentView(Role role,
                       RentPlace place,
                       @Nullable ChunkRent rent,
                       Map<String, String> rules,
                       @Nullable UserData other,
                       double otherMoney,
                       boolean fromManager,
                       boolean history) {

    public enum Role {
        OWNER, RENTER, VISITOR
    }
}
