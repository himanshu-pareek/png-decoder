enum ColorType {
    RGB,
    RGBA
}

record ImageHeader(
    int width,
    int height,
    int[] bitDepth,
    ColorType colorType
) {}
