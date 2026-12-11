import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Consumer;

public class Util {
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
}
