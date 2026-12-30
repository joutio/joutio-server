package com.joutio.media;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;

/** Des images fabriquées pour les tests. */
public final class Images {

    private Images() {}

    public static byte[] png(int width, int height, Color color) {
        return written("png", BufferedImage.TYPE_INT_RGB, width, height, color);
    }

    public static byte[] transparentPng(int width, int height) {
        return written("png", BufferedImage.TYPE_INT_ARGB, width, height, new Color(200, 0, 0, 80));
    }

    public static byte[] jpeg(int width, int height, Color color) {
        return written("jpg", BufferedImage.TYPE_INT_RGB, width, height, color);
    }

    public static byte[] gif() {
        return written("gif", BufferedImage.TYPE_INT_RGB, 4, 4, Color.RED);
    }

    /** Un petit PNG dont l'en-tête annonce d'autres dimensions. */
    public static byte[] claiming(int width, int height) {
        byte[] png = png(1, 1, Color.RED);
        // Signature (8), longueur et type de IHDR (8), puis largeur, hauteur, cinq octets et le CRC.
        ByteBuffer.wrap(png).putInt(16, width).putInt(20, height);
        CRC32 crc = new CRC32();
        crc.update(png, 12, 17);
        ByteBuffer.wrap(png).putInt(29, (int) crc.getValue());
        return png;
    }

    public static BufferedImage read(byte[] content) {
        try {
            return ImageIO.read(new ByteArrayInputStream(content));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static byte[] written(String format, int type, int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(color);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, format, bytes);
            return bytes.toByteArray();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
