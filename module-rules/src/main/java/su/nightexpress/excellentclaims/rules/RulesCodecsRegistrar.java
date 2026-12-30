package su.nightexpress.excellentclaims.rules;

import su.nightexpress.excellentclaims.api.core.DependencyContainer;
import su.nightexpress.excellentclaims.api.rule.RuleDefinition;
import su.nightexpress.excellentclaims.api.rule.RuleResolver;
import su.nightexpress.excellentclaims.core.rule.StoredRule;
import su.nightexpress.excellentclaims.rules.codec.RuleDefinitionCodec;
import su.nightexpress.excellentclaims.rules.codec.StoredRuleCodec;
import su.nightexpress.nightcore.configuration.codec.ConfigCodecs;

public final class RulesCodecsRegistrar {

    private RulesCodecsRegistrar() {
    }

    public static void register(DependencyContainer container) {
        RuleResolver resolver = container.get(RuleResolver.class);

        ConfigCodecs.register(RuleDefinition.class, RuleDefinitionCodec.INSTANCE);
        registerStoredRule(new StoredRuleCodec(resolver));
    }

    // StoredRule is generic, so its class has to be cast to the wildcard type of the codec.
    @SuppressWarnings("unchecked")
    private static void registerStoredRule(StoredRuleCodec codec) {
        ConfigCodecs.register((Class<StoredRule<?>>) (Class<?>) StoredRule.class, codec);
    }
}
