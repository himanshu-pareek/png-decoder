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
}
