enum ColorType {
    RGB,
    RGBA
}

record ImageHeader(
    int width,
    int height,
    ColorType colorType,
    int[] bitDepth
) {}
