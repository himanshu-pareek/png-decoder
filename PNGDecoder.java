import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

public class PNGDecoder {
  private final InputStream input;
  private byte[] previousScanline;
  private byte[] currentScanlineFiltered;

  private PNGImageHeader imageHeader;
  private final Consumer<ImageHeader> headerConsumer;
  private final Consumer<Collection<PixelData>> dataConsumer;

  public PNGDecoder(InputStream input, Consumer<ImageHeader> headerConsumer,
                    Consumer<Collection<PixelData>> dataConsumer) {
    this.input = input;
    this.headerConsumer = headerConsumer;
    this.dataConsumer = dataConsumer;
  }

  public void decode() throws IOException {
    // Signature
    Util.expect(input, new int[] {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
    Chunk headerChunk = readChunk(input);
    assert headerChunk != null;
    Util.assertTrue(
        headerChunk.type().equals("IHDR"),
        "First chunk must be of type IHDR"
    );
    imageHeader = processIHDRChunk(headerChunk);
    System.out.println("PNG Image Header: " + this.imageHeader);
    headerConsumer.accept(imageHeader.forReference());

    this.previousScanline = new byte[imageHeader.scanlineLength()];
    this.currentScanlineFiltered = new byte[imageHeader.filteredScanlineLength()];
    // Execute the background image fetching task

    while (true) {
      Chunk chunk = readChunk(input);
      if (chunk == null) {
        break;
      }
      process(chunk);
      if (chunk.type().equals("IEND")) {
          break;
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
            case "PLTE":
                processPLTEChunk(chunk);
                break;
            default:
                if (chunk.isAncillary()) {
                    System.out.println("Skipping ancillary chunk of type: " + chunk.type());
                } else {
                    throw new IllegalArgumentException(
                        "Chunk type " + chunk.type() + " is not supported"
                    );
                }
        }
    }

  private void processpHYsChunk(Chunk chunk) {
    int pPUX = Util.toInt(chunk.data(), 0, 4);
    int pPUY = Util.toInt(chunk.data(), 4, 8);
    byte unit = chunk.data()[8];
    var ppd = new PhysicalPixelDimensions(
        pPUX,
        pPUY,
        unit == 1 ? PixelUnitSpecifier.METER : PixelUnitSpecifier.UNKNOWN
    );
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

    private byte[][] colorPalette;
    private void processPLTEChunk(Chunk chunk) {
        Util.assertTrue(chunk.data().length % 3 == 0, "Palette's length must be divisible by 3");
        // System.out.println(chunk);
        int n = chunk.data().length / 3;
        this.colorPalette = new byte[n][3];
        for (int i = 0; i < n; ++i) {
            for (int j = 0; j < 3; ++j) {
                this.colorPalette[i][j] = chunk.data()[3 * i + j];
            }
        }
        // System.out.printf("Created ColorPalette with %d entries\n", colorPalette.length);
        // for (byte[] entry: colorPalette) {
        //     for (byte sample: entry) {
        //         System.out.print((0xFF & sample) + " ");
        //     }
        //     System.out.println();
        // }
    }

  private void processScanline(int scanlineNo, byte[] scanline) {
      int[] sl = deserialize(scanline, this.imageHeader.bitDepth());
    if (this.imageHeader.colorType() == 2) { // RGB
      processRGBScanline(scanlineNo, sl);
    } else if (this.imageHeader.colorType() == 6) { // RGBA
        processRGBAScanline(scanlineNo, sl);
    } else if (this.imageHeader.colorType() == 3) { // Indexed
        processIndexedScanline(scanlineNo, sl);
    } else {
        throw new RuntimeException(
          "Unsupported colortype: " + imageHeader.colorType()
      );
    }
  }

    private int[] deserialize(byte[] buf, int bitDepth) {
        Util.assertTrue(bitDepth <= 16 && (bitDepth & (bitDepth - 1)) == 0, "Invalid bitDepth: " + bitDepth);
        int n = (int) Math.ceil(buf.length * 8 / bitDepth);
        int[] result = new int[n];
        if (bitDepth == 8) {
            for (int i = 0; i < n; i++) {
                result[i] = Util.toInt(buf, i, i + 1);
            }
        } else if (bitDepth == 16) {
            for (int i = 0; i < n; i += 2) {
                result[i / 2] = Util.toInt(buf, i, Math.min(i + 2, n));
            }
        } else {
            int m = 8 / bitDepth;
            int mask = (1 << bitDepth) - 1;
            for (int i = 0; i < buf.length; i++) {
                int b = 0xFF & buf[i];
                for (int j = m * (i + 1) - 1; j >= m * i; --j) {
                    result[j] = mask & b;
                    b = b >> bitDepth;
                }
            }
        }
        return result;
    }

  private void processRGBScanline(
      int scanlineNo,
      int[] scanline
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

    private void processRGBAScanline(int scanlineNo, int[] scanline) {
        if (imageHeader.interlaceMethod() == 0) {
            List<PixelData> pixels = new ArrayList<>();
            for (int i = 0; i < scanline.length; i += 4) {
                pixels.add(
                    new PixelData(
                        new PixelPosition(i / 4, scanlineNo),
                        new PixelColor(
                            0xFF & scanline[i],
                            0xFF & scanline[i + 1],
                            0xFF & scanline[i + 2],
                            0xFF & scanline[i + 3]
                        )
                    )
                );
            }
            this.dataConsumer.accept(pixels);
        } else {
            throw new RuntimeException(
                "Unsupported interlace method: " + imageHeader.interlaceMethod()
            );
        }
    }

    private void printUBytes(byte[] buf) {
        for (byte b : buf) {
            System.out.printf("%d ", (0xFF & b));
        }
        System.out.println();
    }

    private void processIndexedScanline(
        int scanlineNo,
        int[] scanline
    ) {
        // System.out.printf("%d: %d\n", scanlineNo, scanline.length);
        // printUBytes(scanline);
        if (imageHeader.interlaceMethod() == 0) {
            List<PixelData> pixels = new ArrayList<>();
            for (int i = 0; i < scanline.length; ++i) {
                int paletteIndex = 0xFF & scanline[i];
                pixels.add(new PixelData(new PixelPosition(i, scanlineNo),
                        new PixelColor(
                            0xFF & this.colorPalette[paletteIndex][0],
                            0xFF & this.colorPalette[paletteIndex][1],
                            0xFF & this.colorPalette[paletteIndex][2],
                            0xFF
                        )));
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
      int bpp = this.imageHeader.scanlineDiff();
      // System.out.println("bpp: " + bpp);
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

    private Chunk readChunk(InputStream is) throws IOException {
        int len = Util.readInt(is, 4);
        String type = Util.readString(is, 4);
        byte[] data = Util.readBytes(is, len);
        byte[] crc = Util.readBytes(is, 4);
        return new Chunk(type, data, crc);
    }

  private PNGImageHeader processIHDRChunk(Chunk chunk) {
    Util.assertTrue(chunk.data().length == 13);
    int width = Util.toInt(chunk.data(), 0, 4);
    int height = Util.toInt(chunk.data(), 4, 8);
    int bitDepth = Util.toInt(chunk.data(), 8, 9);
    int colorType = Util.toInt(chunk.data(), 9, 10);
    int compressionMethod = Util.toInt(chunk.data(), 10, 11);
    int filterMethod = Util.toInt(chunk.data(), 11, 12);
    int interlaceMethod = Util.toInt(chunk.data(), 12, 13);
    return new PNGImageHeader(
        width,
        height,
        bitDepth,
        colorType,
        compressionMethod,
        filterMethod,
        interlaceMethod
    );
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

  public boolean isAncillary() {
      char c = type.charAt(0);
      return c >= 'a' && c <= 'z';
  }
}

enum PixelUnitSpecifier {
  UNKNOWN,
  METER,
}

record PhysicalPixelDimensions(int pPUX, int pPUY, PixelUnitSpecifier unit) {}
