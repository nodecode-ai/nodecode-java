package ai.nodecode;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonTest {

    @Test
    void roundTripsPrimitivesObjectsAndArrays() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", NodecodeModels.CYBER_V1);
        payload.put("max_tokens", 1024);
        payload.put("temperature", 0.25);
        payload.put("stream", true);
        payload.put("optional", null);
        payload.put("escaped", "line1\n\"quoted\"\\tab\t\u0007");
        payload.put("unicode", "caf\u00e9 \uD83D\uDE80");
        payload.put("items", List.of(1, -2, 3.5e2, false));

        String raw = Json.stringify(payload);
        Map<String, Object> parsed = Json.asObject(Json.parse(raw));

        assertEquals(NodecodeModels.CYBER_V1, parsed.get("model"));
        assertEquals(1024L, parsed.get("max_tokens"));
        assertEquals(0.25, ((Number) parsed.get("temperature")).doubleValue(), 1e-9);
        assertEquals(Boolean.TRUE, parsed.get("stream"));
        assertNull(parsed.get("optional"));
        assertEquals("line1\n\"quoted\"\\tab\t\u0007", parsed.get("escaped"));
        assertEquals("caf\u00e9 \uD83D\uDE80", parsed.get("unicode"));

        List<Object> items = Json.asArray(parsed.get("items"));
        assertEquals(4, items.size());
        assertEquals(1L, items.get(0));
        assertEquals(-2L, items.get(1));
        assertEquals(350.0, ((Number) items.get(2)).doubleValue(), 1e-9);
        assertEquals(Boolean.FALSE, items.get(3));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(""));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{bad:1}"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[1, 2,]"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":1} trailing"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("1."));
    }
}
