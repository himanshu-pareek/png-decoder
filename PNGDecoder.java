import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import java.util.Arrays;
import java.util.Random;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import java.util.function.Consumer;

import java.util.zip.Inflater;
import java.util.zip.DataFormatException;

public class PNGDecoder {
    private final String inputPath;
    private int currentPosition;
    private byte[] previousScanline;
    private byte[] currentScanlineFiltered;

    private ImageHeader imageHeader;
    private Consumer<ImageHeader> headerConsumer;
    private Consumer<Collection<PixelData>> dataConsumer;

    public PNGDecoder(String inputPath, Consumer<ImageHeader> headerConsumer, Consumer<Collection<PixelData>> dataConsumer) {
        this.inputPath = inputPath;
	this.headerConsumer = headerConsumer;
	this.dataConsumer = dataConsumer;
        this.currentPosition = 0;
    }

    public void decode() throws IOException {
        System.out.printf("Decoding %s...\n", inputPath);
        try (var f = new FileInputStream(inputPath)) {
            // Signature
            expect(f, new int[] { 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A });
            Chunk headerChunk = readChunk(f);
            assertTrue(
		       headerChunk.type().equals("IHDR"),
		       "First chunk must be of type IHDR"
		       );
            imageHeader = processIHDRChunk(headerChunk);
            headerConsumer.accept(imageHeader);

	    this.previousScanline = new byte[imageHeader.scanlineLength()];
	    this.currentScanlineFiltered = new byte[imageHeader.filteredScanlineLength()];
	    // Execute the background image fetching task

	    Random rand = new Random();
	    
	    while (true) {
		Chunk chunk = readChunk(f);
		if (chunk == null) {
		    break;
		}
		process(chunk);
		// try {
		//     Thread.sleep(rand.nextInt(0, 100));
		// } catch (InterruptedException e) {
		//     throw new RuntimeException(e);
		// }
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

    private void processtIMEChunk(Chunk chunk) {}

    private Inflater decompresser;
    private int countFSL = 0;
    private int scanlineNo = 0;

    private void processIDATChunk(Chunk chunk) {
        if (chunk.data().length == 0) {
            return;
        }
        if (decompresser == null) {
            decompresser = new Inflater();
        }
        decompresser.setInput(chunk.data());
        // System.out.println("chunk size: " + chunk.data().length);
        byte[] filteredScanLine = new byte[1000];
        while (!decompresser.needsInput() && !decompresser.finished()) {
            try {
                int count = decompresser.inflate(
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
        switch (this.imageHeader.colorType()) {
            case 2: // RGB
                processTrueColorScanline(scanlineNo, scanline);
                break;
            default:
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
		pixels.add(new PixelData(new PixelPosition(i / 3, scanlineNo), new PixelColor(0xFF & scanline[i], 0xFF & scanline[i + 1], 0xFF & scanline[i + 2], 255)));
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
        for (int i = start; i < end; ++i) {
            target[i - start] = source[i];
        }
    }

    private void processIENDChunk(Chunk chunk) {
        System.out.println("END: " + chunk);
        this.decompresser.end();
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

    private int toInt(byte[] buf) {
        return toInt(buf, 0, buf.length);
    }

    private int toInt(byte[] buf, int start, int end) {
        int size = end - start;
        assertTrue(size <= 4);
        int result = 0;
        for (int i = end - 1, shift = 0; i >= start; i--, shift += 8) {
            result |= (buf[i] & 0xFF) << shift;
        }
        return result;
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

    private void assertTrue(boolean assertion) {
        assertTrue(assertion, "Assertion failed");
    }

    private void assertTrue(boolean assertion, String message) {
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
        new PNGDecoder(inputPath, System.out::println, d -> {}).decode();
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

record PhysicalPixelDimensions(int pPUX, int pPUY, PixelUnitSpecifier unit) {}
