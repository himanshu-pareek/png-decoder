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
    var signature = imgSignature(header);
    try {
      Path output = Paths.get(outputPath);
      Files.write(
          output,
          signature,
          StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING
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
        int width = toInt(fileData, 3, 7);
        for (PixelData pixel: pixels) {
          int start = 13 + 4 * (pixel.position().y() * width + pixel.position().x());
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

  private static int toInt(byte[] buf, int start, int end) {
    int size = end - start;
    assertTrue(size <= 4, "Int must have 4 bytes");
    int result = 0;
    for (int i = end - 1, shift = 0; i >= start; i--, shift += 8) {
      result |= (buf[i] & 0xFF) << shift;
    }
    return result;
  }

    private static byte[] imgSignature(ImageHeader imageHeader) {
        // I M G CR LF
        // H W CT BT0 BT1 BT2 [BT4]
        int width = imageHeader.width();
        int height = imageHeader.height();
        byte[] signature = new byte[13];
        putIMG(signature);
        putInt(signature, width, 3);
        putInt(signature, height, 7);
        signature[11] = 0x0D; // CR
        signature[12] = 0x0A; // LF
        return signature;
    }

  private static void putIMG(byte[] bytes) {
    if ("IMG".length() > bytes.length) {
      throw new IllegalArgumentException("bytes not big enough");
    }
    for (int i = 0; i < "IMG".length(); i++) {
      bytes[i] = (byte) "IMG".charAt(i);
    }
  }

  private static void putInt(byte[] buf, int number, int start) {
    if (start + 4 > buf.length) {
      throw new IllegalArgumentException("buffer not big enough");
    }
    for (int i = start + 3; i >= start; i--) {
      buf[i] = (byte)(0xFF & number);
      number = number >> 8;
    }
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
