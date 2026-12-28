import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

public class IMG2PNG {
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            usage("java IMG2PNG");
            System.exit(1);
        }
        convert(args[0], args[1]);
    }

    private static void convert(String input, String output) throws IOException {
        Util.consumeFile(input, is -> {
                try {
                    RefImage refImage = RefImage.from(is);
                    System.out.println("Ref Image: " + refImage);
                    byte[] pngBytes = new PNGEncoder(refImage).encode();
                    Path outputPath = Paths.get(output);
                    Files.write(
                        outputPath,
                        pngBytes,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE
                    );
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
    }

    private static void usage(String program) {
        System.out.printf("Usage: %s <input.img> <output.png>\n", program);
    }
}
