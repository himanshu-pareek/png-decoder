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

  int scanlineLength() {
    if (interlaceMethod == 0) {
      return (int) Math.ceil(
          (width * samplesPerPixel() * bitDepth) / 8.0
      );
    }
    throw new RuntimeException(
        "Unsupported interlace method: " + interlaceMethod
    );
  }

  int filteredScanlineLength() {
    return 1 + scanlineLength();
  }

  int samplesPerPixel() {
    return switch (colorType) {
      case 0 -> 1;
      case 2 -> 3;
      case 3 -> 1;
      case 4 -> 2;
      case 6 -> 4;
      default -> throw new RuntimeException(
          "Unsupported colorType: " + colorType
      );
    };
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
