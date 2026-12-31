package su.nightexpress.excellentclaims.gdp;

import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.rank.Rank;


/** A member rank with its own permissions, without those that it gets from lower ranks. */
@NullMarked
public record RankRecord(String id, String name, int priority, Set<String> permissions) {

    public static RankRecord of(Rank rank) {
        return new RankRecord(rank.getId().value(), rank.getDisplayName(), rank.getPriority(),
            rank.getBasePermissions().stream().map(Enum::name).collect(Collectors.toUnmodifiableSet()));
    }
}
