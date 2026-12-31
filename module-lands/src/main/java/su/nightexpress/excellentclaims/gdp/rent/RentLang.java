package su.nightexpress.excellentclaims.gdp.rent;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GRAY;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GREEN;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.RED;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.YELLOW;

import org.jspecify.annotations.Nullable;

import su.nightexpress.excellentclaims.land.LandsPlaceholders;
import su.nightexpress.nightcore.locale.LangContainer;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.IconLocale;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;

/** All texts about renting chunks. */
public final class RentLang implements LangContainer {

    public static final String CHUNK          = "%chunk%";
    public static final String STATE          = "%state%";
    public static final String PURCHASE_PRICE = "%purchase_price%";
    public static final String RENT_PRICE     = "%rent_price%";
    public static final String PERIOD         = "%period%";
    public static final String NEXT_PAYMENT   = "%next_payment%";
    public static final String LAST_PAYMENT   = "%last_payment%";
    public static final String LAST_SEEN      = "%last_seen%";
    public static final String MONEY          = "%money%";
    public static final String RULES          = "%rules%";
    public static final String OWNER          = "%owner%";
    public static final String OLD_VALUE      = "%old_value%";
    public static final String NEW_VALUE      = "%new_value%";

    private static final String PLACE  = YELLOW.wrap(CHUNK) + " of " + YELLOW.wrap(LandsPlaceholders.LAND_NAME);
    private static final String AMOUNT = YELLOW.wrap(CommonPlaceholders.GENERIC_AMOUNT);
    private static final String NAME   = YELLOW.wrap(CommonPlaceholders.GENERIC_NAME);
    private static final String TIME   = YELLOW.wrap(CommonPlaceholders.GENERIC_TIME);

    public static final TextLocale COMMAND_RENT    = text("Command.Rent", "Rent this chunk, or offer it for rent.");
    public static final TextLocale COMMAND_MANAGER = text("Command.Manager", "See the rents of all your chunks.");

    // Answers

    public static final MessageLocale NOT_RENTABLE     = bad("NotRentable", "This chunk is not rentable");
    public static final MessageLocale CHANGED          = bad("Changed", "This changed in the meantime. Look again.");
    public static final MessageLocale NOT_OWNER        = bad("NotOwner", "Only the owner of the land can do this.");
    public static final MessageLocale INVALID_PRICE    = bad("InvalidPrice", "A price must be a positive number.");
    public static final MessageLocale PERIOD_TOO_SHORT = bad("PeriodTooShort", "This period is too short.");
    public static final MessageLocale MONEY_ERROR      = bad("MoneyError", "The payment failed. Try again later.");
    public static final MessageLocale NO_LANDS         = bad("NoLands", "You do not own any land.");
    public static final MessageLocale TERMS_FIXED      = bad("TermsFixed",
        "You can change the rent and the period again in " + TIME);
    public static final MessageLocale NOT_ENOUGH_MONEY = bad("NotEnoughMoney", "You need " + AMOUNT + " for this.");
    public static final MessageLocale CAN_NOT_UNCLAIM  = bad("CanNotUnclaim",
        "This chunk is rented. You can not unclaim it before the renter leaves.");
    public static final MessageLocale CAN_NOT_REMOVE   = bad("CanNotRemove",
        "Some chunks of this land are rented. You can not remove it before the renters leave.");

    public static final MessageLocale TERMS_SAVED      = good("TermsSaved", "The terms for chunk " + PLACE + " are saved.");
    public static final MessageLocale OFFER_STOPPED    = good("OfferStopped", "Chunk " + PLACE + " is not for rent any more.");
    public static final MessageLocale RULES_ASKED      = good("RulesAsked",
        "The renter can now accept or refuse: " + YELLOW.wrap(RULES));
    public static final MessageLocale RULES_TAKEN_BACK = good("RulesTakenBack",
        "You do not ask for this any more: " + YELLOW.wrap(RULES));
    public static final MessageLocale RENTED           = good("Rented",
        "You rent chunk " + PLACE + ". See it with " + YELLOW.wrap("/land rent") + ".");
    public static final MessageLocale LEFT             = good("Left", "You do not rent chunk " + PLACE + " any more.");
    public static final MessageLocale RULES_ACCEPTED   = good("RulesAccepted", "You accepted: " + YELLOW.wrap(RULES));
    public static final MessageLocale RULES_REFUSED    = good("RulesRefused", "You refused: " + YELLOW.wrap(RULES));

    // What happened to a rent of the player

    public static final MessageLocale RENTER_PAID      = news("Renter.Paid", "You paid the rent of " + AMOUNT + " for chunk " + PLACE + ".");
    public static final MessageLocale RENTER_LATE      = bad("Renter.Late",
        "You do not have the " + AMOUNT + " for the rent of chunk " + PLACE + ". You lose it on " + TIME + ".");
    public static final MessageLocale RENTER_LOST      = bad("Renter.Lost",
        "You lost chunk " + PLACE + ", because the rent was not paid.");
    public static final MessageLocale RENTER_NEW_TERMS = news("Renter.NewTerms",
        "The rent of chunk " + PLACE + " changed. The next one is " + AMOUNT + ".");
    public static final MessageLocale RENTER_NEW_RULES = news("Renter.NewRules",
        "The owner asks you for other rules on chunk " + PLACE + ". Stand on it and use " + YELLOW.wrap("/land rent") +
            " to answer.");

    public static final MessageLocale OWNER_RENTED         = news("Owner.Rented", NAME + " rents chunk " + PLACE + " and paid " + AMOUNT + ".");
    public static final MessageLocale OWNER_PAID           = news("Owner.Paid", NAME + " paid the rent of " + AMOUNT + " for chunk " + PLACE + ".");
    public static final MessageLocale OWNER_LATE           = news("Owner.Late", NAME + " could not pay the rent of chunk " + PLACE + ".");
    public static final MessageLocale OWNER_LOST           = news("Owner.Lost",
        NAME + " lost chunk " + PLACE + ", because the rent was not paid. It is for rent again.");
    public static final MessageLocale OWNER_LEFT           = news("Owner.Left", NAME + " left chunk " + PLACE + ". It is for rent again.");
    public static final MessageLocale OWNER_RULES_ACCEPTED = news("Owner.RulesAccepted", NAME + " accepted on chunk " + PLACE + ": " + YELLOW.wrap(RULES));
    public static final MessageLocale OWNER_RULES_REFUSED  = news("Owner.RulesRefused", NAME + " refused on chunk " + PLACE + ": " + YELLOW.wrap(RULES));

    // Words

    public static final TextLocale PERIOD_DAY       = text("Period.Day", "day");
    public static final TextLocale PERIOD_WEEK      = text("Period.Week", "week");
    public static final TextLocale PERIOD_MONTH     = text("Period.Month", "month (30 days)");
    public static final TextLocale RENT_EVERY       = text("RentEvery", RENT_PRICE + " every " + PERIOD);
    public static final TextLocale STATE_NOT_RENT   = text("State.NotForRent", GRAY.wrap("Not for rent"));
    public static final TextLocale STATE_RENTABLE   = text("State.Rentable", GREEN.wrap("Rentable"));
    public static final TextLocale STATE_RENTED     = text("State.Rented", YELLOW.wrap("Rented"));
    public static final TextLocale STATE_LATE       = text("State.Late", RED.wrap("Rented, the rent is late"));
    public static final TextLocale NEVER            = text("Never", "none yet");
    public static final TextLocale ONLINE           = text("Online", "online now");
    public static final TextLocale BACK             = text("Menu.Back", YELLOW.wrap("Back"));
    public static final TextLocale DEFAULT_RULES    = text("Rules.Default", "The default rules of the server.");
    public static final TextLocale MORE_RULES       = text("Rules.More", "and " + CommonPlaceholders.GENERIC_AMOUNT + " more");

    // Menus

    public static final IconLocale OWNER_NO_OFFER = icon("Owner.NoOffer").name("Offer this chunk for rent", GREEN)
        .appendCurrent("State", STATE).br()
        .appendInfo("Other players can then rent it.", "You choose the price and the period.").br()
        .appendClick("Click to set the terms").build();

    public static final IconLocale OWNER_TERMS = icon("Owner.Terms").name("Terms", YELLOW)
        .appendCurrent("State", STATE)
        .appendCurrent("Purchase price", PURCHASE_PRICE)
        .appendCurrent("Rent", RENT_PRICE + " every " + PERIOD).br()
        .appendInfo("While it is rented, you can only change", "the rent from time to time.").br()
        .appendClick("Click to change").build();

    public static final IconLocale OWNER_RENTER = icon("Owner.Renter").rawName(YELLOW.wrap(CommonPlaceholders.GENERIC_NAME))
        .appendCurrent("Last connection", LAST_SEEN)
        .appendCurrent("Money", MONEY)
        .appendCurrent("Last rent paid", LAST_PAYMENT)
        .appendCurrent("Next rent", NEXT_PAYMENT).build();

    public static final IconLocale OWNER_NO_RENTER = icon("Owner.NoRenter").name("Nobody rents this chunk", GRAY).build();

    public static final IconLocale OWNER_STOP = icon("Owner.Stop").name("Stop the offer", RED)
        .appendInfo("The chunk is not for rent any more.").br()
        .appendClick("Click to stop").build();

    public static final IconLocale OWNER_RULES_SAME = icon("Owner.RulesSame").name("Rules", YELLOW)
        .appendInfo("The chunk keeps its rules when you", "change those of the land. The renter",
            "must agree to each other rule.").build();

    public static final IconLocale OWNER_RULES_DIFFERENT = icon("Owner.RulesDifferent").name("Rules", YELLOW)
        .appendInfo("Your land has other rules now:").rawLore(RULES).br()
        .appendClick("Click to ask the renter for them").build();

    public static final IconLocale OWNER_HISTORY = icon("Owner.History").name("Asked rule changes", YELLOW)
        .appendCurrent("Without an answer", CommonPlaceholders.GENERIC_AMOUNT).br()
        .appendClick("Click to see all of them").build();

    public static final IconLocale OFFER_TERMS = icon("Offer.Terms").name("Rent this chunk", YELLOW)
        .appendCurrent("Land", LandsPlaceholders.LAND_NAME)
        .appendCurrent("Owner", OWNER)
        .appendCurrent("Purchase price", PURCHASE_PRICE)
        .appendCurrent("Rent", RENT_PRICE + " every " + PERIOD).build();

    public static final IconLocale OFFER_RULES = icon("Offer.Rules").name("Rules of the chunk", YELLOW)
        .rawLore(RULES).br()
        .appendInfo("They stay the same while you rent it,", "unless you agree to others.").build();

    public static final IconLocale OFFER_RENT = icon("Offer.Rent").name("Rent", GREEN)
        .appendInfo("You pay " + PURCHASE_PRICE + " now, and the first", "rent after one " + PERIOD + ".").br()
        .appendInfo("Only you can build here then.").br()
        .appendClick("Click to rent").build();

    public static final IconLocale RENTER_TERMS = icon("Renter.Terms").name("Your chunk", YELLOW)
        .appendCurrent("Land", LandsPlaceholders.LAND_NAME)
        .appendCurrent("Owner", OWNER)
        .appendCurrent("State", STATE)
        .appendCurrent("Rent", RENT_PRICE + " every " + PERIOD)
        .appendCurrent("Last rent paid", LAST_PAYMENT)
        .appendCurrent("Next rent", NEXT_PAYMENT).br()
        .appendInfo("It is taken from your money.").build();

    public static final IconLocale RENTER_RULES = icon("Renter.Rules").name("Rules of the chunk", YELLOW)
        .rawLore(RULES).br()
        .appendInfo("They stay the same while you rent it,", "unless you agree to others.").br()
        .appendClick("Click to see what the owner asked").build();

    public static final IconLocale RENTER_ASKED_RULES = icon("Renter.AskedRules").name("The owner wants other rules", GREEN)
        .rawLore(RULES).br()
        .appendClick("Click to accept or refuse each one").build();

    public static final IconLocale RENTER_LEAVE = icon("Renter.Leave").name("Leave this chunk", RED)
        .appendInfo("You pay no more rent, and lose the", "chunk with everything on it.",
            "You do not get your money back.").br()
        .appendClick("Click to leave").build();

    public static final IconLocale MANAGER_CHUNK = icon("Manager.Chunk").name("Chunk " + CHUNK, YELLOW)
        .appendCurrent("Land", LandsPlaceholders.LAND_NAME)
        .appendCurrent("State", STATE)
        .appendCurrent("Renter", CommonPlaceholders.GENERIC_NAME)
        .appendCurrent("Rent", RENT_PRICE).br()
        .appendClick("Click to manage").build();

    // The history of the rule changes. The first line of an icon is the name of the rule

    public static final TextLocale REQUEST_CHANGE     = text("Request.Change", GRAY.wrap("Change: ") + OLD_VALUE + GRAY.wrap(" → ") + NEW_VALUE);
    public static final TextLocale REQUEST_ASKED      = text("Request.Asked", GRAY.wrap("Asked by " + CommonPlaceholders.GENERIC_NAME + ", " + CommonPlaceholders.GENERIC_TIME));
    public static final TextLocale REQUEST_WAITING    = text("Request.Waiting", YELLOW.wrap("No answer yet"));
    public static final TextLocale REQUEST_ACCEPTED   = text("Request.Accepted", GREEN.wrap("Accepted by " + CommonPlaceholders.GENERIC_NAME + ", " + CommonPlaceholders.GENERIC_TIME));
    public static final TextLocale REQUEST_REFUSED    = text("Request.Refused", RED.wrap("Refused by " + CommonPlaceholders.GENERIC_NAME + ", " + CommonPlaceholders.GENERIC_TIME));
    public static final TextLocale REQUEST_TAKEN_BACK = text("Request.TakenBack", GRAY.wrap("Taken back by " + CommonPlaceholders.GENERIC_NAME + ", " + CommonPlaceholders.GENERIC_TIME));
    public static final TextLocale CLICK_ACCEPT       = text("Request.ClickAccept", GREEN.wrap("→ Left click to accept"));
    public static final TextLocale CLICK_REFUSE       = text("Request.ClickRefuse", RED.wrap("→ Right click to refuse"));
    public static final TextLocale CLICK_TAKE_BACK    = text("Request.ClickTakeBack", YELLOW.wrap("→ Click to take this back"));
    public static final TextLocale CLICK_ASK_AGAIN    = text("Request.ClickAskAgain", YELLOW.wrap("→ Click to ask again"));

    public static final IconLocale REQUESTS_NONE = icon("Requests.None").name("No rule changes were asked", GRAY).build();

    public static final IconLocale REQUESTS_ALL = icon("Requests.All").name("Answer all", GREEN)
        .appendCurrent("Without an answer", CommonPlaceholders.GENERIC_AMOUNT).br()
        .appendClick("Left click to accept all")
        .appendClick("Right click to refuse all", RED).build();

    // Windows

    public static final TextLocale TERMS_TITLE   = text("Dialog.Terms.Title", "Rent of the chunk");
    public static final TextLocale TERMS_BODY    = text("Dialog.Terms.Body",
        "The renter pays the purchase price once, and then the rent after every period.");
    public static final TextLocale TERMS_RENTED  = text("Dialog.Terms.Rented",
        "The new rent starts with the next payment. After this you can not change it for some days.");
    public static final TextLocale INPUT_PRICE   = text("Dialog.Terms.PurchasePrice", "Purchase price");
    public static final TextLocale INPUT_RENT    = text("Dialog.Terms.Rent", "Rent");
    public static final TextLocale INPUT_PERIOD  = text("Dialog.Terms.Period", "Every");
    public static final TextLocale CONFIRM_TITLE = text("Dialog.Confirm.Title", "Are you sure?");
    public static final TextLocale CONFIRM_RENT  = text("Dialog.Confirm.Rent",
        "You pay " + PURCHASE_PRICE + " now, and " + RENT_PRICE + " every " + PERIOD + ".");
    public static final TextLocale CONFIRM_LEAVE = text("Dialog.Confirm.Leave",
        "You lose the chunk with everything on it, and do not get your money back.");

    private RentLang() {
    }

    public static TextLocale period(RentPeriod period) {
        return switch (period) {
            case DAY -> PERIOD_DAY;
            case WEEK -> PERIOD_WEEK;
            case MONTH -> PERIOD_MONTH;
        };
    }

    public static String state(@Nullable ChunkRent rent) {
        if (rent == null) return STATE_NOT_RENT.text();
        if (rent.contract() == null) return STATE_RENTABLE.text();
        return rent.contract().late() ? STATE_LATE.text() : STATE_RENTED.text();
    }

    private static TextLocale text(String path, String text) {
        return LangEntry.builder("GDP.Rent." + path).text(text);
    }

    private static MessageLocale good(String path, String text) {
        return LangEntry.builder("GDP.Rent.Message." + path).chatMessage(GREEN.wrap(text));
    }

    private static MessageLocale bad(String path, String text) {
        return LangEntry.builder("GDP.Rent.Message." + path).chatMessage(RED.wrap(text));
    }

    private static MessageLocale news(String path, String text) {
        return LangEntry.builder("GDP.Rent.Message." + path).chatMessage(GRAY.wrap(text));
    }

    private static IconLocale.Builder icon(String path) {
        return LangEntry.iconBuilder("GDP.Rent.Menu." + path);
    }
}
