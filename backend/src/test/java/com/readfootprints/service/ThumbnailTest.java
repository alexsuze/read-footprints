package com.readfootprints.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThumbnailTest {

    private static String png(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static BufferedImage decode(String dataUrl) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1))));
    }

    @Test
    void scalesDownToWidth120KeepingRatio() throws Exception {
        String thumb = Thumbnail.of(png(600, 900));
        assertTrue(thumb.startsWith("data:image/jpeg;base64,"));
        BufferedImage img = decode(thumb);
        assertEquals(120, img.getWidth());
        assertEquals(180, img.getHeight());
    }

    @Test
    void smallImagesAreNotEnlarged() throws Exception {
        BufferedImage img = decode(Thumbnail.of(png(80, 100)));
        assertEquals(80, img.getWidth());
    }

    @Test
    void missingOrUnreadable() {
        assertNull(Thumbnail.of(null));
        assertNull(Thumbnail.of(""));
        assertEquals("", Thumbnail.of("data:image/webp;base64,UklGRg=="));
    }
}
