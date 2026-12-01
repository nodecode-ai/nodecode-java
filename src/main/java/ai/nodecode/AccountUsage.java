package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Response from {@code GET /v1/usage}, reporting remaining plan allowance,
 * prepaid credit balances, and active concurrency slots. Calling {@code /v1/usage}
 * costs nothing. See <a href="https://nodecode.ai/docs/pricing">Nodecode pricing</a>.
 *
 * @param object object type
 * @param plan active plan allowance and concurrency, may be {@code null}
 * @param balance prepaid balances by currency, never {@code null}
 * @param pays billing mode indicator, may be {@code null}
 * @param house internal/house concurrency limits when applicable, may be {@code null}
 */
public record AccountUsage(
        String object,
        PlanUsage plan,
        List<Balance> balance,
        String pays,
        HouseUsage house
) {
    /** Compact constructor enforcing unmodifiable balance list. */
    public AccountUsage {
        balance = balance == null ? List.of() : List.copyOf(balance);
    }

    static AccountUsage fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        List<Balance> balances = new ArrayList<>();
        for (Object item : Json.arr(map, "balance")) {
            Balance b = Balance.fromJson(Json.asObject(item));
            if (b != null) {
                balances.add(b);
            }
        }
        return new AccountUsage(
                Json.str(map, "object"),
                PlanUsage.fromJson(Json.obj(map, "plan")),
                Collections.unmodifiableList(balances),
                Json.str(map, "pays"),
                HouseUsage.fromJson(Json.obj(map, "house"))
        );
    }

    /**
     * Active subscription plan allowance and concurrency utilization.
     *
     * @param name internal plan key
     * @param label display label
     * @param requests base request allowance
     * @param carried carried-over request allowance
     * @param used requests consumed in the current window
     * @param left requests remaining in the current window
     * @param resetsAt ISO-8601 timestamp when the allowance resets
     * @param endsAt ISO-8601 timestamp when the plan ends, may be {@code null}
     * @param threads concurrent request slots allowed
     * @param running currently active requests
     */
    public record PlanUsage(
            String name,
            String label,
            long requests,
            long carried,
            double used,
            double left,
            String resetsAt,
            String endsAt,
            int threads,
            int running
    ) {
        static PlanUsage fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new PlanUsage(
                    Json.str(map, "name"),
                    Json.str(map, "label"),
                    Json.longOrZero(map, "requests"),
                    Json.longOrZero(map, "carried"),
                    Json.doubleOrZero(map, "used"),
                    Json.doubleOrZero(map, "left"),
                    Json.str(map, "resets_at"),
                    Json.str(map, "ends_at"),
                    Json.intOrZero(map, "threads"),
                    Json.intOrZero(map, "running")
            );
        }
    }

    /**
     * Prepaid credit balance in one currency, stored in micro-units
     * ({@code 1_000_000} micros = {@code 1.00} major currency unit).
     *
     * @param currency ISO currency code (e.g. {@code "usd"} or {@code "eur"})
     * @param micros balance in millionths of a major currency unit
     */
    public record Balance(String currency, long micros) {

        /**
         * Returns the balance in major currency units (e.g. dollars or euros).
         *
         * @return balance amount
         */
        public double amount() {
            return micros / 1_000_000.0;
        }

        static Balance fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new Balance(Json.str(map, "currency"), Json.longOrZero(map, "micros"));
        }
    }

    /**
     * Concurrency limits on house keys.
     *
     * @param threads allowed concurrent slots
     * @param running currently running requests
     */
    public record HouseUsage(int threads, int running) {
        static HouseUsage fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new HouseUsage(Json.intOrZero(map, "threads"), Json.intOrZero(map, "running"));
        }
    }
}
