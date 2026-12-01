package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Single Server-Sent Event payload from {@link NodecodeClient#chatCompletionStream}.
 *
 * @param id completion identifier
 * @param object object type (typically {@code "chat.completion.chunk"})
 * @param created unix timestamp in seconds
 * @param model served model identifier
 * @param systemFingerprint backend system fingerprint, may be {@code null}
 * @param choices incremental choice deltas, never {@code null}
 * @param usage final token usage summary when {@code stream_options.include_usage} is enabled, may be {@code null}
 */
public record ChatCompletionChunk(
        String id,
        String object,
        long created,
        String model,
        String systemFingerprint,
        List<ChunkChoice> choices,
        ChatCompletionResponse.TokenUsage usage
) {
    /** Compact constructor enforcing unmodifiable choices list. */
    public ChatCompletionChunk {
        choices = choices == null ? List.of() : List.copyOf(choices);
    }

    static ChatCompletionChunk fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        List<ChunkChoice> choices = new ArrayList<>();
        for (Object item : Json.arr(map, "choices")) {
            ChunkChoice c = ChunkChoice.fromJson(Json.asObject(item));
            if (c != null) {
                choices.add(c);
            }
        }
        return new ChatCompletionChunk(
                Json.str(map, "id"),
                Json.str(map, "object"),
                Json.longOrZero(map, "created"),
                Json.str(map, "model"),
                Json.str(map, "system_fingerprint"),
                Collections.unmodifiableList(choices),
                ChatCompletionResponse.TokenUsage.fromJson(Json.obj(map, "usage"))
        );
    }

    /**
     * One streamed candidate choice delta.
     *
     * @param index choice index
     * @param delta incremental token/tool delta
     * @param finishReason stop reason on the final chunk for this choice, may be {@code null}
     */
    public record ChunkChoice(int index, Delta delta, String finishReason) {
        static ChunkChoice fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new ChunkChoice(
                    Json.intOrZero(map, "index"),
                    Delta.fromJson(Json.obj(map, "delta")),
                    Json.str(map, "finish_reason")
            );
        }
    }

    /**
     * Incremental message delta carried inside a {@link ChunkChoice}.
     *
     * @param role role announced on the opening chunk, may be {@code null}
     * @param content incremental answer text, may be {@code null}
     * @param reasoning incremental Cyber v1 reasoning text, may be {@code null}
     * @param reasoningContent incremental reasoning text on compatible gateways, may be {@code null}
     * @param toolCalls incremental tool call deltas, never {@code null}
     */
    public record Delta(
            String role,
            String content,
            String reasoning,
            String reasoningContent,
            List<Tool.ToolCall> toolCalls
    ) {
        /** Compact constructor enforcing unmodifiable toolCalls list. */
        public Delta {
            toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        }

        /**
         * Returns the incremental reasoning text, preferring {@link #reasoning()}
         * and falling back to {@link #reasoningContent()}.
         *
         * @return reasoning delta, or {@code null}
         */
        public String reasoningText() {
            if (reasoning != null && !reasoning.isEmpty()) {
                return reasoning;
            }
            return reasoningContent;
        }

        static Delta fromJson(Map<String, Object> map) {
            if (map == null) {
                return new Delta(null, null, null, null, List.of());
            }
            List<Tool.ToolCall> calls = new ArrayList<>();
            for (Object item : Json.arr(map, "tool_calls")) {
                Tool.ToolCall tc = Tool.ToolCall.fromJson(Json.asObject(item));
                if (tc != null) {
                    calls.add(tc);
                }
            }
            return new Delta(
                    Json.str(map, "role"),
                    Json.str(map, "content"),
                    Json.str(map, "reasoning"),
                    Json.str(map, "reasoning_content"),
                    Collections.unmodifiableList(calls)
            );
        }
    }
}
