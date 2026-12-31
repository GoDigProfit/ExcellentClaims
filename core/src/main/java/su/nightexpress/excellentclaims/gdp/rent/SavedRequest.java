package su.nightexpress.excellentclaims.gdp.rent;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/** A rule request as it is in the database, with the chunk and the renter it is about. */
@NullMarked
public record SavedRequest(RentKey key, UUID renter, RuleRequest request) {

    @Override
    public String toString() {
        return "a rule request for " + this.key;
    }
}
