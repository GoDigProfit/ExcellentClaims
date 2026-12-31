package su.nightexpress.excellentclaims.gdp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import su.nightexpress.excellentclaims.gdp.ChangeLimiter.Answer;

class ChangeLimiterTest {

    private static final UUID ALEX = new UUID(0, 1);
    private static final UUID SAM  = new UUID(0, 2);

    private final ChangeLimiter limiter = new ChangeLimiter();

    private Answer ask(UUID player, long now) {
        return this.limiter.ask(player, now, 3, 1000, 250);
    }

    @Test
    void refusesTooManyChangesOfOnePlayer() {
        for (long now : new long[]{0, 100, 200}) assertTrue(this.ask(ALEX, now).allowed());

        assertEquals(new Answer(700, true), this.ask(ALEX, 300));
        assertTrue(this.ask(SAM, 300).allowed());
    }

    @Test
    void tellsAgainAfterAWhile() {
        for (long now : new long[]{0, 100, 200}) this.ask(ALEX, now);

        assertEquals(new Answer(500, true), this.ask(ALEX, 500));
        assertEquals(new Answer(251, false), this.ask(ALEX, 749));
        assertEquals(new Answer(250, true), this.ask(ALEX, 750));
        assertEquals(new Answer(1, false), this.ask(ALEX, 999));
        assertTrue(this.ask(ALEX, 1000).allowed());
        assertEquals(new Answer(100, true), this.ask(ALEX, 1000));
    }

    @Test
    void doesNotCountRefusedChanges() {
        for (long now = 0; now < 1000; now += 10) this.ask(ALEX, now);

        for (long now : new long[]{1000, 1010, 1020}) assertTrue(this.ask(ALEX, now).allowed());
    }

    @Test
    void followsALimitThatChanges() {
        for (long now : new long[]{0, 100, 200}) this.ask(ALEX, now);

        assertEquals(1000 + 200 - 300, this.limiter.ask(ALEX, 300, 1, 1000, 0).waitMillis());
        for (int i = 0; i < 100; i++) assertTrue(this.limiter.ask(ALEX, 300, 0, 1000, 0).allowed());
    }
}
