import java.io.FileNotFoundException;
import java.io.IOException;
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
 * Wikipedia Article: https://en.wikipedia.org/wiki/PNG
 * w3.org entry: https://www.w3.org/TR/png/
 */
public class PNGViewer extends Application {

  private Stage stage;
  private PixelWriter pixelWriter;
  private ImageHeader imageHeader;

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

    Platform.runLater(() -> {
      this.stage.setScene(scene);
    });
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
  public void start(Stage stage) throws FileNotFoundException, IOException {
    String imagePath = "hut.png";
    stage.setTitle(imagePath + " - Sample PNG Reader");
    stage.show();

    this.stage = stage;

    new Thread(() -> {
      try {
        new PNGDecoder(imagePath, this::processImageHeader, this::processPixels).decode();
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }).start();
  }

  public static void main(String[] args) {
    launch(args);
  }
}

