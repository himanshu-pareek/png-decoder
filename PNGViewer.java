import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Collection;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelWriter;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/**
 * Wikipedia Article: <a href="https://en.wikipedia.org/wiki/PNG">PNG - Wikipedia</a>
 * w3.org entry: <a href="https://www.w3.org/TR/png/">PNG - W3</a>
 */
public class PNGViewer extends Application {

  private Stage stage;
  private PixelWriter pixelWriter;

  private void processImageHeader(ImageHeader imageHeader) {
    System.out.println("--------- Image Header ----------");
    System.out.println(imageHeader);
    System.out.println("---------------------------------");

    Canvas canvas = new Canvas(imageHeader.width(), imageHeader.height());
    GraphicsContext gc = canvas.getGraphicsContext2D();
    PixelWriter pw = gc.getPixelWriter();

    Scene scene = new Scene(
        new StackPane(canvas),
        imageHeader.width(),
        imageHeader.height()
    );


    this.pixelWriter = pw;

    Platform.runLater(() -> this.stage.setScene(scene));
  }

  private void processPixels(Collection<PixelData> pixels) {
    Platform.runLater(() -> {
      for (PixelData pixel : pixels) {
        this.pixelWriter.setColor(
            pixel.position().x(),
            pixel.position().y(),
            Color.rgb(
                pixel.color().r(),
                pixel.color().g(),
                pixel.color().b(),
                pixel.color().a() / 255.0
            )
        );
      }
    });
  }

  @Override
  public void start(Stage stage) throws IOException {
    // String imagePath = "sample-photo-1920x1080.png";
    String imageUrl = "https://samplelib.com/png/sample-photo-3840x2160.png";
    stage.setTitle(imageUrl + " - Sample PNG Reader");
    stage.show();

    this.stage = stage;

    new Thread(() -> {
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(imageUrl))
          .GET()
          .build();
      try (HttpClient client = HttpClient.newBuilder().build();
           InputStream in = client.send(request, HttpResponse.BodyHandlers.ofInputStream()).body()) {
        new PNGDecoder(in, this::processImageHeader, this::processPixels).decode();
      } catch (IOException | InterruptedException e) {
        throw new RuntimeException(e);
      }
//      try {
//        new PNGDecoder(new FileInputStream(imagePath), this::processImageHeader, this::processPixels).decode();
//      } catch (IOException e) {
//        throw new RuntimeException(e);
//      }
    }).start();
  }

  public static void main(String[] args) {
    launch(args);
  }
}

