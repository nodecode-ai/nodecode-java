package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Request payload for {@code POST /v1/chat/completions}.
 *
 * <p>If {@link #model()} is blank, {@link NodecodeClient#chatCompletion} and
 * {@link NodecodeClient#chatCompletionStream} default to {@link NodecodeModels#CYBER_V1}.
 * Because Cyber v1 reasons before answering and {@code maxTokens} includes
 * reasoning tokens, leave enough headroom (at least a few hundred tokens) to
 * avoid empty content with {@code finish_reason: "length"}. See the
 * <a href="https://nodecode.ai/docs/cyber">Cyber v1 API quickstart</a>.</p>
 */
public final class ChatCompletionRequest {

    private final String model;
    private final List<Message> messages;
    private final Integer maxTokens;
    private final Integer maxCompletionTokens;
    private final Double temperature;
    private final Double topP;
    private final List<String> stop;
    private final List<Tool> tools;
    private final Object toolChoice;
    private final Boolean parallelToolCalls;
    private final ResponseFormat responseFormat;
    private final String reasoningEffort;
    private final Integer seed;
    private final String user;
    private final StreamOptions streamOptions;

    private ChatCompletionRequest(Builder b) {
        this.model = b.model;
        this.messages = List.copyOf(b.messages);
        this.maxTokens = b.maxTokens;
        this.maxCompletionTokens = b.maxCompletionTokens;
        this.temperature = b.temperature;
        this.topP = b.topP;
        this.stop = b.stop == null ? List.of() : List.copyOf(b.stop);
        this.tools = b.tools == null ? List.of() : List.copyOf(b.tools);
        this.toolChoice = b.toolChoice;
        this.parallelToolCalls = b.parallelToolCalls;
        this.responseFormat = b.responseFormat;
        this.reasoningEffort = b.reasoningEffort;
        this.seed = b.seed;
        this.user = b.user;
        this.streamOptions = b.streamOptions;
    }

    /**
     * Returns a new request builder.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the requested model identifier, or {@code null} to use {@link NodecodeModels#CYBER_V1}.
     *
     * @return model identifier
     */
    public String model() {
        return model;
    }

    /**
     * Returns the immutable list of conversation messages.
     *
     * @return conversation messages
     */
    public List<Message> messages() {
        return messages;
    }

    /**
     * Returns the max token limit, or {@code null} if unset.
     *
     * @return max tokens
     */
    public Integer maxTokens() {
        return maxTokens;
    }

    /**
     * Returns the max completion token limit, or {@code null} if unset.
     *
     * @return max completion tokens
     */
    public Integer maxCompletionTokens() {
        return maxCompletionTokens;
    }

    /**
     * Returns the sampling temperature, or {@code null} if unset.
     *
     * @return temperature
     */
    public Double temperature() {
        return temperature;
    }

    /**
     * Returns nucleus sampling {@code top_p}, or {@code null} if unset.
     *
     * @return top_p
     */
    public Double topP() {
        return topP;
    }

    /**
     * Returns stop sequences, never {@code null}.
     *
     * @return stop sequences
     */
    public List<String> stop() {
        return stop;
    }

    /**
     * Returns tools offered to the model, never {@code null}.
     *
     * @return tools list
     */
    public List<Tool> tools() {
        return tools;
    }

    /**
     * Returns the {@code tool_choice} value (String or Map), or {@code null} if unset.
     *
     * @return tool choice
     */
    public Object toolChoice() {
        return toolChoice;
    }

    /**
     * Returns whether parallel tool calls are enabled, or {@code null} if unset.
     *
     * @return parallel tool calls flag
     */
    public Boolean parallelToolCalls() {
        return parallelToolCalls;
    }

    /**
     * Returns structured response format settings, or {@code null} if unset.
     *
     * @return response format
     */
    public ResponseFormat responseFormat() {
        return responseFormat;
    }

    /**
     * Returns the reasoning effort hint, or {@code null} if unset.
     *
     * @return reasoning effort
     */
    public String reasoningEffort() {
        return reasoningEffort;
    }

    /**
     * Returns the deterministic sampling seed, or {@code null} if unset.
     *
     * @return seed
     */
    public Integer seed() {
        return seed;
    }

    /**
     * Returns the end-user identifier forwarded for router cache isolation, or {@code null}.
     *
     * @return user identifier
     */
    public String user() {
        return user;
    }

    /**
     * Returns SSE stream options, or {@code null} if unset.
     *
     * @return stream options
     */
    public StreamOptions streamOptions() {
        return streamOptions;
    }

    Map<String, Object> toJson(boolean stream) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("model", (model == null || model.isBlank()) ? NodecodeModels.CYBER_V1 : model);
        List<Map<String, Object>> msgList = new ArrayList<>(messages.size());
        for (Message msg : messages) {
            msgList.add(msg.toJson());
        }
        m.put("messages", msgList);
        if (maxTokens != null) {
            m.put("max_tokens", maxTokens);
        }
        if (maxCompletionTokens != null) {
            m.put("max_completion_tokens", maxCompletionTokens);
        }
        if (temperature != null) {
            m.put("temperature", temperature);
        }
        if (topP != null) {
            m.put("top_p", topP);
        }
        if (!stop.isEmpty()) {
            m.put("stop", stop);
        }
        if (!tools.isEmpty()) {
            List<Map<String, Object>> toolList = new ArrayList<>(tools.size());
            for (Tool t : tools) {
                toolList.add(t.toJson());
            }
            m.put("tools", toolList);
        }
        if (toolChoice != null) {
            m.put("tool_choice", toolChoice);
        }
        if (parallelToolCalls != null) {
            m.put("parallel_tool_calls", parallelToolCalls);
        }
        if (responseFormat != null) {
            m.put("response_format", responseFormat.toJson());
        }
        if (reasoningEffort != null && !reasoningEffort.isEmpty()) {
            m.put("reasoning_effort", reasoningEffort);
        }
        if (seed != null) {
            m.put("seed", seed);
        }
        if (user != null && !user.isEmpty()) {
            m.put("user", user);
        }
        if (stream) {
            m.put("stream", true);
            if (streamOptions != null) {
                m.put("stream_options", streamOptions.toJson());
            }
        }
        return m;
    }

    /**
     * Structured output format configuration.
     *
     * @param type format type (e.g. {@code "json_object"} or {@code "json_schema"})
     * @param jsonSchema optional JSON Schema object map when {@code type} is {@code "json_schema"}
     */
    public record ResponseFormat(String type, Map<String, Object> jsonSchema) {
        /** Compact constructor enforcing non-null type. */
        public ResponseFormat {
            Objects.requireNonNull(type, "type must not be null");
        }

        /**
         * Returns a {@code json_object} response format.
         *
         * @return JSON object response format
         */
        public static ResponseFormat jsonObject() {
            return new ResponseFormat("json_object", null);
        }

        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", type);
            if (jsonSchema != null) {
                m.put("json_schema", jsonSchema);
            }
            return m;
        }
    }

    /**
     * Options for streaming completions.
     *
     * @param includeUsage when {@code true}, requests a final chunk carrying token usage counts
     */
    public record StreamOptions(boolean includeUsage) {
        Map<String, Object> toJson() {
            return Collections.singletonMap("include_usage", includeUsage);
        }
    }

    /** Mutable builder for {@link ChatCompletionRequest}. */
    public static final class Builder {
        private String model = NodecodeModels.CYBER_V1;
        private final List<Message> messages = new ArrayList<>();
        private Integer maxTokens;
        private Integer maxCompletionTokens;
        private Double temperature;
        private Double topP;
        private List<String> stop;
        private List<Tool> tools;
        private Object toolChoice;
        private Boolean parallelToolCalls;
        private ResponseFormat responseFormat;
        private String reasoningEffort;
        private Integer seed;
        private String user;
        private StreamOptions streamOptions;

        private Builder() {
        }

        /**
         * Sets the target model ID (defaults to {@link NodecodeModels#CYBER_V1}).
         *
         * @param model model identifier
         * @return this builder
         */
        public Builder model(String model) {
            this.model = model;
            return this;
        }

        /**
         * Replaces the conversation message list.
         *
         * @param messages list of messages
         * @return this builder
         */
        public Builder messages(List<Message> messages) {
            this.messages.clear();
            if (messages != null) {
                this.messages.addAll(messages);
            }
            return this;
        }

        /**
         * Appends one message to the conversation.
         *
         * @param message message to add
         * @return this builder
         */
        public Builder addMessage(Message message) {
            this.messages.add(Objects.requireNonNull(message, "message must not be null"));
            return this;
        }

        /**
         * Appends a system message.
         *
         * @param content system prompt text
         * @return this builder
         */
        public Builder addSystemMessage(String content) {
            return addMessage(Message.system(content));
        }

        /**
         * Appends a user message.
         *
         * @param content user prompt text
         * @return this builder
         */
        public Builder addUserMessage(String content) {
            return addMessage(Message.user(content));
        }

        /**
         * Sets {@code max_tokens}.
         *
         * @param maxTokens positive token budget
         * @return this builder
         */
        public Builder maxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
            return this;
        }

        /**
         * Sets {@code max_completion_tokens}.
         *
         * @param maxCompletionTokens positive completion token budget
         * @return this builder
         */
        public Builder maxCompletionTokens(int maxCompletionTokens) {
            this.maxCompletionTokens = maxCompletionTokens;
            return this;
        }

        /**
         * Sets sampling temperature.
         *
         * @param temperature sampling temperature
         * @return this builder
         */
        public Builder temperature(double temperature) {
            this.temperature = temperature;
            return this;
        }

        /**
         * Sets nucleus sampling {@code top_p}.
         *
         * @param topP top-p value
         * @return this builder
         */
        public Builder topP(double topP) {
            this.topP = topP;
            return this;
        }

        /**
         * Sets stop sequences.
         *
         * @param stop list of stop strings
         * @return this builder
         */
        public Builder stop(List<String> stop) {
            this.stop = stop;
            return this;
        }

        /**
         * Sets callable tools.
         *
         * @param tools list of tool definitions
         * @return this builder
         */
        public Builder tools(List<Tool> tools) {
            this.tools = tools;
            return this;
        }

        /**
         * Sets {@code tool_choice} as a string ({@code "auto"}, {@code "none"}, {@code "required"})
         * or a JSON object map.
         *
         * @param toolChoice tool choice directive
         * @return this builder
         */
        public Builder toolChoice(Object toolChoice) {
            this.toolChoice = toolChoice;
            return this;
        }

        /**
         * Sets {@code parallel_tool_calls}.
         *
         * @param parallelToolCalls whether parallel tool calls are allowed
         * @return this builder
         */
        public Builder parallelToolCalls(boolean parallelToolCalls) {
            this.parallelToolCalls = parallelToolCalls;
            return this;
        }

        /**
         * Sets structured {@code response_format}.
         *
         * @param responseFormat response format
         * @return this builder
         */
        public Builder responseFormat(ResponseFormat responseFormat) {
            this.responseFormat = responseFormat;
            return this;
        }

        /**
         * Sets {@code reasoning_effort}.
         *
         * @param reasoningEffort effort string (e.g. {@code "low"}, {@code "medium"}, {@code "high"})
         * @return this builder
         */
        public Builder reasoningEffort(String reasoningEffort) {
            this.reasoningEffort = reasoningEffort;
            return this;
        }

        /**
         * Sets deterministic sampling seed.
         *
         * @param seed integer seed
         * @return this builder
         */
        public Builder seed(int seed) {
            this.seed = seed;
            return this;
        }

        /**
         * Sets end-user identifier for per-user prefix cache isolation on router keys.
         *
         * @param user end-user identifier
         * @return this builder
         */
        public Builder user(String user) {
            this.user = user;
            return this;
        }

        /**
         * Sets streaming options.
         *
         * @param streamOptions stream options
         * @return this builder
         */
        public Builder streamOptions(StreamOptions streamOptions) {
            this.streamOptions = streamOptions;
            return this;
        }

        /**
         * Builds the immutable {@link ChatCompletionRequest}.
         *
         * @return built request
         */
        public ChatCompletionRequest build() {
            if (messages.isEmpty()) {
                throw new IllegalArgumentException("messages must not be empty");
            }
            return new ChatCompletionRequest(this);
        }
    }
}
