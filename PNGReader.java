import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.IOException;

import java.util.Arrays;

/**
   Wikipedia Article: https://en.wikipedia.org/wiki/PNG
   w3.org entry: https://www.w3.org/TR/png/
 */
public class PNGReader {
    private int current;
    private final String inputPath;
    public static void main(String[] args) throws FileNotFoundException, IOException {
	String inputFile = "hut.png";
	new PNGReader(inputFile).read();
    }

    private PNGReader(String inputPath) {
	this.inputPath = inputPath;
	this.current = 0;
    }

    private void read() throws FileNotFoundException, IOException {
	System.out.printf("Reading %s...\n", inputPath);
	try (var f = new FileInputStream(inputPath)) {
	    // Signature
	    expect(f, new int[]{ 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A });
	    Chunk headerChunk = readChunk(f);
	    assertTrue (headerChunk.type().equals("IHDR"), "First chunk must be of type IHDR");
	    ImageHeader header = processIHDRChunk(headerChunk);
	    System.out.println("---------- IMAGE HEADER -------------");
	    System.out.println(header);
	    System.out.println("-------------------------------------");
	    while (true) {
		Chunk chunk = readChunk(f);
		if (chunk == null) {
		    break;
		}
		process(chunk);
	    }
	    System.out.printf("cursor position: %d\n", this.current);
	}
    }

    private void process(Chunk chunk) {
	switch (chunk.type()) {
	case "IHDR": processIHDRChunk(chunk); break;
	case "pHYs": processpHYsChunk(chunk); break;
	default: throw new IllegalArgumentException("Chunk type " + chunk.type() + " is not supported");
	}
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
	// System.out.printf("(%d x %d) [ bit-depth: %d, color-type: %d, compression-method: %d, filter-method: %d, interlace-method: %d]\n", width, height, bitDepth, colorType, compressionMethod, filterMethod, interlaceMethod);
    }

    private void processpHYsChunk(Chunk chunk) {
	
    }

    private void assertTrue(boolean assertion) {
	assertTrue(assertion, "Assertion failed");
    }
    
    private void assertTrue(boolean assertion, String message) {
	if (!assertion) {
	    throw new IllegalArgumentException(message);
	}
    }

    // Returns false if nothing remains to read
    private Chunk readChunk(InputStream is) throws IOException {
	int chunkLen = readInt(is);
	if (chunkLen == -1) {
	    return null;
	}
	String chunkType = readString(is, 4);
	byte[] chunkBuf = new byte[chunkLen];
	if (is.read(chunkBuf) != chunkLen) {
	    throw new RuntimeException(String.format("Expected %d bytes at offset %d", chunkLen, this.current));
	}
	this.current += chunkBuf.length;
	byte[] chunkChecksum = new byte[4];
	if (is.read(chunkChecksum) != 4) {
	    throw new RuntimeException(String.format("Expected %d bytes at offset %d", chunkChecksum.length, this.current));
	}
	this.current += chunkChecksum.length;
	return new Chunk(chunkType, chunkBuf, chunkChecksum);
    }

    private int readInt(InputStream is) throws IOException {
	byte[] lenBuf = new byte[4];
	int res = is.read(lenBuf);
	if (res == -1) {
	    return -1;
	}
	if (res != 4) {
	    throw new RuntimeException(String.format("Expected 4 bytes at offset %d", this.current));
	}
	this.current += 4;
	int len = toInt(lenBuf);
	if (len < 0) {
	    throw new RuntimeException(String.format("Negative chunkLen detected: %d. Bytes: %s", len, Arrays.toString(lenBuf)));
	}
	return len;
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

    private String readString(InputStream is, int len) throws IOException {
	if (len <= 0) {
	    return "";
	}
	byte[] buf = new byte[len];
	if (is.read(buf) != len) {
	    throw new RuntimeException(String.format("Expected 4 bytes at offset %d", this.current));
	}
	this.current += len;
	return new String(buf);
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

    private void expect(InputStream is, byte[] expected) throws IOException{
	if (expected == null || expected.length == 0) {
	    return;
	}
	byte[] buf = new byte[expected.length];
	is.read(buf);
	assertSame(expected, buf);
    }

    private void assertSame(byte[] expected, byte[] actual) {
	for (int i = 0; i < expected.length; i++) {
	    if (expected[i] != actual[i]) {
		throw new IllegalArgumentException(String.format("Expected %2X at offset %d, but got %2X", expected[i], this.current, actual[i]));
	    }
	    ++this.current;
	}
    }
}

record Chunk(String type, byte[] data, byte[] checksum) {
    // TODO: Add validation (e.g. for checksum) xo
    @Override
	public String toString() {
	return String.format("{ \"len\": %d, \"type\": %s, \"checksum\": %s }", data.length, type, Arrays.toString(checksum));
    }
}

record ImageHeader(int width,
		   int height,
		   int bitDepth,
		   int colorType,
		   int compressionMethod,
		   int filterMethod,
		   int interlaceMethod) {
    // TODO: Add validations for image header
}

