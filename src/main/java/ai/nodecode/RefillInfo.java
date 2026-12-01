package ai.nodecode;

import java.io.Serializable;
import java.util.Map;

/**
 * Programmatic refill endpoints returned alongside an HTTP 402
 * {@code insufficient_balance} response.
 *
 * <p>Manual top-ups are also available at
 * <a href="https://nodecode.ai/account/top-up">nodecode.ai/account/top-up</a>.</p>
 *
 * @param url primary refill endpoint URL
 * @param method HTTP method expected by {@code url}
 * @param auth authentication scheme hint, if provided
 * @param balanceUrl endpoint returning current account balance
 * @param coinsUrl endpoint listing supported crypto refill currencies
 * @param openapiUrl OpenAPI specification URL
 * @param x402TopupUrl x402 single-call top-up endpoint URL
 * @param minUsd minimum refill amount in USD, if provided
 */
public record RefillInfo(
        String url,
        String method,
        String auth,
        String balanceUrl,
        String coinsUrl,
        String openapiUrl,
        String x402TopupUrl,
        Double minUsd
) implements Serializable {
    private static final long serialVersionUID = 1L;
    static RefillInfo fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        return new RefillInfo(
                Json.str(map, "url"),
                Json.str(map, "method"),
                Json.str(map, "auth"),
                Json.str(map, "balance_url"),
                Json.str(map, "coins_url"),
                Json.str(map, "openapi_url"),
                Json.str(map, "x402_topup_url"),
                Json.doubleVal(map, "min_usd")
        );
    }
}
