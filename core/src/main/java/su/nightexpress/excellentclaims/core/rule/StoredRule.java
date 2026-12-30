package su.nightexpress.excellentclaims.core.rule;

import su.nightexpress.excellentclaims.api.rule.ClaimRule;

public record StoredRule<T>(ClaimRule<T> rule, T value) {

}
