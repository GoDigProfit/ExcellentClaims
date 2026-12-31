package su.nightexpress.excellentclaims.gdp.rent;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.codec.ConfigCodecs;
import su.nightexpress.nightcore.configuration.property.ConfigProperty;

/**
 * The limits of renting chunks.
 *
 * @param currency          the id of a currency of nightcore
 * @param minimumPeriodDays the shortest time between two payments
 * @param firstChangeDays   how long the terms stay the same after a chunk was rented
 * @param changeDays        how long the terms stay the same after the owner changed them
 * @param lateDays          how long a renter can be late with a payment before losing the chunk
 */
@NullMarked
public record RentSettings(String currency,
                           int minimumPeriodDays,
                           int firstChangeDays,
                           int changeDays,
                           int lateDays) {

    private static final ConfigProperty<String> CURRENCY = ConfigProperty.of(ConfigCodecs.STRING,
        "Rent.Currency",
        "vault",
        "The currency of prices and rents. 'vault' is the main money of the server.",
        "Other values are those of nightcore, such as 'excellenteconomy_coins'."
    );

    private static final ConfigProperty<Integer> MINIMUM_PERIOD_DAYS = ConfigProperty.of(ConfigCodecs.INT,
        "Rent.Minimum-Period-Days",
        1,
        "The shortest time between two rents, in real days, so that owners can not collect rent too often.",
        "Owners choose between a day (1), a week (7) and a month (30). Shorter ones than this are not offered.",
        "A chunk that is already rented keeps its period."
    );

    private static final ConfigProperty<Integer> FIRST_CHANGE_DAYS = ConfigProperty.of(ConfigCodecs.INT,
        "Rent.Days-Before-First-Change",
        7,
        "How many real days after a chunk was rented its owner can change the rent or the period for the first time."
    );

    private static final ConfigProperty<Integer> CHANGE_DAYS = ConfigProperty.of(ConfigCodecs.INT,
        "Rent.Days-Between-Changes",
        7,
        "How many real days an owner waits between two changes of the rent or the period of a rented chunk.",
        "The prices of a chunk that nobody rents can always be changed."
    );

    private static final ConfigProperty<Integer> LATE_DAYS = ConfigProperty.of(ConfigCodecs.INT,
        "Rent.Days-Late-Allowed",
        3,
        "How many real days a renter can be late with the rent. After that the chunk goes back to its owner."
    );

    public static RentSettings read(FileConfig config) {
        return new RentSettings(
            config.getOrSet(CURRENCY),
            config.getOrSet(MINIMUM_PERIOD_DAYS),
            config.getOrSet(FIRST_CHANGE_DAYS),
            config.getOrSet(CHANGE_DAYS),
            config.getOrSet(LATE_DAYS));
    }

    /** The periods that an owner can choose. There is always one, so a minimum above a month counts as a month. */
    public List<RentPeriod> periods() {
        List<RentPeriod> periods = Stream.of(RentPeriod.values())
            .filter(period -> period.days() >= this.minimumPeriodDays)
            .toList();
        return periods.isEmpty() ? List.of(RentPeriod.MONTH) : periods;
    }

    public long lateMillis() {
        return TimeUnit.DAYS.toMillis(this.lateDays);
    }
}
