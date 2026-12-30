package com.joutio.media.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.media.Images;
import com.joutio.media.configuration.MediaProperties;
import com.joutio.media.valueobject.NormalizedImage;
import java.awt.Color;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class ImageServiceTests {

    final ImageService images = new ImageService(new Binder(new MapConfigurationPropertySource())
            .bindOrCreate("joutio.media", MediaProperties.class));

    void refuses(byte[] content, String code) {
        assertThatThrownBy(() -> images.normalize(content)).hasMessageContaining("urn:joutio:media:" + code);
    }

    @Test
    void aLargeImageIsReduced() {
        NormalizedImage image = images.normalize(Images.png(4000, 2000, Color.BLUE));
        assertThat(image.width()).isEqualTo(1600);
        assertThat(image.height()).isEqualTo(800);
        assertThat(image.contentType()).isEqualTo("image/jpeg");
        assertThat(Images.read(image.content()).getWidth()).isEqualTo(1600);
        assertThat(image.objectKey()).isEqualTo("uploads/" + image.sha256().substring(0, 16) + ".jpg");
    }

    @Test
    void aSmallImageKeepsItsSize() {
        NormalizedImage image = images.normalize(Images.jpeg(30, 20, Color.BLUE));
        assertThat(image.width()).isEqualTo(30);
        assertThat(image.height()).isEqualTo(20);
    }

    @Test
    void transparencyStaysPng() {
        NormalizedImage image = images.normalize(Images.transparentPng(2000, 100));
        assertThat(image.contentType()).isEqualTo("image/png");
        assertThat(image.objectKey()).endsWith(".png");
        assertThat(Images.read(image.content()).getColorModel().hasAlpha()).isTrue();
    }

    @Test
    void theSameContentGetsTheSameKey() {
        assertThat(images.normalize(Images.png(10, 10, Color.RED)).objectKey())
                .isEqualTo(images.normalize(Images.png(10, 10, Color.RED)).objectKey());
    }

    @Test
    void onlyJpegAndPngAreRead() {
        refuses(Images.gif(), "unsupportedFormat");
        refuses("<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(), "unsupportedFormat");
    }

    @Test
    void aTruncatedImageIsInvalid() {
        refuses(java.util.Arrays.copyOf(Images.png(100, 100, Color.RED), 40), "invalidImage");
    }

    @Test
    void aSideOrAPixelCountBeyondTheLimitsIsRefused() {
        refuses(Images.claiming(8001, 1), "invalidImage");
        refuses(Images.claiming(7000, 7000), "invalidImage");
    }

    @Test
    void aHugeImageIsRefusedBeforeBeingDecoded() {
        assertThatThrownBy(() -> images.normalize(Images.claiming(30_000, 30_000))).hasMessageContaining("30000x30000");
    }

    /** 40 millions de pixels prennent des centaines de Mo : quelques décodages à la fois, les autres attendent. */
    @Test
    void onlyAFewImagesAreDecodedAtOnce() throws Exception {
        byte[] image = Images.png(10, 10, Color.RED);
        images.decoding.acquire(2);
        var third = new FutureTask<>(() -> images.normalize(image));
        Thread.ofVirtual().start(third);
        assertThatThrownBy(() -> third.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
        images.decoding.release(2);
        assertThat(third.get(5, TimeUnit.SECONDS).width()).isEqualTo(10);
        assertThat(images.decoding.availablePermits()).isEqualTo(2);
    }
}
