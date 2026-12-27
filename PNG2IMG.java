import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Collection;

public class PNG2IMG {
  private final String inputPath;
  private final String outputPath;

  PNG2IMG(String inputPath, String outputPath) {
    this.inputPath = inputPath;
    this.outputPath = outputPath;
  }

  private void convert() throws IOException {
    System.out.printf("%s -> %s\n", inputPath, outputPath);
    Util.consumeFile(this.inputPath, in -> {
      try {
        new PNGDecoder(
          in,
          h -> processHeader(outputPath, h),
          d -> processData(outputPath, d)
        ).decode();
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    });
  }

  private static void processHeader(String outputPath, ImageHeader header) {
    try {
      Path output = Paths.get(outputPath);
      Files.write(
          output,
          imgSignature(),
          StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING
      );
      Files.write(
          output,
          header.toBytes(),
          StandardOpenOption.APPEND
      );
      Files.write(
          output,
          new byte[4 * header.width() * header.height()],
          StandardOpenOption.APPEND
      );
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private static void processData(String outputPath, Collection<PixelData> pixels) {
    Path output = Paths.get(outputPath);
    if (Files.exists(output) && Files.isRegularFile(output)) {
      try {
        byte[] fileData = Files.readAllBytes(output);
        int width = Util.toInt(fileData, 5, 5 + 4);
        for (PixelData pixel: pixels) {
          int start = 18 + 4 * (pixel.position().y() * width + pixel.position().x());
          fileData[start] = (byte) pixel.color().r();
          fileData[start + 1] = (byte) pixel.color().g();
          fileData[start + 2] = (byte) pixel.color().b();
          fileData[start + 3] = (byte) pixel.color().a();
        }
        Files.write(output, fileData, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
  }

    private static byte[] imgSignature() {
        // I M G CR LF
        return "IMG\r\n".getBytes();
    }

  public static void main(String[] args) throws IOException {
    if (args.length < 2) {
      usage();
      System.exit(1);
    }
    new PNG2IMG(args[0], args[1]).convert();
  }

  private static void usage() {
    System.out.println("java PNG2IMG <input.png> <output.img>");
  }

  private static void assertTrue(boolean assertion, String message) {
    if (!assertion) {
      throw new IllegalArgumentException(message);
    }
  }
}
