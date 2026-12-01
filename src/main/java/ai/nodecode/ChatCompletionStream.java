package ai.nodecode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Closeable Server-Sent Events stream of {@link ChatCompletionChunk} items
 * returned by {@link NodecodeClient#chatCompletionStream}.
 *
 * <p>Always close this stream (for example in a {@code try-with-resources} block)
 * to release the underlying HTTP connection.</p>
 */
public final class ChatCompletionStream implements Iterable<ChatCompletionChunk>, AutoCloseable {

    private final InputStream inputStream;
    private final BufferedReader reader;
    private boolean closed;
    private boolean iteratorClaimed;

    ChatCompletionStream(InputStream inputStream) {
        this.inputStream = inputStream;
        this.reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
    }

    /**
     * Returns an iterator over incoming SSE chunks. May only be called once.
     *
     * @return chunk iterator
     */
    @Override
    public Iterator<ChatCompletionChunk> iterator() {
        if (iteratorClaimed) {
            throw new IllegalStateException("ChatCompletionStream can only be iterated once");
        }
        iteratorClaimed = true;
        return new ChunkIterator();
    }

    /**
     * Returns a sequential {@link Stream} backed by this SSE response.
     * Closing the returned stream closes this {@code ChatCompletionStream}.
     *
     * @return sequential stream of chunks
     */
    public Stream<ChatCompletionChunk> stream() {
        Spliterator<ChatCompletionChunk> spliterator = Spliterators.spliteratorUnknownSize(
                iterator(),
                Spliterator.ORDERED | Spliterator.NONNULL
        );
        return StreamSupport.stream(spliterator, false).onClose(this::close);
    }

    /**
     * Closes the underlying HTTP response stream. Safe to call multiple times.
     */
    @Override
    public void close() {
        if (!closed) {
            closed = true;
            try {
                reader.close();
            } catch (IOException ignored) {
                try {
                    inputStream.close();
                } catch (IOException ignoredAgain) {
                    // Best-effort close.
                }
            }
        }
    }

    private final class ChunkIterator implements Iterator<ChatCompletionChunk> {
        private ChatCompletionChunk nextChunk;
        private boolean done;

        @Override
        public boolean hasNext() {
            if (nextChunk != null) {
                return true;
            }
            if (done || closed) {
                return false;
            }
            nextChunk = readNextChunk();
            return nextChunk != null;
        }

        @Override
        public ChatCompletionChunk next() {
            if (!hasNext()) {
                throw new NoSuchElementException("No more SSE chunks");
            }
            ChatCompletionChunk out = nextChunk;
            nextChunk = null;
            return out;
        }

        private ChatCompletionChunk readNextChunk() {
            StringBuilder dataBuf = new StringBuilder();
            try {
                while (true) {
                    String line = reader.readLine();
                    if (line == null) {
                        done = true;
                        ChatCompletionChunk tail = parseBuffer(dataBuf);
                        close();
                        return tail;
                    }
                    if (line.isEmpty()) {
                        ChatCompletionChunk chunk = parseBuffer(dataBuf);
                        dataBuf.setLength(0);
                        if (done) {
                            close();
                            return null;
                        }
                        if (chunk != null) {
                            return chunk;
                        }
                        continue;
                    }
                    if (line.startsWith(":")) {
                        // SSE keepalive or comment line.
                        continue;
                    }
                    if (line.startsWith("data:")) {
                        String payload = line.substring(5);
                        if (!payload.isEmpty() && payload.charAt(0) == ' ') {
                            payload = payload.substring(1);
                        }
                        if (dataBuf.length() > 0) {
                            dataBuf.append('\n');
                        }
                        dataBuf.append(payload);
                    }
                }
            } catch (IOException e) {
                done = true;
                close();
                throw new NodecodeException("Failed reading SSE stream: " + e.getMessage(), e);
            }
        }

        private ChatCompletionChunk parseBuffer(StringBuilder dataBuf) {
            String raw = dataBuf.toString().trim();
            if (raw.isEmpty()) {
                return null;
            }
            if ("[DONE]".equals(raw)) {
                done = true;
                return null;
            }
            try {
                return ChatCompletionChunk.fromJson(Json.asObject(Json.parse(raw)));
            } catch (RuntimeException e) {
                done = true;
                close();
                throw new NodecodeException("Failed decoding SSE chunk: " + e.getMessage(), e);
            }
        }
    }
}
