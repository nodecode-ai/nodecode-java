package ai.nodecode;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tool definition offered to the model during a chat completion call.
 *
 * @param type tool type, typically {@code "function"}
 * @param function callable function definition
 */
public record Tool(String type, ToolFunction function) {

    /** Compact constructor validating required fields. */
    public Tool {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(function, "function must not be null");
    }

    /**
     * Creates a function tool definition.
     *
     * @param name function name
     * @param description human-readable description of what the function does
     * @param parameters JSON Schema object (as a nested {@code Map<String, Object>})
     * @return new function tool
     */
    public static Tool function(String name, String description, Map<String, Object> parameters) {
        return new Tool("function", new ToolFunction(name, description, parameters, null));
    }

    Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("function", function.toJson());
        return m;
    }

    /**
     * Callable function metadata inside a {@link Tool}.
     *
     * @param name function identifier
     * @param description description shown to the model
     * @param parameters JSON Schema map describing function arguments, may be {@code null}
     * @param strict optional strict JSON Schema enforcement flag, may be {@code null}
     */
    public record ToolFunction(
            String name,
            String description,
            Map<String, Object> parameters,
            Boolean strict
    ) {
        /** Compact constructor validating required name. */
        public ToolFunction {
            Objects.requireNonNull(name, "name must not be null");
        }

        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", name);
            if (description != null && !description.isEmpty()) {
                m.put("description", description);
            }
            if (parameters != null) {
                m.put("parameters", parameters);
            }
            if (strict != null) {
                m.put("strict", strict);
            }
            return m;
        }
    }

    /**
     * Tool invocation requested by the assistant in a completion message or delta.
     *
     * @param index stream chunk index for incremental tool calls, may be {@code null}
     * @param id unique call ID to echo back in a {@code tool} message, may be {@code null}
     * @param type tool call type (typically {@code "function"}), may be {@code null}
     * @param function function name and JSON-encoded arguments
     */
    public record ToolCall(
            Integer index,
            String id,
            String type,
            ToolCallFunction function
    ) {
        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            if (index != null) {
                m.put("index", index);
            }
            if (id != null && !id.isEmpty()) {
                m.put("id", id);
            }
            if (type != null && !type.isEmpty()) {
                m.put("type", type);
            }
            if (function != null) {
                m.put("function", function.toJson());
            }
            return m;
        }

        static ToolCall fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new ToolCall(
                    Json.intVal(map, "index"),
                    Json.str(map, "id"),
                    Json.str(map, "type"),
                    ToolCallFunction.fromJson(Json.obj(map, "function"))
            );
        }
    }

    /**
     * Function name and serialized JSON arguments inside a {@link ToolCall}.
     *
     * @param name invoked function name, may be {@code null}
     * @param arguments JSON-encoded argument string (or partial chunk during streaming), may be {@code null}
     */
    public record ToolCallFunction(String name, String arguments) {
        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            if (name != null) {
                m.put("name", name);
            }
            if (arguments != null) {
                m.put("arguments", arguments);
            }
            return m;
        }

        static ToolCallFunction fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new ToolCallFunction(
                    Json.str(map, "name"),
                    Json.str(map, "arguments")
            );
        }
    }
}
