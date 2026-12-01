/**
 * Zero-dependency Java 17+ and Kotlin client for the
 * <a href="https://nodecode.ai/">Nodecode</a> API, built for
 * <a href="https://nodecode.ai/cyber">Cyber v1</a> ({@code nodecode-cyber-v1}),
 * Decide v1 ({@code nodecode-decide-v1}), and Image v1 ({@code nodecode-image-v1}).
 *
 * <p>Operated by Foresight Labs (EU entity) with zero data retention. Uses only
 * {@link java.net.http.HttpClient} and an internal RFC 8259 JSON codec so it drops
 * cleanly into Spring Boot services, Gradle/Maven builds, Burp Suite extensions,
 * and OWASP ZAP add-ons without transitive dependency conflicts.</p>
 *
 * <h2>Quickstart</h2>
 * <pre>{@code
 * NodecodeClient client = NodecodeClient.create(); // reads NODECODE_API_KEY
 * ChatCompletionResponse resp = client.chatCompletion(
 *     ChatCompletionRequest.builder()
 *         .model(NodecodeModels.CYBER_V1)
 *         .addUserMessage("22/tcp and 8080/tcp are open. What next, in order?")
 *         .maxTokens(600)
 *         .build()
 * );
 * System.out.println(resp.firstContent());
 * }</pre>
 *
 * <h2>Documentation</h2>
 * <ul>
 *   <li><a href="https://nodecode.ai/">Nodecode</a></li>
 *   <li><a href="https://nodecode.ai/cyber">Cyber v1</a></li>
 *   <li><a href="https://nodecode.ai/docs/cyber">Cyber v1 API quickstart</a></li>
 *   <li><a href="https://nodecode.ai/docs/models">Models and providers</a></li>
 *   <li><a href="https://nodecode.ai/docs/pricing">Pricing</a></li>
 * </ul>
 */
package ai.nodecode;
