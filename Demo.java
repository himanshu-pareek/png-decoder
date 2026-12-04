import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelWriter;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

public class Demo extends Application {

    @Override
    public void start(Stage stage) {
        int width = 200;
        int height = 200;

        Canvas canvas = new Canvas(width, height);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        PixelWriter pw = gc.getPixelWriter();

	for (int y = 0; y < 50; y++) {
	    for (int x = 0; x < 50; x++) {
		pw.setColor(x, y, Color.rgb(255, 0, 0));
	    }
	}

	for (int y = 0; y < 50; y++) {
	    for (int x = 50; x < 100; x++) {
		pw.setColor(x, y, Color.rgb(0, 255, 0));
	    }
	}

	for (int y = 50; y < 100; y++) {
	    for (int x = 0; x < 50; x++) {
		pw.setColor(x, y, Color.rgb(0, 0, 255));
	    }
	}

	for (int y = 50; y < 100; y++) {
	    for (int x = 50; x < 100; x++) {
		pw.setColor(x, y, Color.rgb(255, 255, 0));
	    }
	}

        Scene scene = new Scene(new StackPane(canvas), width, height);
        stage.setTitle("Demo");
        stage.setScene(scene);
        stage.show();
    }

    private int toIntArgb(int a, int r, int g, int b) {
	return a << 24 | r << 16 | g << 8 | b;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
