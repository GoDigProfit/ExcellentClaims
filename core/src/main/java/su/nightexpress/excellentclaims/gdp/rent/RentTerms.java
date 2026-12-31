package su.nightexpress.excellentclaims.gdp.rent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.OptionalDouble;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What an owner asks for a chunk.
 *
 * @param purchasePrice paid once, when the renting starts
 * @param rentPrice     paid after every period
 */
@NullMarked
public record RentTerms(double purchasePrice, double rentPrice, RentPeriod period) {

    /** Above this, a double can not hold the cents any more. */
    private static final double MAX_PRICE = 1_000_000_000_000D;

    /** Reads a price that a player typed. Empty when it is not a price. */
    public static OptionalDouble parsePrice(@Nullable String text) {
        if (text == null) return OptionalDouble.empty();
        try {
            BigDecimal price = new BigDecimal(text.trim().replace(',', '.')).setScale(2, RoundingMode.HALF_UP);
            if (price.signum() < 0 || price.doubleValue() > MAX_PRICE) return OptionalDouble.empty();
            return OptionalDouble.of(price.doubleValue());
        }
        catch (NumberFormatException exception) {
            return OptionalDouble.empty();
        }
    }
}
