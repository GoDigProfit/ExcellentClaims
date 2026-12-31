package su.nightexpress.excellentclaims.gdp.rent.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.api.service.ActionResult;
import su.nightexpress.excellentclaims.gdp.GdpSettings;
import su.nightexpress.excellentclaims.gdp.rent.ChunkRent;
import su.nightexpress.excellentclaims.gdp.rent.RentLang;
import su.nightexpress.excellentclaims.gdp.rent.RentMoney;
import su.nightexpress.excellentclaims.gdp.rent.RentPeriod;
import su.nightexpress.excellentclaims.gdp.rent.RentService;
import su.nightexpress.excellentclaims.gdp.rent.RentTerms;
import su.nightexpress.nightcore.bridge.common.NightNbtHolder;
import su.nightexpress.nightcore.bridge.dialog.wrap.input.WrappedDialogInput;
import su.nightexpress.nightcore.bridge.dialog.wrap.input.single.WrappedSingleOptionEntry;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.ui.dialog.Dialogs;
import su.nightexpress.nightcore.ui.dialog.build.DialogActions;
import su.nightexpress.nightcore.ui.dialog.build.DialogBases;
import su.nightexpress.nightcore.ui.dialog.build.DialogBodies;
import su.nightexpress.nightcore.ui.dialog.build.DialogButtons;
import su.nightexpress.nightcore.ui.dialog.build.DialogInputs;
import su.nightexpress.nightcore.ui.dialog.build.DialogTypes;

/** The windows of renting: the terms, and the questions before something that can not be taken back. */
@NullMarked
final class RentDialogs {

    private static final String PURCHASE = "purchase";
    private static final String RENT     = "rent";
    private static final String PERIOD   = "period";

    private static final int MAX_PRICE_LENGTH = 16;

    private static final RentTerms NO_TERMS = new RentTerms(0, 0, RentPeriod.WEEK);

    private final RentUI      ui;
    private final RentService service;
    private final RentMoney   money;
    private final GdpSettings settings;

    RentDialogs(RentUI ui, RentService service, RentMoney money, GdpSettings settings) {
        this.ui = ui;
        this.service = service;
        this.money = money;
        this.settings = settings;
    }

    void showTerms(Player player, RentView view) {
        ChunkRent rent = view.rent();
        boolean rented = rent != null && rent.isRented();
        RentTerms terms = rent == null ? NO_TERMS : rent.terms();

        List<WrappedDialogInput> inputs = new ArrayList<>();
        // The renter paid it already, so it can only change when the chunk is free.
        if (!rented) inputs.add(price(PURCHASE, RentLang.INPUT_PRICE, terms.purchasePrice()));
        inputs.add(price(RENT, RentLang.INPUT_RENT, terms.rentPrice()));
        inputs.add(DialogInputs.singleOption(PERIOD, RentLang.INPUT_PERIOD, this.periods(rent, terms)).build());

        Dialogs.showDialog(player, Dialogs.builder()
            .base(DialogBases.builder(RentLang.TERMS_TITLE)
                .body(DialogBodies.plainMessage(rented ? RentLang.TERMS_RENTED : RentLang.TERMS_BODY))
                .inputs(inputs.toArray(WrappedDialogInput[]::new))
                .build())
            .type(DialogTypes.confirmation(DialogButtons.apply(), DialogButtons.cancel()))
            .handleResponse(DialogActions.CANCEL, (viewer, id, input) -> this.ui.finish(player, view, null))
            .handleResponse(DialogActions.APPLY, (viewer, id, input) -> {
                if (input != null) this.ui.finish(player, view, this.save(player, view, terms, rented, input));
            })
            .build());
    }

    private static WrappedDialogInput price(String key, TextLocale label, double price) {
        String text = price == Math.rint(price) ? String.valueOf((long) price) : String.valueOf(price);
        return DialogInputs.text(key, label).initial(text).maxLength(MAX_PRICE_LENGTH).build();
    }

    private List<WrappedSingleOptionEntry> periods(@Nullable ChunkRent rent, RentTerms terms) {
        List<RentPeriod> periods = new ArrayList<>(this.settings.rent().periods());
        if (rent != null && !periods.contains(terms.period())) periods.addFirst(terms.period());

        RentPeriod chosen = periods.contains(terms.period()) ? terms.period() : periods.getFirst();
        return periods.stream()
            .map(period -> new WrappedSingleOptionEntry(period.name().toLowerCase(Locale.ROOT),
                RentLang.period(period).text(), period == chosen))
            .toList();
    }

    private ActionResult save(Player player, RentView view, RentTerms terms, boolean rented, NightNbtHolder input) {
        OptionalDouble purchase = rented ? OptionalDouble.of(terms.purchasePrice())
            : RentTerms.parsePrice(input.getText(PURCHASE).orElse(null));
        OptionalDouble rent = RentTerms.parsePrice(input.getText(RENT).orElse(null));
        if (purchase.isEmpty() || rent.isEmpty()) return ActionResult.fail(RentLang.INVALID_PRICE);

        RentPeriod period = terms.period();
        String chosen = input.getText(PERIOD).orElse("");
        for (RentPeriod option : RentPeriod.values()) {
            if (option.name().equalsIgnoreCase(chosen)) period = option;
        }
        return this.service.setTerms(player, view.place(), view.rent(),
            new RentTerms(purchase.getAsDouble(), rent.getAsDouble(), period));
    }

    void confirmRent(Player player, RentView view, ChunkRent rent) {
        String text = RentLang.CONFIRM_RENT.text()
            .replace(RentLang.PURCHASE_PRICE, this.money.format(rent.terms().purchasePrice()))
            .replace(RentLang.RENT_PRICE, this.money.format(rent.terms().rentPrice()))
            .replace(RentLang.PERIOD, RentLang.period(rent.terms().period()).text());
        this.confirm(player, view, text, () -> this.service.rent(player, view.place(), rent, view.rules(),
            result -> this.ui.finish(player, view, result)));
    }

    void confirmLeave(Player player, RentView view, ChunkRent rent) {
        this.confirm(player, view, RentLang.CONFIRM_LEAVE.text(),
            () -> this.ui.finish(player, view, this.service.leave(player, view.place(), rent)));
    }

    private void confirm(Player player, RentView view, String text, Runnable then) {
        Dialogs.showDialog(player, Dialogs.builder()
            .base(DialogBases.builder(RentLang.CONFIRM_TITLE).body(DialogBodies.plainMessage(text)).build())
            .type(DialogTypes.confirmation(DialogButtons.confirm(), DialogButtons.cancel()))
            .handleResponse(DialogActions.CANCEL, (viewer, id, input) -> this.ui.finish(player, view, null))
            .handleResponse(DialogActions.CONFIRM, (viewer, id, input) -> then.run())
            .build());
    }
}
