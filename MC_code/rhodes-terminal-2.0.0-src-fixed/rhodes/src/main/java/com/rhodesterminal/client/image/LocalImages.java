package com.rhodesterminal.client.image;

import com.rhodesterminal.RhodesTerminal;
import com.rhodesterminal.common.Limits;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** 选择本地图片（系统文件对话框 / 拖拽），并压缩成适合上传的 PNG 或 JPEG。 */
public final class LocalImages {
    private LocalImages() {}

    public record Prepared(byte[] bytes, String hash) {}

    private static final String[] PATTERNS = {"*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.PNG", "*.JPG", "*.JPEG"};
    private static final long MAX_SOURCE_BYTES = 64L * 1024 * 1024;
    private static volatile boolean dialogOpen;
    private static String lastDir = System.getProperty("user.home", "");

    public static boolean dialogOpen() {
        return dialogOpen;
    }

    /**
     * 打开系统的文件选择框。Windows/Linux 在后台线程打开（游戏不会卡住），
     * macOS 要求在主线程打开。结果回到游戏主线程调用 callback（取消时是空列表）。
     */
    public static void pick(String title, boolean multiple, Consumer<List<Path>> callback) {
        if (dialogOpen) return;
        dialogOpen = true;
        Minecraft mc = Minecraft.getInstance();
        Runnable task = () -> {
            List<Path> out = new ArrayList<>();
            try {
                String result;
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer filters = stack.mallocPointer(PATTERNS.length);
                    for (String p : PATTERNS) filters.put(stack.UTF8(p));
                    filters.flip();
                    String start = lastDir.isEmpty() ? "" : lastDir + java.io.File.separator;
                    result = TinyFileDialogs.tinyfd_openFileDialog(title, start, filters, "Images", multiple);
                }
                if (result != null && !result.isEmpty()) {
                    for (String s : result.split("\\|")) {
                        if (!s.isBlank()) out.add(Paths.get(s));
                    }
                    if (!out.isEmpty() && out.get(0).getParent() != null) lastDir = out.get(0).getParent().toString();
                }
            } catch (Throwable t) {
                RhodesTerminal.LOGGER.warn("[RhodesTerminal] file dialog failed: {}", t.toString());
            } finally {
                mc.execute(() -> {
                    dialogOpen = false;
                    callback.accept(out);
                });
            }
        };
        if (Util.getPlatform() == Util.OS.OSX) {
            task.run();
        } else {
            Thread t = new Thread(task, "RhodesTerminal-FileDialog");
            t.setDaemon(true);
            t.start();
        }
    }

    public static boolean looksLikeImage(Path p) {
        String n = p.getFileName().toString().toLowerCase();
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".bmp") || n.endsWith(".gif");
    }

    /**
     * 在后台线程读取并压缩图片。
     * avatar=true：居中裁成正方形，最大 256×256。否则长边最大 1600。
     * 有透明像素用 PNG，否则用 JPEG；超过 maxBytes 会逐步降低质量/尺寸。
     */
    public static CompletableFuture<Prepared> prepare(Path file, boolean avatar, int maxBytes) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (!Files.isRegularFile(file)) throw new IOException("not a file");
                if (Files.size(file) > MAX_SOURCE_BYTES) throw new IOException("file too large");
                BufferedImage src = ImageOps.decode(Files.readAllBytes(file));
                boolean alpha = ImageOps.hasTransparency(src);
                BufferedImage img = avatar ? ImageOps.squareCrop(src, 256, alpha) : ImageOps.fit(src, 1600, alpha);

                float quality = 0.9f;
                for (int attempt = 0; attempt < 12; attempt++) {
                    byte[] out = alpha ? ImageOps.png(img) : ImageOps.jpeg(img, quality);
                    if (out.length <= maxBytes) return new Prepared(out, Limits.sha1(out));
                    if (!alpha && quality > 0.65f) {
                        quality -= 0.1f;
                    } else {
                        img = ImageOps.scale(img, Math.round(img.getWidth() * 0.8f), Math.round(img.getHeight() * 0.8f), alpha);
                    }
                }
                throw new IOException("cannot compress below limit");
            } catch (IOException e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        }, Util.backgroundExecutor());
    }
}
