import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Consumer;

public class Util {

    private static final int CHUNK_READ_LEN = 4 * 1024;
    
    static void consumeFile(String path, Consumer<InputStream> consumer) {
        if (path.startsWith("https://")) {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(path))
                .GET()
                .build();
            try (HttpClient client = HttpClient.newBuilder().build();
                InputStream in = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
                .body()) {
                consumer.accept(in);
            } catch (IOException | InterruptedException e) {
                throw new RuntimeException(e);
            }
        } else {
            try {
                consumer.accept(new FileInputStream(path));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    static int readInt(InputStream is, int n) throws IOException {
        assertTrue(n > 0 && n <= 4);
        byte[] buf = readBytes(is, n);
        return toInt(buf, 0, buf.length);
    }

    static String readString(InputStream is, int len) throws IOException {
        if (len <= 0) {
            return "";
        }
        byte[] buf = readBytes(is, len);
        return new String(buf);
    }

    static int toInt(byte[] buf, int start, int end) {
        int size = end - start;
        assertTrue(size > 0);
        assertTrue(size <= 4);
        int result = 0;
        for (int i = start; i < end; i++) {
            result = result << 8;
            result = result | (0xFF & buf[i]);
        }
        return result;
    }

    static void putInt(byte[] buf, int number, int start, int end) {
        int len = end - start;
        assertTrue(len > 0);
        assertTrue(len <= 4);
        for (int i = end - 1; i >= start; i--) {
            buf[i] = (byte)(0xFF & number);
            number = number >> 8;
        }
    }

    static byte[] readBytes(InputStream is, int n) throws IOException {
        byte[] result = new byte[n];
        int index = 0;
        while (index < result.length) {
            int toRead = Math.min(CHUNK_READ_LEN, result.length - index);
            if (is.read(result, index, toRead) != toRead) {
                throw new RuntimeException("Unexpected end of file");
            }
            index += toRead;
        }
        return result;
    }

    static void expect(InputStream is, int[] expected) throws IOException {
        if (expected == null || expected.length == 0) {
            return;
        }
        byte[] buf = readBytes(is, expected.length);
        for (int i = 0; i < buf.length; i++) {
            if (expected[i] != (0xFF & buf[i])) {
                throw new RuntimeException(String.format("Expected: %X, but got: %X", expected[i], buf[i]));
            }
        }
    }

    static void expect(InputStream is, byte[] expected) throws IOException {
        byte[] buf = readBytes(is, expected.length);
        for (int i = 0; i < buf.length; i++) {
            if (expected[i] != buf[i]) {
                throw new RuntimeException(String.format("Expected: %X, but got: %X", expected[i], buf[i]));
            }
        }
    }

    static void assertTrue(boolean assertion) {
        assertTrue(assertion, "Assertion failed");
    }

    static void assertTrue(boolean assertion, String message) {
        if (!assertion) {
            throw new IllegalArgumentException(message);
        }
    }

    static int maxValueForBits(byte n) {
        assertTrue(n == 8, "Only bitDepth 8 is supported for now");
        return (1 << n) - 1;
    }
}
