package ai.nodecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Single conversation message in a chat completion request or response.
 *
 * <p>Cyber v1 is a reasoning model: assistant replies carry thinking in
 * {@link #reasoning()} (or {@link #reasoningContent()} on compatible gateways)
 * and the final answer in {@link #content()}. Call {@link #reasoningText()} to
 * read whichever reasoning field is populated. See the
 * <a href="https://nodecode.ai/docs/cyber">Cyber v1 API quickstart</a> for
 * reasoning token budgeting guidance.</p>
 *
 * @param role message role ({@code system}, {@code user}, {@code assistant}, or {@code tool})
 * @param content text content of the message, may be {@code null}
 * @param reasoning Cyber v1 reasoning trace, may be {@code null}
 * @param reasoningContent alternative reasoning field used by OpenAI-compatible gateways, may be {@code null}
 * @param name optional participant or tool name, may be {@code null}
 * @param toolCallId tool call ID when {@code role} is {@code tool}, may be {@code null}
 * @param toolCalls tool calls requested by the assistant, never {@code null}
 */
public record Message(
        String role,
        String content,
        String reasoning,
        String reasoningContent,
        String name,
        String toolCallId,
        List<Tool.ToolCall> toolCalls
) {
    /** Standard system role constant. */
    public static final String ROLE_SYSTEM = "system";
    /** Standard user role constant. */
    public static final String ROLE_USER = "user";
    /** Standard assistant role constant. */
    public static final String ROLE_ASSISTANT = "assistant";
    /** Standard tool role constant. */
    public static final String ROLE_TOOL = "tool";

    /** Compact constructor enforcing non-null role and unmodifiable toolCalls list. */
    public Message {
        Objects.requireNonNull(role, "role must not be null");
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    /**
     * Creates a system message.
     *
     * @param content system prompt text
     * @return new system message
     */
    public static Message system(String content) {
        return new Message(ROLE_SYSTEM, content, null, null, null, null, List.of());
    }

    /**
     * Creates a user message.
     *
     * @param content user prompt text
     * @return new user message
     */
    public static Message user(String content) {
        return new Message(ROLE_USER, content, null, null, null, null, List.of());
    }

    /**
     * Creates an assistant message.
     *
     * @param content assistant reply text
     * @return new assistant message
     */
    public static Message assistant(String content) {
        return new Message(ROLE_ASSISTANT, content, null, null, null, null, List.of());
    }

    /**
     * Creates a tool result message.
     *
     * @param toolCallId ID of the assistant tool call being answered
     * @param content tool execution output
     * @return new tool message
     */
    public static Message tool(String toolCallId, String content) {
        return new Message(ROLE_TOOL, content, null, null, null, toolCallId, List.of());
    }

    /**
     * Returns the reasoning trace, preferring {@link #reasoning()} and falling
     * back to {@link #reasoningContent()}.
     *
     * @return reasoning trace, or {@code null} if neither field is populated
     */
    public String reasoningText() {
        if (reasoning != null && !reasoning.isEmpty()) {
            return reasoning;
        }
        return reasoningContent;
    }

    Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        if (content != null) {
            m.put("content", content);
        }
        if (reasoning != null && !reasoning.isEmpty()) {
            m.put("reasoning", reasoning);
        }
        if (reasoningContent != null && !reasoningContent.isEmpty()) {
            m.put("reasoning_content", reasoningContent);
        }
        if (name != null && !name.isEmpty()) {
            m.put("name", name);
        }
        if (toolCallId != null && !toolCallId.isEmpty()) {
            m.put("tool_call_id", toolCallId);
        }
        if (!toolCalls.isEmpty()) {
            List<Map<String, Object>> calls = new ArrayList<>(toolCalls.size());
            for (Tool.ToolCall tc : toolCalls) {
                calls.add(tc.toJson());
            }
            m.put("tool_calls", calls);
        }
        return m;
    }

    static Message fromJson(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        String role = Json.str(map, "role");
        if (role == null) {
            role = ROLE_ASSISTANT;
        }
        List<Tool.ToolCall> calls = new ArrayList<>();
        for (Object item : Json.arr(map, "tool_calls")) {
            Tool.ToolCall tc = Tool.ToolCall.fromJson(Json.asObject(item));
            if (tc != null) {
                calls.add(tc);
            }
        }
        return new Message(
                role,
                Json.str(map, "content"),
                Json.str(map, "reasoning"),
                Json.str(map, "reasoning_content"),
                Json.str(map, "name"),
                Json.str(map, "tool_call_id"),
                Collections.unmodifiableList(calls)
        );
    }
}
