public class PNGEncoder {
    private final RefImage ref;

    PNGEncoder(RefImage ref) {
        this.ref = ref;
    }

    byte[] encode() {
        // Convert RefImage into a PNGImage
        PNGImage pngImage = PNGImage.from(this.ref);
        System.out.println("pngImage: " + pngImage);
        return new byte[]{};
    }
}
