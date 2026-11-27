package com.inkgrid.util;

import com.inkgrid.ui.IconFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates InkGrid.png and a multi-resolution Windows InkGrid.ico file
 * from the vector-rendered IconFactory logo for jpackage / Launch4j / Inno Setup.
 */
public class IconExporter {

    public static void main(String[] args) throws IOException {
        Path outputDir = Paths.get(args.length > 0 ? args[0] : "assets");
        Files.createDirectories(outputDir);

        Path pngPath = outputDir.resolve("InkGrid.png");
        BufferedImage png256 = IconFactory.createAppIcon(256);
        ImageIO.write(png256, "png", pngPath.toFile());

        Path icoPath = outputDir.resolve("InkGrid.ico");
        writeWindowsIco(icoPath);

        System.out.println("Exported logo PNG: " + pngPath.toAbsolutePath());
        System.out.println("Exported Windows ICO: " + icoPath.toAbsolutePath());
    }

    private static void writeWindowsIco(Path icoPath) throws IOException {
        int[] dibSizes = {16, 32, 48};
        List<byte[]> frames = new ArrayList<>();
        List<Integer> frameSizes = new ArrayList<>();

        for (int size : dibSizes) {
            frames.add(encode32BitDibFrame(IconFactory.createAppIcon(size)));
            frameSizes.add(size);
        }

        // 256x256 PNG frame (standard Windows Vista+ ICO format)
        ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
        ImageIO.write(IconFactory.createAppIcon(256), "png", pngOut);
        frames.add(pngOut.toByteArray());
        frameSizes.add(256);

        int count = frames.size();
        int headerSize = 6 + count * 16;
        int totalSize = headerSize;
        for (byte[] data : frames) {
            totalSize += data.length;
        }

        ByteBuffer buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        // ICONDIR
        buf.putShort((short) 0);     // Reserved
        buf.putShort((short) 1);     // Type 1 = ICO
        buf.putShort((short) count); // Image count

        int offset = headerSize;
        for (int i = 0; i < count; i++) {
            int dim = frameSizes.get(i);
            byte[] data = frames.get(i);
            buf.put((byte) (dim >= 256 ? 0 : dim)); // Width (0 represents 256)
            buf.put((byte) (dim >= 256 ? 0 : dim)); // Height
            buf.put((byte) 0);                      // Color count
            buf.put((byte) 0);                      // Reserved
            buf.putShort((short) 1);                // Color planes
            buf.putShort((short) 32);               // Bits per pixel
            buf.putInt(data.length);                // Size in bytes
            buf.putInt(offset);                     // Offset from start of file
            offset += data.length;
        }

        for (byte[] data : frames) {
            buf.put(data);
        }

        Files.write(icoPath, buf.array());
    }

    private static byte[] encode32BitDibFrame(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int xorBytes = w * h * 4;
        int andRowBytes = ((w + 31) / 32) * 4;
        int andBytes = andRowBytes * h;

        ByteBuffer dib = ByteBuffer.allocate(40 + xorBytes + andBytes).order(ByteOrder.LITTLE_ENDIAN);
        // BITMAPINFOHEADER (40 bytes)
        dib.putInt(40);
        dib.putInt(w);
        dib.putInt(h * 2); // Doubled height for XOR + AND masks
        dib.putShort((short) 1);
        dib.putShort((short) 32);
        dib.putInt(0); // BI_RGB
        dib.putInt(xorBytes);
        dib.putInt(0);
        dib.putInt(0);
        dib.putInt(0);
        dib.putInt(0);

        // Pixel data bottom-up in BGRA order
        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                dib.put((byte) (argb & 0xFF));         // B
                dib.put((byte) ((argb >> 8) & 0xFF));  // G
                dib.put((byte) ((argb >> 16) & 0xFF)); // R
                dib.put((byte) ((argb >> 24) & 0xFF)); // A
            }
        }

        // AND mask (all zeros; alpha channel controls transparency)
        for (int i = 0; i < andBytes; i++) {
            dib.put((byte) 0);
        }

        return dib.array();
    }
}
