public record PixelData(PixelPosition position, PixelColor color) {}

record PixelPosition(int x, int y) {}

record PixelColor(int r, int g, int b, int a) {}
