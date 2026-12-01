package ai.nodecode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe, zero-dependency HTTP client for the
 * <a href="https://nodecode.ai/">Nodecode</a> API.
 *
 * <p>Targets {@value NodecodeModels#DEFAULT_BASE_URL} by default and reads
 * {@code NODECODE_API_KEY} from the environment when no explicit key is supplied.
 * Public model listing endpoints ({@link #listModels()} and {@link #getModel(String)})
 * work without an API key.</p>
 */
public final class NodecodeClient {

    /** Environment variable read by {@link #create()} and {@link #builder()}. */
    public static final String ENV_API_KEY = "NODECODE_API_KEY";

    private static final String DEFAULT_USER_AGENT = "nodecode-java/0.1.0";
    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(15);

    private final String apiKey;
    private final String baseUrl;
    private final HttpClient httpClient;
    private final Duration requestTimeout;
    private final String userAgent;

    private NodecodeClient(Builder b) {
        this.apiKey = b.apiKey != null ? b.apiKey : System.getenv(ENV_API_KEY);
        this.baseUrl = trimTrailingSlash(b.baseUrl != null ? b.baseUrl : NodecodeModels.DEFAULT_BASE_URL);
        this.httpClient = b.httpClient != null
                ? b.httpClient
                : HttpClient.newBuilder()
                        .connectTimeout(DEFAULT_CONNECT_TIMEOUT)
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build();
        this.requestTimeout = b.requestTimeout;
        this.userAgent = (b.userAgent != null && !b.userAgent.isBlank()) ? b.userAgent : DEFAULT_USER_AGENT;
    }

    /**
     * Creates a client using {@code NODECODE_API_KEY} from the environment
     * and the default base URL ({@value NodecodeModels#DEFAULT_BASE_URL}).
     *
     * @return new client instance
     */
    public static NodecodeClient create() {
        return builder().build();
    }

    /**
     * Creates a client authenticated with an explicit Nodecode API key ({@code sk-nc-...}).
     *
     * @param apiKey Nodecode API key
     * @return new client instance
     */
    public static NodecodeClient create(String apiKey) {
        return builder().apiKey(apiKey).build();
    }

    /**
     * Returns a new client builder.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the configured API base URL without a trailing slash.
     *
     * @return API base URL
     */
    public String baseUrl() {
        return baseUrl;
    }

    /**
     * Sends a non-streaming {@code POST /v1/chat/completions} request.
     *
     * <p>If {@code request.model()} is blank, defaults to {@link NodecodeModels#CYBER_V1}.</p>
     *
     * @param request chat completion parameters
     * @return parsed chat completion response
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public ChatCompletionResponse chatCompletion(ChatCompletionRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        String payload = Json.stringify(request.toJson(false));
        Map<String, Object> body = sendJson("POST", "/chat/completions", payload);
        return ChatCompletionResponse.fromJson(body);
    }

    /**
     * Opens a Server-Sent Events stream for {@code POST /v1/chat/completions}
     * with {@code stream: true}.
     *
     * <p>Always close the returned {@link ChatCompletionStream} in a
     * {@code try-with-resources} block.</p>
     *
     * @param request chat completion parameters
     * @return closeable stream of {@link ChatCompletionChunk}
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public ChatCompletionStream chatCompletionStream(ChatCompletionRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        String payload = Json.stringify(request.toJson(true));
        HttpRequest httpReq = newRequestBuilder("/chat/completions", "text/event-stream")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<InputStream> resp;
        try {
            resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NodecodeException("Request interrupted", e);
        } catch (IOException e) {
            throw new NodecodeException("Transport error calling /chat/completions: " + e.getMessage(), e);
        }

        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String errBody = readAndClose(resp.body());
            throw NodecodeException.fromHttpResponse(
                    resp.statusCode(),
                    resp.headers().firstValue("x-request-id").orElse(null),
                    resp.headers().firstValue("x-nodecode-refill-url").orElse(null),
                    errBody
            );
        }
        return new ChatCompletionStream(resp.body());
    }

    /**
     * Fetches {@code GET /v1/models} with live pricing and onboarding links.
     * Works with or without an API key and costs nothing.
     *
     * @return model catalog response
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public ModelInfo.ModelList listModels() {
        return ModelInfo.ModelList.fromJson(sendJson("GET", "/models", null));
    }

    /**
     * Fetches {@code GET /v1/models/{id}} for a single model (for example
     * {@link NodecodeModels#CYBER_V1}). Works with or without an API key.
     *
     * @param modelId hosted model identifier
     * @return model metadata and live pricing
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public ModelInfo getModel(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("modelId must not be empty");
        }
        String encoded = URLEncoder.encode(modelId, StandardCharsets.UTF_8).replace("+", "%20");
        return ModelInfo.fromJson(sendJson("GET", "/models/" + encoded, null));
    }

    /**
     * Fetches {@code GET /v1/usage} for the configured API key, returning remaining
     * plan allowance, prepaid balance, and running concurrency slots. Costs nothing.
     *
     * @return account usage summary
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public AccountUsage usage() {
        return AccountUsage.fromJson(sendJson("GET", "/usage", null));
    }

    /**
     * Sends {@code POST /v1/images/generations} using {@link NodecodeModels#IMAGE_V1}
     * by default.
     *
     * @param request image generation parameters
     * @return generated image response
     * @throws NodecodeException on HTTP 4xx/5xx or transport failure
     */
    public ImageGeneration.Response generateImage(ImageGeneration.Request request) {
        Objects.requireNonNull(request, "request must not be null");
        String payload = Json.stringify(request.toJson());
        return ImageGeneration.Response.fromJson(sendJson("POST", "/images/generations", payload));
    }

    private Map<String, Object> sendJson(String method, String path, String jsonBody) {
        HttpRequest.Builder rb = newRequestBuilder(path, "application/json");
        if (jsonBody != null) {
            rb.header("Content-Type", "application/json");
            rb.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else {
            rb.method(method, HttpRequest.BodyPublishers.noBody());
        }

        HttpResponse<String> resp;
        try {
            resp = httpClient.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NodecodeException("Request interrupted", e);
        } catch (IOException e) {
            throw new NodecodeException("Transport error calling " + path + ": " + e.getMessage(), e);
        }

        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw NodecodeException.fromHttpResponse(
                    resp.statusCode(),
                    resp.headers().firstValue("x-request-id").orElse(null),
                    resp.headers().firstValue("x-nodecode-refill-url").orElse(null),
                    resp.body()
            );
        }

        try {
            return Json.asObject(Json.parse(resp.body()));
        } catch (RuntimeException e) {
            throw new NodecodeException("Failed decoding JSON from " + path + ": " + e.getMessage(), e);
        }
    }

    private HttpRequest.Builder newRequestBuilder(String path, String accept) {
        HttpRequest.Builder rb = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Accept", accept)
                .header("User-Agent", userAgent);
        if (apiKey != null && !apiKey.isBlank()) {
            rb.header("Authorization", "Bearer " + apiKey);
        }
        if (requestTimeout != null) {
            rb.timeout(requestTimeout);
        }
        return rb;
    }

    private static String readAndClose(InputStream in) {
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            byte[] bytes = stream.readNBytes(1 << 20);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static String trimTrailingSlash(String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }
        return url.substring(0, end);
    }

    /** Mutable builder for {@link NodecodeClient}. */
    public static final class Builder {
        private String apiKey;
        private String baseUrl;
        private HttpClient httpClient;
        private Duration requestTimeout;
        private String userAgent;

        private Builder() {
        }

        /**
         * Sets the API key ({@code sk-nc-...}). Overrides {@code NODECODE_API_KEY}.
         *
         * @param apiKey API key string
         * @return this builder
         */
        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        /**
         * Overrides the API base URL (defaults to {@value NodecodeModels#DEFAULT_BASE_URL}).
         *
         * @param baseUrl base URL
         * @return this builder
         */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /**
         * Supplies a custom {@link HttpClient} (for example custom proxy, TLS, or executor).
         *
         * @param httpClient custom HTTP client
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        /**
         * Sets an optional per-request timeout.
         *
         * @param requestTimeout per-request timeout duration
         * @return this builder
         */
        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = requestTimeout;
            return this;
        }

        /**
         * Overrides the {@code User-Agent} request header.
         *
         * @param userAgent custom user agent
         * @return this builder
         */
        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        /**
         * Builds the immutable {@link NodecodeClient}.
         *
         * @return new client instance
         */
        public NodecodeClient build() {
            return new NodecodeClient(this);
        }
    }
}
