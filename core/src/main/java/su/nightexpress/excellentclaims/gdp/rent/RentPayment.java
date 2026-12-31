package su.nightexpress.excellentclaims.gdp.rent;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/** Money that a renter paid to an owner, for the history in the database. */
@NullMarked
public record RentPayment(UUID id, RentKey key, UUID renter, UUID owner, Kind kind, double amount, long paidAt) {

    public enum Kind {
        PURCHASE, RENT
    }

    @Override
    public String toString() {
        return "a payment for " + this.key;
    }
}
