package su.nightexpress.excellentclaims.gdp.rent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.nightcore.bridge.currency.Currency;
import su.nightexpress.nightcore.integration.currency.EconomyBridge;

/** Moves money between players, who can be offline. Use it on the main thread only. */
@NullMarked
public final class RentMoney {

    public enum Result {
        PAID, NOT_ENOUGH, ERROR
    }

    private static final String VAULT         = "vault";
    private static final String VAULT_SERVICE = "net.milkbowl.vault.economy.Economy";
    private static final int    WAIT_SECONDS  = 10;

    private record Running(CompletableFuture<Result> work, Consumer<Result> then) {
    }

    private final ClaimPlugin plugin;
    private final GdpSettings settings;
    private final Logger      logger;

    private final List<Running> running = new CopyOnWriteArrayList<>();

    public RentMoney(ClaimPlugin plugin, GdpSettings settings, Logger logger) {
        this.plugin = plugin;
        this.settings = settings;
        this.logger = logger;
    }

    /** Null when the plugin of the currency is missing or not ready. */
    private @Nullable Currency currency() {
        String id = this.settings.rent().currency();
        // Vault itself says that everybody has nothing when no economy plugin runs.
        if (id.equals(VAULT) && Bukkit.getServicesManager().getKnownServices().stream()
            .noneMatch(service -> service.getName().equals(VAULT_SERVICE))) return null;

        return EconomyBridge.api().getCurrency(id);
    }

    public String format(double amount) {
        Currency currency = this.currency();
        return currency == null ? String.valueOf(amount) : currency.format(amount);
    }

    public CompletableFuture<Double> balance(UUID player) {
        Currency currency = this.currency();
        if (currency == null) return CompletableFuture.completedFuture(0D);

        Player online = Bukkit.getPlayer(player);
        return online != null ? CompletableFuture.completedFuture(currency.queryBalance(online))
            : currency.queryBalanceAsync(player);
    }

    /**
     * Takes money from one player and gives it to another one.
     *
     * @param then gets the result on the main thread: at once for a player who is online, otherwise later
     */
    public void pay(UUID from, UUID to, double amount, Consumer<Result> then) {
        if (amount <= 0) {
            then.accept(Result.PAID);
            return;
        }

        Currency currency = this.currency();
        if (currency == null) {
            this.logger.warning("The currency '" + this.settings.rent().currency()
                + "' of config/" + GdpSettings.FILE + " does not exist, so rents can not be paid.");
            then.accept(Result.ERROR);
            return;
        }

        Player online = Bukkit.getPlayer(from);
        if (online != null) {
            if (currency.queryBalance(online) < amount) {
                then.accept(Result.NOT_ENOUGH);
                return;
            }
            currency.withdraw(online, amount);
            this.give(currency, to, amount);
            then.accept(Result.PAID);
            return;
        }

        CompletableFuture<Result> work = currency.queryBalanceAsync(from)
            .thenCompose(balance -> balance < amount ? CompletableFuture.completedFuture(Result.NOT_ENOUGH)
                : currency.withdrawAsync(from, amount).thenApply(done -> done ? Result.PAID : Result.ERROR))
            .exceptionally(exception -> {
                this.logger.log(Level.WARNING, "Could not take the rent of the player " + from + ".", exception);
                return Result.ERROR;
            });

        Running payment = new Running(work, result -> {
            if (result == Result.PAID) this.give(currency, to, amount);
            then.accept(result);
        });
        this.running.add(payment);
        work.thenAccept(result -> {
            if (this.plugin.isEnabled()) this.plugin.runTask(() -> this.finish(payment, result));
        });
    }

    private void give(Currency currency, UUID player, double amount) {
        if (Bukkit.getPlayer(player) != null) {
            currency.deposit(player, amount);
            return;
        }
        currency.depositAsync(player, amount).whenComplete((done, exception) -> {
            if (exception == null && Boolean.TRUE.equals(done)) return;
            this.logger.log(Level.SEVERE, "The player " + player + " did not get a rent of " + amount + ".", exception);
        });
    }

    private void finish(Running payment, Result result) {
        // At shutdown, the task of a payment and the wait below can both come here.
        if (this.running.remove(payment)) payment.then().accept(result);
    }

    /** Waits for payments that are not finished. Otherwise a player could pay without it being saved. */
    public void finishAll() {
        for (Running payment : this.running) {
            Result result = payment.work().completeOnTimeout(Result.ERROR, WAIT_SECONDS, TimeUnit.SECONDS).join();
            this.finish(payment, result);
        }
    }
}
