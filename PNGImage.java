enum PNGColorType {
    GRAY(0),
    GRAY_ALPHA(2),
    INDEXED(3),
    RGB(4),
    RGBA(6);
    
    private final int value;

    PNGColorType(int value) {
        this.value = value;
    }

    int getValue() {
        return value;
    }
}

class PNGImage {
    private RefImage ref;
    private PNGColorType colorType;

    PNGImage (RefImage ref) {
        this.ref = ref;
        this.colorType = ref.getHeader().colorType() == ColorType.RGB ? PNGColorType.RGB : PNGColorType.RGBA;
    }
    
    static PNGImage from(RefImage ref) {
        PNGImage png = new PNGImage(ref);
        png.separateAlpha();
        return png;
    }

    private void separateAlpha() {
        if (this.colorType == PNGColorType.RGB) {
            return;
        }
        ImageHeader refHeader = this.ref.getHeader();
        int maxAlpha = refHeader.getMaxAlpha();
        for (int y = 0; y < refHeader.height(); ++y) {
            for (int x = 0; x < refHeader.width(); ++x) {
                var pixel = this.ref.getPixel(y, x);
                if (pixel.a() != maxAlpha) {
                    return;
                }
            }
        }
        this.colorType = PNGColorType.RGB;
    }

    @Override public String toString() {
        return String.format("{ colorType: %s }", colorType.toString());
    }
}
