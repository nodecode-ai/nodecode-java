package ai.nodecode;

/**
 * Hosted model identifiers and default endpoint constants for the
 * <a href="https://nodecode.ai/">Nodecode</a> API.
 *
 * <p>See <a href="https://nodecode.ai/docs/models">Nodecode models</a> and
 * <a href="https://nodecode.ai/docs/pricing">Nodecode pricing</a> for live
 * context windows and rates.</p>
 */
public final class NodecodeModels {

    /** Default OpenAI-compatible Nodecode API base URL. */
    public static final String DEFAULT_BASE_URL = "https://api.nodecode.ai/v1";

    /**
     * <a href="https://nodecode.ai/cyber">Cyber v1</a> - security reasoning model
     * with a 1M context window and prefix-cached input pricing.
     */
    public static final String CYBER_V1 = "nodecode-cyber-v1";

    /** Decide v1 - fast low-cost classifier and routing model. */
    public static final String DECIDE_V1 = "nodecode-decide-v1";

    /** Image v1 - image generation model served on {@code POST /v1/images/generations}. */
    public static final String IMAGE_V1 = "nodecode-image-v1";

    private NodecodeModels() {
    }
}
