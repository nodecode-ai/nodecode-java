package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Non-streaming response from {@code POST /v1/chat/completions}.
 *
 * @param id completion identifier
 * @param object object type (typically {@code "chat.completion"})
 * @param created unix timestamp in seconds
 * @param model served model identifier
 * @param systemFingerprint backend system fingerprint, may be {@code null}
 * @param choices candidate completions, never {@code null}
 * @param usage token counts including cached input and reasoning tokens, may be {@code null}
 */
public record ChatCompletionResponse(
        String id,
        String object,
        long created,
        String model,
        String systemFingerprint,
        List<Choice> choices,
        TokenUsage usage
) {
    /** Compact constructor enforcing unmodifiable choices list. */
    public ChatCompletionResponse {
        choices = choices == null ? List.of() : List.copyOf(choices);
    }

    /**
     * Returns the first choice's {@link Message}, or {@code null} if {@link #choices()} is empty.
     *
     * @return first message, or {@code null}
     */
    public Message firstMessage() {
        return choices.isEmpty() ? null : choices.get(0).message();
    }

    /**
     * Returns the text content of the first choice, or {@code null} if absent.
     *
     * @return first choice content, or {@code null}
     */
    public String firstContent() {
        Message m = firstMessage();
        return m == null ? null : m.content();
    }

    /**
     * Returns the reasoning trace of the first choice (checking {@code reasoning}
     * then {@code reasoning_content}), or {@code null} if absent.
     *
     * @return first choice reasoning text, or {@code null}
     */
    public String firstReasoning() {
        Message m = firstMessage();
        return m == null ? null : m.reasoningText();
    }

    static ChatCompletionResponse fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        List<Choice> choices = new ArrayList<>();
        for (Object item : Json.arr(map, "choices")) {
            Choice c = Choice.fromJson(Json.asObject(item));
            if (c != null) {
                choices.add(c);
            }
        }
        return new ChatCompletionResponse(
                Json.str(map, "id"),
                Json.str(map, "object"),
                Json.longOrZero(map, "created"),
                Json.str(map, "model"),
                Json.str(map, "system_fingerprint"),
                Collections.unmodifiableList(choices),
                TokenUsage.fromJson(Json.obj(map, "usage"))
        );
    }

    /**
     * One candidate completion choice returned by the model.
     *
     * @param index choice index
     * @param message assistant message
     * @param finishReason stop reason (e.g. {@code "stop"}, {@code "length"}, {@code "tool_calls"})
     */
    public record Choice(int index, Message message, String finishReason) {
        static Choice fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new Choice(
                    Json.intOrZero(map, "index"),
                    Message.fromJson(Json.obj(map, "message")),
                    Json.str(map, "finish_reason")
            );
        }
    }

    /**
     * Prompt, cached input, reasoning, and completion token usage counts.
     * See <a href="https://nodecode.ai/docs/pricing">Nodecode pricing</a> for
     * cached input and long-context rates.
     *
     * @param promptTokens total input tokens
     * @param completionTokens total output tokens (including reasoning tokens)
     * @param totalTokens sum of prompt and completion tokens
     * @param promptTokensDetails breakdown including prefix cache hits, may be {@code null}
     * @param completionTokensDetails breakdown including reasoning tokens, may be {@code null}
     */
    public record TokenUsage(
            int promptTokens,
            int completionTokens,
            int totalTokens,
            PromptTokensDetails promptTokensDetails,
            CompletionTokensDetails completionTokensDetails
    ) {
        /**
         * Returns cached prompt token count, or {@code 0} when unavailable.
         *
         * @return cached prompt tokens
         */
        public int cachedTokens() {
            return promptTokensDetails != null ? promptTokensDetails.cachedTokens() : 0;
        }

        /**
         * Returns reasoning token count, or {@code 0} when unavailable.
         *
         * @return reasoning tokens
         */
        public int reasoningTokens() {
            return completionTokensDetails != null ? completionTokensDetails.reasoningTokens() : 0;
        }

        static TokenUsage fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new TokenUsage(
                    Json.intOrZero(map, "prompt_tokens"),
                    Json.intOrZero(map, "completion_tokens"),
                    Json.intOrZero(map, "total_tokens"),
                    PromptTokensDetails.fromJson(Json.obj(map, "prompt_tokens_details")),
                    CompletionTokensDetails.fromJson(Json.obj(map, "completion_tokens_details"))
            );
        }
    }

    /**
     * Prompt token breakdown including prefix cache hits.
     *
     * @param cachedTokens number of input tokens served from KV prefix cache
     */
    public record PromptTokensDetails(int cachedTokens) {
        static PromptTokensDetails fromJson(Map<String, Object> map) {
            return map == null ? null : new PromptTokensDetails(Json.intOrZero(map, "cached_tokens"));
        }
    }

    /**
     * Completion token breakdown including reasoning tokens.
     *
     * @param reasoningTokens number of tokens spent in reasoning
     */
    public record CompletionTokensDetails(int reasoningTokens) {
        static CompletionTokensDetails fromJson(Map<String, Object> map) {
            return map == null ? null : new CompletionTokensDetails(Json.intOrZero(map, "reasoning_tokens"));
        }
    }
}
