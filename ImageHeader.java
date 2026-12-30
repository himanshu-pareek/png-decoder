import java.io.*;
import java.util.Arrays;

enum ColorType {
    RGB,
    RGBA
}

record ImageHeader(
    int width,
    int height,
    ColorType colorType,
    byte[] bitDepth
) {
    byte[] toBytes() {
        byte[] res = new byte[13];
        Util.putInt(res, width, 0, 4);
        Util.putInt(res, height, 4, 8);
        res[8] = (byte) colorType.ordinal();
        for (int i = 0; i < 3; i++) {
            res[9 + i] = bitDepth[i];
        }
        if (colorType == ColorType.RGBA) {
            res[12] = bitDepth[3];
        } else {
            res[12] = 0;
        }
        return res;
    }

    static ImageHeader from(InputStream is) throws IOException {
        Util.expect(is, "IMG\r\n".getBytes());
        int width = Util.readInt(is, 4);
        int height = Util.readInt(is, 4);
        ColorType colorType = Util.readInt(is, 1) == 0 ? ColorType.RGB : ColorType.RGBA;
        byte[] bitDepth = Util.readBytes(is, 4);
        return new ImageHeader(width, height, colorType, bitDepth);
    }

    @Override public String toString() {
        return String.format("{ width: %d, height: %d, colorType: %s, bitDepth: %s }", width, height, colorType.name(), Arrays.toString(bitDepth));
    }

    int getMaxAlpha() {
        return Util.maxValueForBits(bitDepth[3]);
    }
}
