package ai.nodecode;

import java.util.Map;

/**
 * Unchecked exception thrown when the Nodecode API returns a non-2xx HTTP response
 * or an unexpected transport or serialization error occurs.
 *
 * <p>Inspect {@link #statusCode()}, {@link #code()}, {@link #requestId()}, and
 * {@link #refill()} for structured error handling. See
 * <a href="https://nodecode.ai/docs/pricing">Nodecode pricing</a> for HTTP 402 and
 * HTTP 429 behavior.</p>
 */
public class NodecodeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** HTTP status code returned by the API, or 0 for local transport errors. */
    private final int statusCode;
    /** API error type, if present. */
    private final String type;
    /** Machine-readable API error code, if present. */
    private final String code;
    /** Invalid request parameter name, if present. */
    private final String param;
    /** Server request identifier, if present. */
    private final String requestId;
    /** Programmatic refill metadata returned on HTTP 402 responses, if present. */
    private final RefillInfo refill;
    /** Raw HTTP response body, if present. */
    private final String rawBody;

    /**
     * Creates an API error exception parsed from an HTTP error response.
     *
     * @param statusCode HTTP status code returned by the server
     * @param type error type string, if present
     * @param code machine-readable error code, if present
     * @param message human-readable error message
     * @param param offending request parameter, if present
     * @param requestId server request ID header or body field, if present
     * @param refill programmatic refill metadata on HTTP 402 responses, if present
     * @param rawBody raw response body text
     */
    public NodecodeException(
            int statusCode,
            String type,
            String code,
            String message,
            String param,
            String requestId,
            RefillInfo refill,
            String rawBody
    ) {
        super(formatMessage(statusCode, code, message, rawBody));
        this.statusCode = statusCode;
        this.type = type;
        this.code = code;
        this.param = param;
        this.requestId = requestId;
        this.refill = refill;
        this.rawBody = rawBody;
    }

    /**
     * Creates a transport or client-side exception wrapping an underlying cause.
     *
     * @param message error description
     * @param cause underlying exception
     */
    public NodecodeException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = 0;
        this.type = null;
        this.code = null;
        this.param = null;
        this.requestId = null;
        this.refill = null;
        this.rawBody = null;
    }

    /**
     * Creates a client-side error with no underlying cause.
     *
     * @param message error description
     */
    public NodecodeException(String message) {
        this(message, null);
    }

    /**
     * Returns the HTTP status code, or {@code 0} for local transport failures.
     *
     * @return HTTP status code
     */
    public int statusCode() {
        return statusCode;
    }

    /**
     * Returns the API error type, or {@code null} if absent.
     *
     * @return API error type
     */
    public String type() {
        return type;
    }

    /**
     * Returns the machine-readable error code (for example {@code insufficient_balance}),
     * or {@code null} if absent.
     *
     * @return API error code
     */
    public String code() {
        return code;
    }

    /**
     * Returns the invalid request parameter name, or {@code null} if absent.
     *
     * @return invalid parameter name
     */
    public String param() {
        return param;
    }

    /**
     * Returns the request ID reported by the API, or {@code null} if absent.
     *
     * @return request ID
     */
    public String requestId() {
        return requestId;
    }

    /**
     * Returns programmatic refill metadata included on HTTP 402 responses, or {@code null}.
     *
     * @return refill metadata, or {@code null}
     */
    public RefillInfo refill() {
        return refill;
    }

    /**
     * Returns the raw response body returned by the server, or {@code null}.
     *
     * @return raw response body
     */
    public String rawBody() {
        return rawBody;
    }

    /**
     * Reports whether this error indicates an exhausted balance (HTTP 402 or
     * {@code insufficient_balance} / {@code topup_required}).
     *
     * @return {@code true} if the account needs a top-up
     */
    public boolean isInsufficientBalance() {
        return statusCode == 402
                || "insufficient_balance".equals(code)
                || "topup_required".equals(code);
    }

    /**
     * Reports whether this error is an HTTP 429 rate or concurrency limit response.
     *
     * @return {@code true} if rate-limited
     */
    public boolean isRateLimited() {
        return statusCode == 429;
    }

    /**
     * Reports whether this error is an HTTP 401 authentication failure.
     *
     * @return {@code true} if unauthorized
     */
    public boolean isUnauthorized() {
        return statusCode == 401;
    }

    static NodecodeException fromHttpResponse(int statusCode, String requestIdHeader, String refillUrlHeader, String body) {
        String raw = body == null ? "" : body.trim();
        String type = null;
        String code = null;
        String message = null;
        String param = null;
        String requestId = requestIdHeader;
        RefillInfo refill = null;

        if (!raw.isEmpty() && raw.startsWith("{")) {
            try {
                Map<String, Object> root = Json.asObject(Json.parse(raw));
                if (root != null) {
                    Object errObj = root.get("error");
                    if (errObj instanceof Map<?, ?>) {
                        Map<String, Object> err = Json.asObject(errObj);
                        message = Json.str(err, "message");
                        type = Json.str(err, "type");
                        code = Json.str(err, "code");
                        param = Json.str(err, "param");
                        String bodyReqId = Json.str(err, "request_id");
                        if (bodyReqId != null && !bodyReqId.isEmpty()) {
                            requestId = bodyReqId;
                        }
                        refill = RefillInfo.fromJson(Json.obj(err, "refill"));
                    } else if (errObj instanceof String s) {
                        code = s;
                        message = Json.str(root, "message");
                    } else {
                        message = Json.str(root, "message");
                    }
                }
            } catch (RuntimeException ignored) {
                // Fall back to raw response text below.
            }
        }

        if (refill == null && refillUrlHeader != null && !refillUrlHeader.isEmpty()) {
            refill = new RefillInfo(refillUrlHeader, "POST", null, null, null, null, null, null);
        }

        return new NodecodeException(statusCode, type, code, message, param, requestId, refill, raw);
    }

    private static String formatMessage(int statusCode, String code, String message, String rawBody) {
        StringBuilder sb = new StringBuilder();
        sb.append("nodecode api error (status ").append(statusCode);
        if (code != null && !code.isEmpty()) {
            sb.append(", code ").append(code);
        }
        sb.append(")");
        if (message != null && !message.isEmpty()) {
            sb.append(": ").append(message);
        } else if (rawBody != null && !rawBody.isEmpty()) {
            sb.append(": ").append(rawBody);
        }
        return sb.toString();
    }
}
