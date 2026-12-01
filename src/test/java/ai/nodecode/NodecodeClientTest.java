package ai.nodecode;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class NodecodeClientTest {

    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static void sendJson(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Test
    void chatCompletionDefaultsToCyberV1AndParsesReasoningAndTools() {
        AtomicReference<String> authHeader = new AtomicReference<>();
        AtomicReference<String> reqBody = new AtomicReference<>();

        server.createContext("/v1/chat/completions", ex -> {
            authHeader.set(ex.getRequestHeaders().getFirst("Authorization"));
            reqBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            sendJson(ex, 200, """
                    {
                      "id": "chatcmpl-123",
                      "object": "chat.completion",
                      "created": 1764560000,
                      "model": "nodecode-cyber-v1",
                      "choices": [
                        {
                          "index": 0,
                          "message": {
                            "role": "assistant",
                            "reasoning": "Check SSH banner first, then probe HTTP.",
                            "content": "1. Banner-grab 22/tcp.\\n2. Inspect 8080/tcp.",
                            "tool_calls": [
                              {
                                "id": "call_1",
                                "type": "function",
                                "function": {
                                  "name": "probe_port",
                                  "arguments": "{\\"port\\":8080}"
                                }
                              }
                            ]
                          },
                          "finish_reason": "tool_calls"
                        }
                      ],
                      "usage": {
                        "prompt_tokens": 120,
                        "completion_tokens": 64,
                        "total_tokens": 184,
                        "prompt_tokens_details": { "cached_tokens": 96 },
                        "completion_tokens_details": { "reasoning_tokens": 40 }
                      }
                    }
                    """);
        });

        NodecodeClient client = NodecodeClient.builder()
                .apiKey("sk-nc-test")
                .baseUrl(baseUrl)
                .build();

        Tool probe = Tool.function(
                "probe_port",
                "Inspect a TCP port",
                Map.of("type", "object", "properties", Map.of("port", Map.of("type", "integer")))
        );

        ChatCompletionResponse resp = client.chatCompletion(
                ChatCompletionRequest.builder()
                        .model("")
                        .addUserMessage("22/tcp and 8080/tcp are open.")
                        .tools(List.of(probe))
                        .maxTokens(512)
                        .build()
        );

        assertEquals("Bearer sk-nc-test", authHeader.get());
        Map<String, Object> sent = Json.asObject(Json.parse(reqBody.get()));
        assertEquals(NodecodeModels.CYBER_V1, sent.get("model"));
        assertEquals(512L, sent.get("max_tokens"));
        assertNull(sent.get("stream"));

        assertEquals("chatcmpl-123", resp.id());
        assertEquals("Check SSH banner first, then probe HTTP.", resp.firstReasoning());
        assertEquals("1. Banner-grab 22/tcp.\n2. Inspect 8080/tcp.", resp.firstContent());
        assertEquals(1, resp.firstMessage().toolCalls().size());
        assertEquals("probe_port", resp.firstMessage().toolCalls().get(0).function().name());
        assertEquals("{\"port\":8080}", resp.firstMessage().toolCalls().get(0).function().arguments());
        assertEquals(96, resp.usage().cachedTokens());
        assertEquals(40, resp.usage().reasoningTokens());
    }

    @Test
    void reasoningTextFallsBackToReasoningContent() {
        Message msg = new Message(Message.ROLE_ASSISTANT, "Answer", null, "Alt reasoning", null, null, List.of());
        assertEquals("Alt reasoning", msg.reasoningText());
        ChatCompletionChunk.Delta delta = new ChatCompletionChunk.Delta(null, null, "", "Delta reasoning", List.of());
        assertEquals("Delta reasoning", delta.reasoningText());
    }

    @Test
    void chatCompletionStreamParsesSseChunksAndUsage() {
        AtomicReference<String> reqBody = new AtomicReference<>();

        server.createContext("/v1/chat/completions", ex -> {
            reqBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String sse = ": keepalive\n\n"
                    + "data: {\"id\":\"c1\",\"object\":\"chat.completion.chunk\",\"created\":1,\"model\":\"nodecode-cyber-v1\",\"choices\":[{\"index\":0,\"delta\":{\"role\":\"assistant\",\"reasoning\":\"Think \"}}]}\n\n"
                    + "data: {\"id\":\"c1\",\"object\":\"chat.completion.chunk\",\"created\":1,\"model\":\"nodecode-cyber-v1\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"Hello \"}}]}\n\n"
                    + "data: {\"id\":\"c1\",\"object\":\"chat.completion.chunk\",\"created\":1,\"model\":\"nodecode-cyber-v1\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"world\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":10,\"completion_tokens\":5,\"total_tokens\":15}}\n\n"
                    + "data: [DONE]\n\n";
            byte[] bytes = sse.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/event-stream");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        });

        NodecodeClient client = NodecodeClient.builder()
                .apiKey("sk-nc-test")
                .baseUrl(baseUrl)
                .build();

        StringBuilder reasoning = new StringBuilder();
        StringBuilder content = new StringBuilder();
        int totalTokens = 0;

        try (ChatCompletionStream stream = client.chatCompletionStream(
                ChatCompletionRequest.builder()
                        .addUserMessage("hi")
                        .streamOptions(new ChatCompletionRequest.StreamOptions(true))
                        .build()
        )) {
            for (ChatCompletionChunk chunk : stream) {
                if (!chunk.choices().isEmpty()) {
                    ChatCompletionChunk.Delta d = chunk.choices().get(0).delta();
                    if (d.reasoningText() != null) {
                        reasoning.append(d.reasoningText());
                    }
                    if (d.content() != null) {
                        content.append(d.content());
                    }
                }
                if (chunk.usage() != null) {
                    totalTokens = chunk.usage().totalTokens();
                }
            }
        }

        Map<String, Object> sent = Json.asObject(Json.parse(reqBody.get()));
        assertEquals(Boolean.TRUE, sent.get("stream"));
        assertEquals("Think ", reasoning.toString());
        assertEquals("Hello world", content.toString());
        assertEquals(15, totalTokens);
    }

    @Test
    void listModelsAndGetModelWorkWithoutApiKey() {
        AtomicReference<String> authSeen = new AtomicReference<>("unset");

        server.createContext("/v1/models", ex -> {
            authSeen.set(ex.getRequestHeaders().getFirst("Authorization"));
            String path = ex.getRequestURI().getPath();
            if (path.endsWith("/nodecode-cyber-v1")) {
                sendJson(ex, 200, """
                        {
                          "id": "nodecode-cyber-v1",
                          "object": "model",
                          "created": 0,
                          "owned_by": "nodecode",
                          "name": "Cyber v1 (security model)",
                          "kind": "chat",
                          "context_length": 1048576,
                          "max_output_tokens": 131072,
                          "pricing": {
                            "input_per_million": 0.33,
                            "cached_input_per_million": 0.009,
                            "output_per_million": 1.32,
                            "currency": "usd",
                            "long_context": {
                              "over_tokens": 262144,
                              "cached_input_times": 4
                            }
                          }
                        }
                        """);
            } else {
                sendJson(ex, 200, """
                        {
                          "object": "list",
                          "data": [
                            {"id": "nodecode-cyber-v1", "object": "model", "created": 0, "owned_by": "nodecode", "context_length": 1048576}
                          ],
                          "onboarding": {
                            "openapi_url": "https://nodecode.ai/openapi.json",
                            "skill_url": "https://nodecode.ai/skill.md"
                          }
                        }
                        """);
            }
        });

        NodecodeClient client = NodecodeClient.builder()
                .apiKey("")
                .baseUrl(baseUrl)
                .build();

        ModelInfo.ModelList list = client.listModels();
        assertNull(authSeen.get());
        assertEquals(1, list.data().size());
        assertEquals("https://nodecode.ai/openapi.json", list.onboarding().openapiUrl());

        ModelInfo cyber = client.getModel(NodecodeModels.CYBER_V1);
        assertEquals(1048576, cyber.contextLength());
        assertEquals(0.009, cyber.pricing().cachedInputPerMillion(), 1e-9);
        assertEquals(262144, cyber.pricing().longContext().overTokens());
        assertEquals(4.0, cyber.pricing().longContext().cachedInputTimes(), 1e-9);
    }

    @Test
    void usageParsesBalancesAndConcurrency() {
        server.createContext("/v1/usage", ex -> sendJson(ex, 200, """
                {
                  "object": "usage",
                  "plan": {
                    "name": "pro",
                    "label": "Pro",
                    "requests": 1000,
                    "carried": 200,
                    "used": 12.5,
                    "left": 1187.5,
                    "resets_at": "2026-12-08T00:00:00Z",
                    "ends_at": null,
                    "threads": 8,
                    "running": 2
                  },
                  "balance": [
                    {"currency": "usd", "micros": 12500000}
                  ],
                  "pays": "prepaid",
                  "house": {"threads": 16, "running": 1}
                }
                """));

        NodecodeClient client = NodecodeClient.builder().apiKey("sk-nc-test").baseUrl(baseUrl).build();
        AccountUsage u = client.usage();
        assertEquals("pro", u.plan().name());
        assertEquals(8, u.plan().threads());
        assertEquals(12.5, u.balance().get(0).amount(), 1e-9);
        assertEquals(16, u.house().threads());
    }

    @Test
    void generateImageDecodesB64Bytes() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        String b64 = Base64.getEncoder().encodeToString(pngHeader);

        server.createContext("/v1/images/generations", ex -> sendJson(ex, 200,
                "{\"created\":1764560000,\"data\":[{\"b64_json\":\"" + b64 + "\",\"revised_prompt\":\"axolotl\"}]}"));

        NodecodeClient client = NodecodeClient.builder().apiKey("sk-nc-test").baseUrl(baseUrl).build();
        ImageGeneration.Response resp = client.generateImage(
                ImageGeneration.Request.builder("yellow axolotl").size("1024x1024").build()
        );

        assertEquals(1, resp.data().size());
        assertArrayEquals(pngHeader, resp.data().get(0).decodeBytes());
        assertEquals("axolotl", resp.data().get(0).revisedPrompt());
    }

    @Test
    void error402ParsesRefillMetadataAndHelpers() {
        server.createContext("/v1/chat/completions", ex -> {
            ex.getResponseHeaders().set("X-Request-Id", "req-hdr-1");
            sendJson(ex, 402, """
                    {
                      "error": {
                        "message": "Balance exhausted",
                        "type": "billing_error",
                        "code": "insufficient_balance",
                        "request_id": "req-body-9",
                        "refill": {
                          "url": "https://nodecode.ai/api/v1/agent/topups/crypto",
                          "method": "POST",
                          "auth": "Bearer",
                          "min_usd": 5.0
                        }
                      }
                    }
                    """);
        });

        NodecodeClient client = NodecodeClient.builder().apiKey("sk-nc-empty").baseUrl(baseUrl).build();
        NodecodeException ex = assertThrows(NodecodeException.class, () ->
                client.chatCompletion(ChatCompletionRequest.builder().addUserMessage("ping").build()));

        assertTrue(ex.isInsufficientBalance());
        assertFalse(ex.isRateLimited());
        assertFalse(ex.isUnauthorized());
        assertEquals(402, ex.statusCode());
        assertEquals("req-body-9", ex.requestId());
        assertNotNull(ex.refill());
        assertEquals("https://nodecode.ai/api/v1/agent/topups/crypto", ex.refill().url());
        assertEquals(5.0, ex.refill().minUsd(), 1e-9);
    }

    @Test
    void error429And401HelpersWorkOnStreamAndJson() {
        server.createContext("/v1/chat/completions", ex -> sendJson(ex, 429, "{\"error\":\"rate_limited\",\"message\":\"Too many threads\"}"));
        server.createContext("/v1/usage", ex -> sendJson(ex, 401, "{\"error\":{\"code\":\"invalid_api_key\",\"message\":\"Unauthorized\"}}"));

        NodecodeClient client = NodecodeClient.builder().apiKey("sk-nc-bad").baseUrl(baseUrl).build();

        NodecodeException rateErr = assertThrows(NodecodeException.class, () ->
                client.chatCompletionStream(ChatCompletionRequest.builder().addUserMessage("ping").build()));
        assertTrue(rateErr.isRateLimited());
        assertEquals("rate_limited", rateErr.code());

        NodecodeException authErr = assertThrows(NodecodeException.class, client::usage);
        assertTrue(authErr.isUnauthorized());
        assertEquals("invalid_api_key", authErr.code());
    }
}
