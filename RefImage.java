import java.io.InputStream;
import java.io.IOException;

class RefImage {
    private final ImageHeader header;
    private final PixelColor[][] data;

    RefImage(ImageHeader header) {
        this.header = header;
        this.data = new PixelColor[header.height()][header.width()];
    }

    void setPixel(int y, int x, PixelColor pixel) {
        this.data[y][x] = pixel;
    }

    PixelColor getPixel(int y, int x) {
        return this.data[y][x];
    }

    static RefImage from(InputStream is) throws IOException {
        ImageHeader header = ImageHeader.from(is);
        RefImage refImage = new RefImage(header);
        for (int y = 0; y < header.height(); ++y) {
            for (int x = 0; x < header.width(); ++x) {
                int r = Util.readInt(is, 1);
                int g = Util.readInt(is, 1);
                int b = Util.readInt(is, 1);
                int a = 255;
                if (refImage.header.colorType() == ColorType.RGBA) {
                    a = Util.readInt(is, 1);
                }
                refImage.setPixel(y, x, new PixelColor(r, g, b, a));
            }
        }
        return refImage;
    }

    @Override public String toString() {
        return String.format("{ header: %s, rows: %d, cols: %d }", header.toString(), data.length, data[0].length);
    }

    ImageHeader getHeader() {
        return this.header;
    }
}
