import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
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
   Wikipedia Article: https://en.wikipedia.org/wiki/PNG
   w3.org entry: https://www.w3.org/TR/png/
 */
public class PNGReader extends Application {

    private Stage stage;
    private PixelWriter pixelWriter;
    private ImageHeader imageHeader;
    private byte[] previousScanline;
    private byte[] currentScanlineFiltered;

//     private void read() throws FileNotFoundException, IOException {
//
//
//
//
//         this.previousScanline = new byte[imageHeader.scanlineLength()];
//         this.currentScanlineFiltered =
//             new byte[imageHeader.filteredScanlineLength()];
//         // Execute the background image fetching task
//         CompletableFuture.runAsync(() -> {
//             while (true) {
//                 try {
//                     Chunk chunk = readChunk(f);
//                     if (chunk == null) {
//                         break;
//                     }
//                     process(chunk, pw);
//                     try {
//                         Thread.sleep(100);
//                     } catch (InterruptedException e) {
//                         throw new RuntimeException(e);
//                     }
//                 } catch (IOException e) {
//                     throw new RuntimeException(e);
//                 }
//             }
//             System.out.printf("cursor position: %d\n", this.current);
//             try {
//                 f.close();
//             } catch (IOException e) {
//                 throw new RuntimeException(e);
//             }
//         });
//         // }
//     }
//
//     private void process(Chunk chunk, PixelWriter pw) {
//         switch (chunk.type()) {
//             case "IHDR":
//                 processIHDRChunk(chunk);
//                 break;
//             case "pHYs":
//                 processpHYsChunk(chunk);
//                 break;
//             case "tIME":
//                 processtIMEChunk(chunk);
//                 break;
//             case "IDAT":
//                 processIDATChunk(chunk, pw);
//                 break;
//             case "IEND":
//                 processIENDChunk(chunk);
//                 break;
//             default:
//                 throw new IllegalArgumentException(
//                     "Chunk type " + chunk.type() + " is not supported"
//                 );
//         }
//     }
//
//     private void processpHYsChunk(Chunk chunk) {
//         int pPUX = toInt(chunk.data(), 0, 4);
//         int pPUY = toInt(chunk.data(), 4, 8);
//         byte unit = chunk.data()[8];
//         var ppd = new PhysicalPixelDimensions(
//             pPUX,
//             pPUY,
//             unit == 1 ? PixelUnitSpecifier.METER : PixelUnitSpecifier.UNKNOWN
//         );
//         System.out.println("ppd: " + ppd);
//     }
//
//     private void processtIMEChunk(Chunk chunk) {}
//
//     // private boolean firstDataChunk = true;
//     private Inflater decompresser;
//     private int countFSL = 0;
//     private int scanlineNo = 0;
//
//     private void processIDATChunk(Chunk chunk, PixelWriter pw) {
//         if (chunk.data().length == 0) {
//             return;
//         }
//         if (decompresser == null) {
//             decompresser = new Inflater();
//         }
//         decompresser.setInput(chunk.data());
//         // System.out.println("chunk size: " + chunk.data().length);
//         byte[] filteredScanLine = new byte[1000];
//         while (!decompresser.needsInput() && !decompresser.finished()) {
//             try {
//                 int count = decompresser.inflate(
//                     currentScanlineFiltered,
//                     countFSL,
//                     currentScanlineFiltered.length - countFSL
//                 );
//                 countFSL += count;
//                 if (countFSL == currentScanlineFiltered.length) {
//                     // System.out.printf("Encountered filtered scanline with length: %d\n", countFSL);
//                     byte[] currentScanline = new byte[previousScanline.length];
//                     copyBytesTo(
//                         currentScanline,
//                         currentScanlineFiltered,
//                         1,
//                         currentScanlineFiltered.length
//                     );
//                     defilter(
//                         currentScanlineFiltered[0],
//                         currentScanline,
//                         previousScanline
//                     );
//
//                     displayScanline(scanlineNo, currentScanline, pw);
//
//                     copyBytesTo(
//                         previousScanline,
//                         currentScanline,
//                         0,
//                         currentScanline.length
//                     );
//                     countFSL = 0;
//                     ++scanlineNo;
//                     // System.exit(0);
//                 }
//             } catch (DataFormatException e) {
//                 throw new RuntimeException(e);
//             }
//         }
//     }
//
//     private void displayScanline(
//         int scanlineNo,
//         byte[] scanline,
//         PixelWriter pw
//     ) {
//         switch (imageHeader.colorType()) {
//             case 2: // RGB
//                 displayTrueColorScanline(scanlineNo, scanline, pw);
//                 break;
//             default:
//                 throw new RuntimeException(
//                     "Unsupported colortype: " + imageHeader.colorType()
//                 );
//         }
//     }
//
//     private void displayTrueColorScanline(
//         int scanlineNo,
//         byte[] scanline,
//         PixelWriter pw
//     ) {
//         if (imageHeader.interlaceMethod() == 0) {
//             Platform.runLater(() -> {
//                 for (int i = 0; i < scanline.length; i += 3) {
//                     pw.setColor(
//                         i / 3,
//                         scanlineNo,
//                         Color.rgb(
//                             0xFF & scanline[i],
//                             0xFF & scanline[i + 1],
//                             0xFF & scanline[i + 2]
//                         )
//                     );
//                 }
//             });
//         } else {
//             throw new RuntimeException(
//                 "Unsupported interlace method: " + imageHeader.interlaceMethod()
//             );
//         }
//     }
//
//     private void defilter(byte filterType, byte[] result, byte[] previous) {
//         // System.out.printf("Defiltering with filterType: %d\n", filterType);
//         int bpp = this.imageHeader.samplesPerPixel();
//         for (int i = 0; i < result.length; i++) {
//             int x = 0xFF & result[i];
//             int a = i < bpp ? 0 : 0xFF & result[i - bpp];
//             int b = 0xFF & previous[i];
//             int c = i < bpp ? 0 : 0xFF & previous[i - bpp];
//             result[i] = switch (filterType) {
//                 case 0 -> (byte) x;
//                 case 1 -> (byte) modAdd(x, a);
//                 case 2 -> (byte) modAdd(x, b);
//                 case 3 -> (byte) modAdd(x, (a + b) / 2);
//                 case 4 -> (byte) modAdd(x, PaethPredictor(a, b, c));
//                 default -> throw new RuntimeException(
//                     "Invalid filter type: " + filterType
//                 );
//             };
//         }
//     }
//
//     private int modAdd(int a, int b) {
//         int c = a + b;
//         return c % 256;
//     }
//
//     private int PaethPredictor(int a, int b, int c) {
//         int p = a + b - c;
//         int pa = Math.abs(p - a);
//         int pb = Math.abs(p - b);
//         int pc = Math.abs(p - c);
//         if (pa <= pb && pa <= pc) {
//             return a;
//         } else if (pb <= pc) {
//             return b;
//         }
//         return c;
//     }
//
//     private void copyBytesTo(byte[] target, byte[] source, int start, int end) {
//         for (int i = start; i < end; ++i) {
//             target[i - start] = source[i];
//         }
//     }
//
//     private void processIENDChunk(Chunk chunk) {
//         System.out.println("END: " + chunk);
//         this.decompresser.end();
//     }

    private void processImageHeader(ImageHeader imageHeader) {
        System.out.println("--------- Image Header ----------");
        System.out.println(imageHeader);
        System.out.println("---------------------------------");
	Platform.runLater(() -> {
		Canvas canvas = new Canvas(imageHeader.width(), imageHeader.height());
		GraphicsContext gc = canvas.getGraphicsContext2D();
		PixelWriter pw = gc.getPixelWriter();

		Scene scene = new Scene(
					new StackPane(canvas),
					imageHeader.width(),
					imageHeader.height()
					);

		this.stage.setScene(scene);

		this.pixelWriter = pw;
	    });
    }

    @Override
    public void start(Stage stage) throws FileNotFoundException, IOException {
        
        stage.setTitle("hut.png - Sample PNG Reader");
        stage.show();
	
	this.stage = stage;

        new Thread(() -> {
		try {
		    new PNGDecoder("hut.png").decode(
						     this::processImageHeader
						     );
		} catch (IOException e) {
		    throw new RuntimeException(e);
		}
        }).start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

enum PixelUnitSpecifier {
    UNKNOWN,
    METER,
}

record PhysicalPixelDimensions(int pPUX, int pPUY, PixelUnitSpecifier unit) {}
