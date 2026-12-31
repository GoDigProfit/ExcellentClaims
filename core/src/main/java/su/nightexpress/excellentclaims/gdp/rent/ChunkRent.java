package su.nightexpress.excellentclaims.gdp.rent;

import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A chunk that its owner offers for rent. Chunks that are not for rent have none.
 *
 * @param termsChangedAt when the owner last changed the terms, in milliseconds since 1970
 * @param contract       null while nobody rents the chunk
 */
@NullMarked
public record ChunkRent(RentKey key, RentTerms terms, long termsChangedAt, @Nullable RentContract contract) {

    public boolean isRented() {
        return this.contract != null;
    }

    /** When the owner can change the terms again. In the past when it is possible now. */
    public long termsFixedUntil(RentSettings settings) {
        RentContract contract = this.contract;
        if (contract == null) return 0;

        long first = contract.startedAt() + TimeUnit.DAYS.toMillis(settings.firstChangeDays());
        // A change from before the renting started does not count.
        if (this.termsChangedAt <= contract.startedAt()) return first;
        return Math.max(first, this.termsChangedAt + TimeUnit.DAYS.toMillis(settings.changeDays()));
    }

    /** If the next rent is another one than the renter paid or agreed to before. */
    public boolean hasNewTerms() {
        RentContract contract = this.contract;
        if (contract == null || this.termsChangedAt <= contract.startedAt()) return false;

        Long paidAt = contract.lastPaymentAt();
        return paidAt == null || this.termsChangedAt > paidAt;
    }

    public ChunkRent withTerms(RentTerms terms, long now) {
        return new ChunkRent(this.key, terms, now, this.contract);
    }

    public ChunkRent withContract(@Nullable RentContract contract) {
        return new ChunkRent(this.key, this.terms, this.termsChangedAt, contract);
    }
}
