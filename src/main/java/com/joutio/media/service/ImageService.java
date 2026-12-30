package com.joutio.media.service;

import com.joutio.media.configuration.MediaProperties;
import com.joutio.media.valueobject.NormalizedImage;
import com.joutio.shared.exception.Problem;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpStatus;

/**
 * Vérifie puis réduit une image : JPEG ou PNG d'après le contenu, dimensions lues dans l'en-tête avant de décoder, réencodage
 * en PNG s'il y a de la transparence, sinon en JPEG. Les métadonnées sont perdues.
 */
@Service
class ImageService {

    private static final Set<String> ACCEPTED = Set.of("jpeg", "jpg", "png");

    private final MediaProperties properties;
    /** Une image décodée tient toute entière en mémoire : au-delà de ce nombre, les envois attendent. */
    final Semaphore decoding;

    ImageService(MediaProperties properties) {
        this.properties = properties;
        this.decoding = new Semaphore(properties.maxConcurrentDecodes(), true);
    }

    NormalizedImage normalize(byte[] content) {
        decoding.acquireUninterruptibly();
        try {
            return reduce(content);
        } finally {
            decoding.release();
        }
    }

    private NormalizedImage reduce(byte[] content) {
        BufferedImage image = scale(decode(content));
        boolean transparent = image.getColorModel().hasAlpha();
        byte[] encoded = transparent ? png(image) : jpeg(image);
        return new NormalizedImage(encoded, transparent ? NormalizedImage.PNG : NormalizedImage.JPEG, image.getWidth(), image.getHeight(),
                sha256(encoded));
    }

    private BufferedImage decode(byte[] content) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw unsupportedFormat();
            }
            ImageReader reader = readers.next();
            try {
                if (!ACCEPTED.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw unsupportedFormat();
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > properties.maxInputDimension() || height > properties.maxInputDimension()
                        || (long) width * height > properties.maxPixels()) {
                    throw invalidImage("Inadmissible dimensions (" + width + "x" + height + ")");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (Problem refused) {
            throw refused;
        } catch (IOException | RuntimeException unreadable) {
            // Un fichier abîmé fait aussi échouer le décodeur par une erreur non vérifiée.
            throw invalidImage("Unreadable image");
        }
    }

    /** Par moitiés successives, plus net qu'une réduction d'un seul coup. Jamais d'agrandissement. */
    private BufferedImage scale(BufferedImage source) {
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        int width = source.getWidth();
        int height = source.getHeight();
        double ratio = Math.min(1, (double) properties.maxDimension() / Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * ratio));
        int targetHeight = Math.max(1, (int) Math.round(height * ratio));
        if (ratio == 1) {
            return source;
        }
        BufferedImage current = source;
        while (current.getWidth() / 2 >= targetWidth && current.getHeight() / 2 >= targetHeight) {
            current = draw(current, Math.max(targetWidth, current.getWidth() / 2), Math.max(targetHeight, current.getHeight() / 2), type);
        }
        return draw(current, targetWidth, targetHeight, type);
    }

    private static BufferedImage draw(BufferedImage source, int width, int height, int type) {
        BufferedImage target = new BufferedImage(width, height, type);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private static byte[] png(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        return write(writer, new IIOImage(image, null, null), null);
    }

    private byte[] jpeg(BufferedImage image) {
        BufferedImage opaque = image.getType() == BufferedImage.TYPE_INT_RGB
                ? image
                : draw(image, image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam parameters = writer.getDefaultWriteParam();
        parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parameters.setCompressionQuality(properties.jpegQuality());
        return write(writer, new IIOImage(opaque, null, null), parameters);
    }

    private static byte[] write(ImageWriter writer, IIOImage image, ImageWriteParam parameters) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            writer.write(null, image, parameters);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Problem unsupportedFormat() {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:media:unsupportedFormat", "Only JPEG and PNG images are supported");
    }

    private static Problem invalidImage(String detail) {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:media:invalidImage", detail);
    }
}
