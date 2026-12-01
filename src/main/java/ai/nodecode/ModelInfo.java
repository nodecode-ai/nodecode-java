package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Metadata and live pricing for one hosted model on the Nodecode API.
 * See <a href="https://nodecode.ai/docs/models">Nodecode models</a> and
 * <a href="https://nodecode.ai/docs/pricing">Nodecode pricing</a>.
 *
 * @param id model identifier (for example {@link NodecodeModels#CYBER_V1})
 * @param object object type (typically {@code "model"})
 * @param created unix timestamp
 * @param ownedBy owner identifier
 * @param name human-readable model display name, may be {@code null}
 * @param kind model kind ({@code "chat"} or {@code "image"}), may be {@code null}
 * @param contextLength maximum context window in tokens, may be {@code null}
 * @param maxOutputTokens maximum output tokens per completion, may be {@code null}
 * @param pricing live pricing details, may be {@code null}
 */
public record ModelInfo(
        String id,
        String object,
        long created,
        String ownedBy,
        String name,
        String kind,
        Integer contextLength,
        Integer maxOutputTokens,
        ModelPricing pricing
) {
    static ModelInfo fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        return new ModelInfo(
                Json.str(map, "id"),
                Json.str(map, "object"),
                Json.longOrZero(map, "created"),
                Json.str(map, "owned_by"),
                Json.str(map, "name"),
                Json.str(map, "kind"),
                Json.intVal(map, "context_length"),
                Json.intVal(map, "max_output_tokens"),
                ModelPricing.fromJson(Json.obj(map, "pricing"))
        );
    }

    /**
     * Response from {@code GET /v1/models}.
     *
     * @param object object type (typically {@code "list"})
     * @param data hosted models, never {@code null}
     * @param onboarding public discovery and self-serve onboarding links, may be {@code null}
     */
    public record ModelList(String object, List<ModelInfo> data, OnboardingLinks onboarding) {
        /** Compact constructor enforcing unmodifiable model list. */
        public ModelList {
            data = data == null ? List.of() : List.copyOf(data);
        }

        static ModelList fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            List<ModelInfo> models = new ArrayList<>();
            for (Object item : Json.arr(map, "data")) {
                ModelInfo info = ModelInfo.fromJson(Json.asObject(item));
                if (info != null) {
                    models.add(info);
                }
            }
            return new ModelList(
                    Json.str(map, "object"),
                    Collections.unmodifiableList(models),
                    OnboardingLinks.fromJson(Json.obj(map, "onboarding"))
            );
        }
    }

    /**
     * Live per-million-token or per-image pricing returned on model objects.
     *
     * @param inputPerMillion uncached input price per million tokens, may be {@code null}
     * @param cachedInputPerMillion prefix-cached input price per million tokens, may be {@code null}
     * @param outputPerMillion output price per million tokens, may be {@code null}
     * @param perImage per-image price for image models, may be {@code null}
     * @param currency ISO currency code (e.g. {@code "usd"}), may be {@code null}
     * @param longContext long-context cached-input multiplier tier, may be {@code null}
     */
    public record ModelPricing(
            Double inputPerMillion,
            Double cachedInputPerMillion,
            Double outputPerMillion,
            Double perImage,
            String currency,
            LongContextPricing longContext
    ) {
        static ModelPricing fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new ModelPricing(
                    Json.doubleVal(map, "input_per_million"),
                    Json.doubleVal(map, "cached_input_per_million"),
                    Json.doubleVal(map, "output_per_million"),
                    Json.doubleVal(map, "per_image"),
                    Json.str(map, "currency"),
                    LongContextPricing.fromJson(Json.obj(map, "long_context"))
            );
        }
    }

    /**
     * Cached-input pricing multiplier above {@code overTokens}.
     *
     * @param overTokens token threshold where the multiplier starts
     * @param cachedInputTimes multiplier applied to cached input price
     */
    public record LongContextPricing(int overTokens, double cachedInputTimes) {
        static LongContextPricing fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new LongContextPricing(
                    Json.intOrZero(map, "over_tokens"),
                    Json.doubleOrZero(map, "cached_input_times")
            );
        }
    }

    /**
     * Public discovery and self-serve onboarding URLs returned on unauthenticated
     * {@code GET /v1/models} responses.
     *
     * @param coinsUrl supported currencies endpoint
     * @param challengeUrl proof-of-work challenge endpoint
     * @param ordersUrl crypto order creation endpoint
     * @param openapiUrl OpenAPI schema URL
     * @param skillUrl agent skill markdown URL
     * @param x402KeyUrl x402 key purchase endpoint
     */
    public record OnboardingLinks(
            String coinsUrl,
            String challengeUrl,
            String ordersUrl,
            String openapiUrl,
            String skillUrl,
            String x402KeyUrl
    ) {
        static OnboardingLinks fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new OnboardingLinks(
                    Json.str(map, "coins_url"),
                    Json.str(map, "challenge_url"),
                    Json.str(map, "orders_url"),
                    Json.str(map, "openapi_url"),
                    Json.str(map, "skill_url"),
                    Json.str(map, "x402_key_url")
            );
        }
    }
}
