package su.nightexpress.excellentclaims.gdp.rent;

import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.NullMarked;

/** How often a rent is paid. */
@NullMarked
public enum RentPeriod {

    DAY(1), WEEK(7), MONTH(30);

    private final int days;

    RentPeriod(int days) {
        this.days = days;
    }

    public int days() {
        return this.days;
    }

    public long millis() {
        return TimeUnit.DAYS.toMillis(this.days);
    }

    /** The longest period that is not longer than this number of days. */
    public static RentPeriod ofDays(int days) {
        RentPeriod found = DAY;
        for (RentPeriod period : values()) {
            if (period.days <= days) found = period;
        }
        return found;
    }
}
