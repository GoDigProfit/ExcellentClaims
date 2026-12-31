package su.nightexpress.excellentclaims.gdp;

import su.nightexpress.nightcore.locale.LangContainer;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers;

/** The messages of our own features. Those about renting are in {@code gdp.rent.RentLang}. */
public final class GdpLang implements LangContainer {

    public static final MessageLocale RULE_CHANGES_TOO_FAST = LangEntry.builder("GDP.Rules.TooFast")
        .chatMessage(
            TagWrappers.RED.wrap("You are changing rules too fast. Wait " +
                TagWrappers.YELLOW.wrap(CommonPlaceholders.GENERIC_TIME) + " seconds.")
        );

    private GdpLang() {
    }
}
