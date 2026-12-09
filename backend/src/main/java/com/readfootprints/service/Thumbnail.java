package com.readfootprints.service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

/**
 * 書封縮圖（2026-12-09 願望清單用）：縮到寬 120px 的 JPEG data URL，只有幾 KB，清單一次抓很多本也不重。
 * 跟 SpineColor 一樣只認 ImageIO 讀得了的格式；讀不了（例如 WebP）回空字串，前端改顯示色塊。
 */
public final class Thumbnail {

    static final int WIDTH = 120;
    private static final float QUALITY = 0.8f;

    private Thumbnail() {}

    /** @return data:image/jpeg;base64,...；沒有書封回 null；讀不了回 ""（代表試過了，不用再試） */
    public static String of(String cover) {
        if (cover == null || cover.isEmpty()) return null;
        try {
            byte[] bytes = Base64.getMimeDecoder().decode(cover.substring(cover.indexOf(',') + 1));
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
            if (source == null) return "";
            int width = Math.min(WIDTH, source.getWidth());
            int height = Math.max(1, Math.round((float) source.getHeight() * width / source.getWidth()));
            BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(java.awt.Color.WHITE); // 透明 PNG 墊白底
            g.fillRect(0, 0, width, height);
            g.drawImage(source, 0, 0, width, height, null);
            g.dispose();
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg(scaled));
        } catch (IllegalArgumentException | IOException e) {
            return "";
        }
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
