import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

public class PNGDecoder {
  private final String inputPath;
  private int currentPosition;
  private byte[] previousScanline;
  private byte[] currentScanlineFiltered;

  private ImageHeader imageHeader;
  private final Consumer<ImageHeader> headerConsumer;
  private final Consumer<Collection<PixelData>> dataConsumer;

  public PNGDecoder(String inputPath, Consumer<ImageHeader> headerConsumer,
                    Consumer<Collection<PixelData>> dataConsumer) {
    this.inputPath = inputPath;
    this.headerConsumer = headerConsumer;
    this.dataConsumer = dataConsumer;
    this.currentPosition = 0;
  }

  public void decode() throws IOException {
    System.out.printf("Decoding %s...\n", inputPath);
    try (var f = new FileInputStream(inputPath)) {
      // Signature
      expect(f, new int[] {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
      Chunk headerChunk = readChunk(f);
      assert headerChunk != null;
      assertTrue(
          headerChunk.type().equals("IHDR"),
          "First chunk must be of type IHDR"
      );
      imageHeader = processIHDRChunk(headerChunk);
      headerConsumer.accept(imageHeader);

      this.previousScanline = new byte[imageHeader.scanlineLength()];
      this.currentScanlineFiltered = new byte[imageHeader.filteredScanlineLength()];
      // Execute the background image fetching task

      while (true) {
        Chunk chunk = readChunk(f);
        if (chunk == null) {
          break;
        }
        process(chunk);
      }
    }
  }


  private void process(Chunk chunk) {
    switch (chunk.type()) {
      case "IHDR":
        processIHDRChunk(chunk);
        break;
      case "pHYs":
        processpHYsChunk(chunk);
        break;
      case "tIME":
        processtIMEChunk(chunk);
        break;
      case "IDAT":
        processIDATChunk(chunk);
        break;
      case "IEND":
        processIENDChunk(chunk);
        break;
      default:
        throw new IllegalArgumentException(
            "Chunk type " + chunk.type() + " is not supported"
        );
    }
  }

  private void processpHYsChunk(Chunk chunk) {
    int pPUX = toInt(chunk.data(), 0, 4);
    int pPUY = toInt(chunk.data(), 4, 8);
    byte unit = chunk.data()[8];
    var ppd = new PhysicalPixelDimensions(
        pPUX,
        pPUY,
        unit == 1 ? PixelUnitSpecifier.METER : PixelUnitSpecifier.UNKNOWN
    );
    System.out.println("ppd: " + ppd);
  }

  private void processtIMEChunk(Chunk chunk) {
    System.out.println("tIME: " + chunk);
  }

  private Inflater inflater;
  private int countFSL = 0;
  private int scanlineNo = 0;

  private void processIDATChunk(Chunk chunk) {
    if (chunk.data().length == 0) {
      return;
    }
    if (inflater == null) {
      inflater = new Inflater();
    }
    inflater.setInput(chunk.data());
    while (!inflater.needsInput() && !inflater.finished()) {
      try {
        int count = inflater.inflate(
            currentScanlineFiltered,
            countFSL,
            currentScanlineFiltered.length - countFSL
        );
        countFSL += count;
        if (countFSL == currentScanlineFiltered.length) {
          // System.out.printf("Encountered filtered scanline with length: %d\n", countFSL);
          byte[] currentScanline = new byte[previousScanline.length];
          copyBytesTo(
              currentScanline,
              currentScanlineFiltered,
              1,
              currentScanlineFiltered.length
          );
          defilter(
              currentScanlineFiltered[0],
              currentScanline,
              previousScanline
          );

          processScanline(scanlineNo, currentScanline);

          copyBytesTo(
              previousScanline,
              currentScanline,
              0,
              currentScanline.length
          );
          countFSL = 0;
          ++scanlineNo;
          // System.exit(0);
        }
      } catch (DataFormatException e) {
        throw new RuntimeException(e);
      }
    }
  }

  private void processScanline(int scanlineNo, byte[] scanline) {
    if (this.imageHeader.colorType() == 2) { // RGB
      processTrueColorScanline(scanlineNo, scanline);
    } else {
      throw new RuntimeException(
          "Unsupported colortype: " + imageHeader.colorType()
      );
    }
  }

  private void processTrueColorScanline(
      int scanlineNo,
      byte[] scanline
  ) {
    if (imageHeader.interlaceMethod() == 0) {
      List<PixelData> pixels = new ArrayList<>();
      for (int i = 0; i < scanline.length; i += 3) {
        pixels.add(new PixelData(new PixelPosition(i / 3, scanlineNo),
            new PixelColor(0xFF & scanline[i], 0xFF & scanline[i + 1], 0xFF & scanline[i + 2],
                255)));
      }
      this.dataConsumer.accept(pixels);
    } else {
      throw new RuntimeException(
          "Unsupported interlace method: " + imageHeader.interlaceMethod()
      );
    }
  }

  private void defilter(byte filterType, byte[] result, byte[] previous) {
    // System.out.printf("Defiltering with filterType: %d\n", filterType);
    int bpp = this.imageHeader.samplesPerPixel();
    for (int i = 0; i < result.length; i++) {
      int x = 0xFF & result[i];
      int a = i < bpp ? 0 : 0xFF & result[i - bpp];
      int b = 0xFF & previous[i];
      int c = i < bpp ? 0 : 0xFF & previous[i - bpp];
      result[i] = switch (filterType) {
        case 0 -> (byte) x;
        case 1 -> (byte) modAdd(x, a);
        case 2 -> (byte) modAdd(x, b);
        case 3 -> (byte) modAdd(x, (a + b) / 2);
        case 4 -> (byte) modAdd(x, PaethPredictor(a, b, c));
        default -> throw new RuntimeException(
            "Invalid filter type: " + filterType
        );
      };
    }
  }

  private int modAdd(int a, int b) {
    int c = a + b;
    return c % 256;
  }

  private int PaethPredictor(int a, int b, int c) {
    int p = a + b - c;
    int pa = Math.abs(p - a);
    int pb = Math.abs(p - b);
    int pc = Math.abs(p - c);
    if (pa <= pb && pa <= pc) {
      return a;
    } else if (pb <= pc) {
      return b;
    }
    return c;
  }

  private void copyBytesTo(byte[] target, byte[] source, int start, int end) {
    if (end - start >= 0) System.arraycopy(source, start, target, 0, end - start);
  }

  private void processIENDChunk(Chunk chunk) {
    System.out.println("END: " + chunk);
    this.inflater.end();
  }

  // Returns null if nothing remains to read
  private Chunk readChunk(InputStream is) throws IOException {
    int chunkLen = readInt(is);
    if (chunkLen == -1) {
      return null;
    }
    String chunkType = readString(is, 4);
    byte[] chunkBuf = new byte[chunkLen];
    if (is.read(chunkBuf) != chunkLen) {
      throw new RuntimeException(
          String.format(
              "Expected %d bytes at offset %d",
              chunkLen,
              this.currentPosition
          )
      );
    }
    this.currentPosition += chunkBuf.length;
    byte[] chunkChecksum = new byte[4];
    if (is.read(chunkChecksum) != 4) {
      throw new RuntimeException(
          String.format(
              "Expected %d bytes at offset %d",
              chunkChecksum.length,
              this.currentPosition
          )
      );
    }
    this.currentPosition += chunkChecksum.length;
    return new Chunk(chunkType, chunkBuf, chunkChecksum);
  }

  private ImageHeader processIHDRChunk(Chunk chunk) {
    assertTrue(chunk.data().length == 13);
    int width = toInt(chunk.data(), 0, 4);
    int height = toInt(chunk.data(), 4, 8);
    int bitDepth = toInt(chunk.data(), 8, 9);
    int colorType = toInt(chunk.data(), 9, 10);
    int compressionMethod = toInt(chunk.data(), 10, 11);
    int filterMethod = toInt(chunk.data(), 11, 12);
    int interlaceMethod = toInt(chunk.data(), 12, 13);
    return new ImageHeader(
        width,
        height,
        bitDepth,
        colorType,
        compressionMethod,
        filterMethod,
        interlaceMethod
    );
  }

  private int readInt(InputStream is) throws IOException {
    byte[] lenBuf = new byte[4];
    int res = is.read(lenBuf);
    if (res == -1) {
      return -1;
    }
    if (res != 4) {
      throw new RuntimeException(
          String.format("Expected 4 bytes at offset %d", this.currentPosition)
      );
    }
    this.currentPosition += 4;
    int len = toInt(lenBuf);
    if (len < 0) {
      throw new RuntimeException(
          String.format(
              "Negative chunkLen detected: %d. Bytes: %s",
              len,
              Arrays.toString(lenBuf)
          )
      );
    }
    return len;
  }

  private String readString(InputStream is, int len) throws IOException {
    if (len <= 0) {
      return "";
    }
    byte[] buf = new byte[len];
    if (is.read(buf) != len) {
      throw new RuntimeException(
          String.format("Expected 4 bytes at offset %d", this.currentPosition)
      );
    }
    this.currentPosition += len;
    return new String(buf);
  }

  private static void putIMG(byte[] bytes) {
    if ("IMG".length() > bytes.length) {
      throw new IllegalArgumentException("bytes not big enough");
    }
    for (int i = 0; i < "IMG".length(); i++) {
      bytes[i] = (byte) "IMG".charAt(i);
    }
  }

  private static int toInt(byte[] buf) {
    return toInt(buf, 0, buf.length);
  }

  private static int toInt(byte[] buf, int start, int end) {
    int size = end - start;
    assertTrue(size <= 4);
    int result = 0;
    for (int i = end - 1, shift = 0; i >= start; i--, shift += 8) {
      result |= (buf[i] & 0xFF) << shift;
    }
    return result;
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

  private void expect(InputStream is, int[] expected) throws IOException {
    if (expected == null || expected.length == 0) {
      return;
    }
    byte[] buf = new byte[expected.length];
    for (int i = 0; i < buf.length; i++) {
      buf[i] = (byte) expected[i];
    }
    expect(is, buf);
  }

  private void expect(InputStream is, byte[] expected) throws IOException {
    if (expected == null || expected.length == 0) {
      return;
    }
    byte[] buf = new byte[expected.length];
    is.read(buf);
    assertSame(expected, buf);
  }

  private static void assertTrue(boolean assertion) {
    assertTrue(assertion, "Assertion failed");
  }

  private static void assertTrue(boolean assertion, String message) {
    if (!assertion) {
      throw new IllegalArgumentException(message);
    }
  }

  private void assertSame(byte[] expected, byte[] actual) {
    for (int i = 0; i < expected.length; i++) {
      if (expected[i] != actual[i]) {
        throw new IllegalArgumentException(
            String.format(
                "Expected %2X at offset %d, but got %2X",
                expected[i],
                this.currentPosition,
                actual[i]
            )
        );
      }
      ++this.currentPosition;
    }
  }

  public static void main(String[] args) throws IOException {
    String inputPath = args[0];
    String outputPath = args[1];
    new PNGDecoder(
        inputPath,
        h -> processHeader(outputPath, h),
        d -> processData(outputPath, d)
    ).decode();
  }

  private static void processHeader(String outputPath, ImageHeader header) {
    var signature = imgSignature(header);
    System.out.println("IMG signature: " + Arrays.toString(signature));
    try {
      Files.write(
          Paths.get(outputPath),
          signature,
          StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING
      );
      Files.write(
          Paths.get(outputPath),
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

  private static byte[] imgSignature(ImageHeader imageHeader) {
    // ['I', 'M', 'G', W3, W2, W1, W0, H3, H2, H1, H0, CR, LF]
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
}

record Chunk(String type, byte[] data, byte[] checksum) {
  // TODO: Add validation (e.g. for checksum)
  @Override
  public String toString() {
    return String.format(
        "{ \"len\": %d, \"type\": %s, \"checksum\": %s }",
        data.length,
        type,
        Arrays.toString(checksum)
    );
  }
}

enum PixelUnitSpecifier {
  UNKNOWN,
  METER,
}

record PhysicalPixelDimensions(int pPUX, int pPUY, PixelUnitSpecifier unit) {
}
