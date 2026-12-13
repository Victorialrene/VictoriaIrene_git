package com.rhodesterminal.client.image;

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
import java.util.Iterator;

/** 纯 Java 的图片解码/缩放/编码（javax.imageio），在后台线程使用，不涉及 OpenGL。 */
public final class ImageOps {
    private ImageOps() {}

    public static BufferedImage decode(byte[] bytes) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
        if (img == null) throw new IOException("unsupported image format");
        return img;
    }

    /** 高质量缩放：每次最多缩一半，最后一步双线性。 */
    public static BufferedImage scale(BufferedImage src, int tw, int th, boolean alpha) {
        tw = Math.max(1, tw);
        th = Math.max(1, th);
        int type = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage cur = src;
        int cw = src.getWidth(), ch = src.getHeight();
        if (cw == tw && ch == th && src.getType() == type) return src;
        do {
            int nw = Math.max(tw, cw / 2), nh = Math.max(th, ch / 2);
            if (cw <= tw * 2 && ch <= th * 2) { nw = tw; nh = th; }
            BufferedImage next = new BufferedImage(nw, nh, type);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            if (!alpha) { g.setColor(java.awt.Color.WHITE); g.fillRect(0, 0, nw, nh); }
            g.drawImage(cur, 0, 0, nw, nh, null);
            g.dispose();
            cur = next;
            cw = nw;
            ch = nh;
        } while (cw != tw || ch != th);
        return cur;
    }

    /** 长边不超过 maxEdge 的缩放（不放大）。 */
    public static BufferedImage fit(BufferedImage src, int maxEdge, boolean alpha) {
        int w = src.getWidth(), h = src.getHeight();
        float s = Math.min(1f, maxEdge / (float) Math.max(w, h));
        return scale(src, Math.round(w * s), Math.round(h * s), alpha);
    }

    /** 居中裁成正方形再缩放到 size。 */
    public static BufferedImage squareCrop(BufferedImage src, int size, boolean alpha) {
        int w = src.getWidth(), h = src.getHeight(), m = Math.min(w, h);
        BufferedImage sub = src.getSubimage((w - m) / 2, (h - m) / 2, m, m);
        return scale(sub, Math.min(size, m), Math.min(size, m), alpha);
    }

    /** 居中裁成正方形并缩放到恰好 size×size（小图会放大）。 */
    public static BufferedImage squareExact(BufferedImage src, int size, boolean alpha) {
        int w = src.getWidth(), h = src.getHeight(), m = Math.min(w, h);
        return scale(src.getSubimage((w - m) / 2, (h - m) / 2, m, m), size, size, alpha);
    }

    /** 图片是否真的有透明像素。 */
    public static boolean hasTransparency(BufferedImage img) {
        if (!img.getColorModel().hasAlpha()) return false;
        int w = img.getWidth(), h = img.getHeight();
        int step = Math.max(1, (w * h) / 250_000);
        int[] row = new int[w];
        for (int y = 0; y < h; y += step) {
            img.getRGB(0, y, w, 1, row, 0, w);
            for (int x = 0; x < w; x++) if ((row[x] >>> 24) < 250) return true;
        }
        return false;
    }

    public static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(img, "png", out)) throw new IOException("no png writer");
        return out.toByteArray();
    }

    public static byte[] jpeg(BufferedImage rgb, float quality) throws IOException {
        Iterator<ImageWriter> it = ImageIO.getImageWritersByFormatName("jpeg");
        if (!it.hasNext()) throw new IOException("no jpeg writer");
        ImageWriter w = it.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            w.setOutput(ios);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            w.write(null, new IIOImage(rgb, null, null), p);
        } finally {
            w.dispose();
        }
        return out.toByteArray();
    }

    /** 转成 ARGB 像素数组。 */
    public static int[] argb(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        return img.getRGB(0, 0, w, h, null, 0, w);
    }

    /** 给正方形 ARGB 像素加圆形抗锯齿遮罩（只改 alpha，颜色保留，线性过滤时边缘不会发黑）。 */
    public static void circleMask(int[] px, int size) {
        float c = (size - 1) / 2f, r = size / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c));
                float a = Math.max(0f, Math.min(1f, r - d - 0.25f));
                int i = y * size + x;
                int oa = px[i] >>> 24;
                px[i] = (Math.round(oa * a) << 24) | (px[i] & 0xFFFFFF);
            }
        }
    }
}
