package ai.nodecode;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Request and response types for {@code POST /v1/images/generations}
 * ({@link NodecodeModels#IMAGE_V1}).
 *
 * <p>See <a href="https://nodecode.ai/docs/models">Nodecode models</a> for Image v1 details.</p>
 */
public final class ImageGeneration {

    private ImageGeneration() {
    }

    /**
     * Request payload for {@link NodecodeClient#generateImage(Request)}.
     *
     * <p>Defaults {@code model} to {@link NodecodeModels#IMAGE_V1} and
     * {@code responseFormat} to {@code "b64_json"}.</p>
     */
    public static final class Request {
        private final String model;
        private final String prompt;
        private final String size;
        private final Integer n;
        private final String responseFormat;
        private final Integer seed;

        private Request(Builder b) {
            this.model = b.model;
            this.prompt = b.prompt;
            this.size = b.size;
            this.n = b.n;
            this.responseFormat = b.responseFormat;
            this.seed = b.seed;
        }

        /**
         * Returns a new builder for an image generation request.
         *
         * @param prompt text prompt describing the desired image
         * @return new builder
         */
        public static Builder builder(String prompt) {
            return new Builder(prompt);
        }

        /**
         * Returns the model ID (defaults to {@link NodecodeModels#IMAGE_V1}).
         *
         * @return model identifier
         */
        public String model() {
            return model;
        }

        /**
         * Returns the image prompt.
         *
         * @return prompt string
         */
        public String prompt() {
            return prompt;
        }

        /**
         * Returns the requested dimensions (for example {@code "1024x1024"}), or {@code null}.
         *
         * @return image size
         */
        public String size() {
            return size;
        }

        /**
         * Returns the number of images requested, or {@code null}.
         *
         * @return image count
         */
        public Integer n() {
            return n;
        }

        /**
         * Returns the response format (defaults to {@code "b64_json"}).
         *
         * @return response format
         */
        public String responseFormat() {
            return responseFormat;
        }

        /**
         * Returns the optional generation seed, or {@code null}.
         *
         * @return seed
         */
        public Integer seed() {
            return seed;
        }

        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("model", (model == null || model.isBlank()) ? NodecodeModels.IMAGE_V1 : model);
            m.put("prompt", prompt);
            if (size != null && !size.isEmpty()) {
                m.put("size", size);
            }
            if (n != null && n > 0) {
                m.put("n", n);
            }
            m.put("response_format", (responseFormat == null || responseFormat.isBlank()) ? "b64_json" : responseFormat);
            if (seed != null) {
                m.put("seed", seed);
            }
            return m;
        }

        /** Mutable builder for {@link ImageGeneration.Request}. */
        public static final class Builder {
            private String model = NodecodeModels.IMAGE_V1;
            private final String prompt;
            private String size;
            private Integer n;
            private String responseFormat = "b64_json";
            private Integer seed;

            private Builder(String prompt) {
                this.prompt = Objects.requireNonNull(prompt, "prompt must not be null");
            }

            /**
             * Sets the image model ID.
             *
             * @param model model identifier
             * @return this builder
             */
            public Builder model(String model) {
                this.model = model;
                return this;
            }

            /**
             * Sets the output image dimensions (e.g. {@code "1024x1024"}).
             *
             * @param size dimension string
             * @return this builder
             */
            public Builder size(String size) {
                this.size = size;
                return this;
            }

            /**
             * Sets the number of images to generate.
             *
             * @param n count
             * @return this builder
             */
            public Builder n(int n) {
                this.n = n;
                return this;
            }

            /**
             * Sets the response format ({@code "b64_json"} or {@code "url"}).
             *
             * @param responseFormat response format
             * @return this builder
             */
            public Builder responseFormat(String responseFormat) {
                this.responseFormat = responseFormat;
                return this;
            }

            /**
             * Sets a deterministic seed.
             *
             * @param seed integer seed
             * @return this builder
             */
            public Builder seed(int seed) {
                this.seed = seed;
                return this;
            }

            /**
             * Builds the immutable {@link ImageGeneration.Request}.
             *
             * @return built request
             */
            public Request build() {
                if (prompt.isBlank()) {
                    throw new IllegalArgumentException("prompt must not be blank");
                }
                return new Request(this);
            }
        }
    }

    /**
     * Response payload from {@code POST /v1/images/generations}.
     *
     * @param created unix timestamp in seconds
     * @param data generated images, never {@code null}
     */
    public record Response(long created, List<GeneratedImage> data) {
        /** Compact constructor enforcing unmodifiable data list. */
        public Response {
            data = data == null ? List.of() : List.copyOf(data);
        }

        static Response fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            List<GeneratedImage> items = new ArrayList<>();
            for (Object item : Json.arr(map, "data")) {
                GeneratedImage img = GeneratedImage.fromJson(Json.asObject(item));
                if (img != null) {
                    items.add(img);
                }
            }
            return new Response(Json.longOrZero(map, "created"), Collections.unmodifiableList(items));
        }
    }

    /**
     * Single generated image entry.
     *
     * @param b64Json base64-encoded image bytes, may be {@code null}
     * @param url remote image URL, may be {@code null}
     * @param revisedPrompt revised prompt returned by the server, may be {@code null}
     */
    public record GeneratedImage(String b64Json, String url, String revisedPrompt) {

        /**
         * Base64-decodes {@link #b64Json()} into raw image bytes.
         *
         * @return decoded image bytes
         * @throws IllegalStateException if {@code b64Json} is absent or blank
         * @throws IllegalArgumentException if {@code b64Json} is not valid base64
         */
        public byte[] decodeBytes() {
            if (b64Json == null || b64Json.isEmpty()) {
                throw new IllegalStateException("nodecode: image has empty b64_json");
            }
            return Base64.getDecoder().decode(b64Json);
        }

        static GeneratedImage fromJson(Map<String, Object> map) {
            if (map == null) {
                return null;
            }
            return new GeneratedImage(
                    Json.str(map, "b64_json"),
                    Json.str(map, "url"),
                    Json.str(map, "revised_prompt")
            );
        }
    }
}
