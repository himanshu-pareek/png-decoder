public record PNGImageHeader(
    int width,
    int height,
    int bitDepth,
    int colorType,
    int compressionMethod,
    int filterMethod,
    int interlaceMethod
) {
  // TODO: Add validations for image header

    public PNGImageHeader {
        Util.assertTrue(bitDepth == 8 || bitDepth == 1, "Unsupported bitDepth: " + bitDepth);
        Util.assertTrue(colorType == 2 || colorType == 6 || colorType == 3, "Unsupported colorType: " + colorType);
        Util.assertTrue(compressionMethod == 0, "Unsupported compressionMethod: " + compressionMethod);
        Util.assertTrue(filterMethod == 0, "Unsupported filterMethod: " + filterMethod);
        Util.assertTrue(interlaceMethod == 0, "Unsupported interlaceMethod: " + interlaceMethod);

        Util.assertTrue(colorType != 3 || bitDepth <= 8);
    }

  int scanlineLength() {
    if (interlaceMethod == 0) {
        return (int) Math.ceil(
            width * samplesPerPixel() * bitDepth / 8.0
        );
    }
    throw new RuntimeException(
        "Unsupported interlace method: " + interlaceMethod
    );
  }

  int filteredScanlineLength() {
    return 1 + scanlineLength();
  }

  int scanlineDiff() {
      if (bitDepth < 8) {
          return 1;
      }
      return bytesPerPixel();
  }

  int samplesPerPixel() {
      return switch (colorType) {
          case 0 -> 1; // GRAYSCALE
          case 2 -> 3; // RGB
          case 3 -> 1; // INDEXED
          case 4 -> 2; // GRAYSCALE_ALPHA
          case 6 -> 4; // RGBA
          default -> throw new RuntimeException(
              "Unsupported colorType: " + colorType
          );
      };
  }

  int bytesPerPixel() {
      return samplesPerPixel() * (int) Math.ceil(bitDepth / 8.0);
  }

  ImageHeader forReference() {
      return new ImageHeader(
          width,
          height,
          ColorType.RGBA,
          new byte[]{(byte) bitDepth, (byte) bitDepth, (byte) bitDepth, (byte) bitDepth}
      );
  }
}
