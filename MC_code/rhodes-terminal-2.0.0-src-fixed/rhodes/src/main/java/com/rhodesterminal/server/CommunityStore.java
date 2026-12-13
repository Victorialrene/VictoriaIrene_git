package com.rhodesterminal.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.rhodesterminal.RhodesTerminal;
import com.rhodesterminal.common.Limits;
import com.rhodesterminal.server.Model.PostData;
import com.rhodesterminal.server.Model.ProfileData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * 服务端的社区数据，全部以普通文件保存在 <存档>/rhodesterminal/ 下：
 * <pre>
 * rhodesterminal/
 *   config.json        配置
 *   profiles.json      所有玩家档案（UUID → 名字、头像哈希）
 *   posts/<id>.json    每条动态一个文件，评论和点赞也在里面
 *   images/<哈希>.png|jpg 上传的图片和头像（按内容哈希去重）
 * </pre>
 * 内存里保留一份完整数据，修改后由后台单线程写回磁盘（先写临时文件再替换，避免写一半崩溃导致损坏）。
 * 服主手动改了文件后，执行 /rhodesterminal reload 重新读取。
 */
public final class CommunityStore {
    private static CommunityStore INSTANCE;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Type PROFILES_TYPE = new TypeToken<LinkedHashMap<String, ProfileData>>() {}.getType();

    private final Path root, postsDir, imagesDir;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RhodesTerminal-IO");
        t.setDaemon(true);
        return t;
    });

    private StoreConfig config = new StoreConfig();
    private final Map<UUID, ProfileData> profiles = new LinkedHashMap<>();
    private final Map<String, PostData> posts = new HashMap<>();
    /** 图片哈希 → 扩展名 */
    private final Map<String, String> images = new HashMap<>();

    private CommunityStore(Path root) {
        this.root = root;
        this.postsDir = root.resolve("posts");
        this.imagesDir = root.resolve("images");
    }

    public static CommunityStore get() {
        return INSTANCE;
    }

    public static void start(MinecraftServer server) {
        Path worldRoot = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        CommunityStore store = new CommunityStore(worldRoot.resolve(RhodesTerminal.MODID));
        store.loadAll();
        store.importLegacy(worldRoot.resolve("data").resolve("rhodesterminal_accounts.dat"));
        INSTANCE = store;
        RhodesTerminal.LOGGER.info("[RhodesTerminal] data folder: {} ({} profiles, {} posts, {} images)",
                store.root, store.profiles.size(), store.posts.size(), store.images.size());
    }

    public static void stop() {
        CommunityStore s = INSTANCE;
        INSTANCE = null;
        if (s != null) {
            s.io.shutdown();
            try {
                s.io.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public Path root() { return root; }
    public StoreConfig config() { return config; }

    // ------------------------------------------------------------------ 读取

    /** 从磁盘重新读取全部数据（启动时和 /rhodesterminal reload）。 */
    public synchronized void loadAll() {
        try {
            Files.createDirectories(postsDir);
            Files.createDirectories(imagesDir);
        } catch (IOException e) {
            RhodesTerminal.LOGGER.error("[RhodesTerminal] cannot create data folder {}", root, e);
        }
        writeReadme();

        // 配置：读取后补全缺失字段写回
        Path cfgFile = root.resolve("config.json");
        StoreConfig cfg = null;
        if (Files.exists(cfgFile)) {
            try {
                cfg = GSON.fromJson(Files.readString(cfgFile, StandardCharsets.UTF_8), StoreConfig.class);
            } catch (Exception e) {
                RhodesTerminal.LOGGER.error("[RhodesTerminal] config.json is invalid, using defaults", e);
            }
        }
        if (cfg == null) cfg = new StoreConfig();
        cfg.clamp();
        config = cfg;
        writeNow(cfgFile, GSON.toJson(cfg));

        profiles.clear();
        Path pf = root.resolve("profiles.json");
        if (Files.exists(pf)) {
            try {
                Map<String, ProfileData> raw = GSON.fromJson(Files.readString(pf, StandardCharsets.UTF_8), PROFILES_TYPE);
                if (raw != null) raw.forEach((k, v) -> {
                    try {
                        if (v != null && v.name != null) {
                            if (v.avatar == null || !Limits.isHash(v.avatar)) v.avatar = "";
                            if (v.mcName == null) v.mcName = "";
                            profiles.put(UUID.fromString(k), v);
                        }
                    } catch (IllegalArgumentException ignored) {}
                });
            } catch (Exception e) {
                RhodesTerminal.LOGGER.error("[RhodesTerminal] profiles.json is invalid", e);
            }
        }

        posts.clear();
        try (Stream<Path> files = Files.list(postsDir)) {
            files.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                try {
                    PostData d = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), PostData.class);
                    if (d != null && d.id != null && !d.id.isEmpty() && d.author != null) {
                        d.normalize();
                        posts.put(d.id, d);
                    }
                } catch (Exception e) {
                    RhodesTerminal.LOGGER.warn("[RhodesTerminal] skipping broken post file {}: {}", p.getFileName(), e.toString());
                }
            });
        } catch (IOException e) {
            RhodesTerminal.LOGGER.error("[RhodesTerminal] cannot list posts", e);
        }

        images.clear();
        try (Stream<Path> files = Files.list(imagesDir)) {
            files.forEach(p -> {
                String n = p.getFileName().toString();
                int dot = n.lastIndexOf('.');
                if (dot == 40 && Limits.isHash(n.substring(0, 40))) images.put(n.substring(0, 40), n.substring(41));
            });
        } catch (IOException e) {
            RhodesTerminal.LOGGER.error("[RhodesTerminal] cannot list images", e);
        }
    }

    /** 旧版本（1.0）把账户存在 data/rhodesterminal_accounts.dat，这里只导入一次名字。 */
    private void importLegacy(Path dat) {
        if (!profiles.isEmpty() || !Files.exists(dat) || Files.exists(root.resolve("profiles.json"))) return;
        try {
            CompoundTag rootTag = NbtIo.readCompressed(dat, NbtAccounter.unlimitedHeap());
            CompoundTag data = rootTag.contains("data", Tag.TAG_COMPOUND) ? rootTag.getCompound("data") : rootTag;
            ListTag list = data.getList("accounts", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                if (!e.hasUUID("uuid")) continue;
                String name = e.getString("name").strip();
                if (!Limits.isValidName(name) || isNameTaken(name, null)) continue;
                ProfileData p = new ProfileData();
                p.name = name;
                p.createdAt = e.getLong("createdAt");
                profiles.put(e.getUUID("uuid"), p);
            }
            if (!profiles.isEmpty()) {
                saveProfiles();
                RhodesTerminal.LOGGER.info("[RhodesTerminal] imported {} profiles from the old version", profiles.size());
            }
        } catch (Exception e) {
            RhodesTerminal.LOGGER.warn("[RhodesTerminal] could not import old accounts: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ 档案

    public ProfileData profile(UUID id) { return profiles.get(id); }

    public Map<UUID, ProfileData> profiles() { return Collections.unmodifiableMap(profiles); }

    public boolean isNameTaken(String name, UUID except) {
        String key = name.strip().toLowerCase(Locale.ROOT);
        for (Map.Entry<UUID, ProfileData> e : profiles.entrySet()) {
            if (e.getKey().equals(except)) continue;
            if (e.getValue().name.toLowerCase(Locale.ROOT).equals(key)) return true;
        }
        return false;
    }

    public void putProfile(UUID id, ProfileData p) {
        profiles.put(id, p);
        saveProfiles();
    }

    private void saveProfiles() {
        Map<String, ProfileData> out = new LinkedHashMap<>();
        profiles.forEach((k, v) -> out.put(k.toString(), v));
        writeAsync(root.resolve("profiles.json"), GSON.toJson(out, PROFILES_TYPE));
    }

    // ------------------------------------------------------------------ 动态

    public PostData post(String id) { return posts.get(id); }

    public Collection<PostData> allPosts() { return Collections.unmodifiableCollection(posts.values()); }

    /** 最近 limit 条，从新到旧。 */
    public List<PostData> recentPosts(int limit) {
        return posts.values().stream()
                .sorted(Comparator.comparingLong((PostData p) -> p.createdAt).reversed().thenComparing(p -> p.id))
                .limit(limit)
                .toList();
    }

    public void putPost(PostData p) {
        posts.put(p.id, p);
        savePost(p);
    }

    public void savePost(PostData p) {
        writeAsync(postsDir.resolve(safeId(p.id) + ".json"), GSON.toJson(p));
    }

    public void removePost(String id) {
        if (posts.remove(id) != null) {
            Path f = postsDir.resolve(safeId(id) + ".json");
            io.execute(() -> {
                try {
                    Files.deleteIfExists(f);
                } catch (IOException e) {
                    RhodesTerminal.LOGGER.warn("[RhodesTerminal] cannot delete {}", f, e);
                }
            });
        }
    }

    public String newId() {
        String id;
        Random r = new Random();
        do {
            id = Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString(r.nextInt(36 * 36 * 36), 36);
        } while (posts.containsKey(id));
        return id;
    }

    private static String safeId(String id) {
        return id.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    // ------------------------------------------------------------------ 图片

    public boolean hasImage(String hash) {
        return images.containsKey(hash);
    }

    public Path imagePath(String hash) {
        String ext = images.get(hash);
        return ext == null ? null : imagesDir.resolve(hash + "." + ext);
    }

    /** 保存图片（同步写，图片只写一次，之后按哈希复用）。 */
    public boolean saveImage(String hash, String ext, byte[] data) {
        if (images.containsKey(hash)) return true;
        Path f = imagesDir.resolve(hash + "." + ext);
        try {
            Files.createDirectories(imagesDir);
            Path tmp = imagesDir.resolve(hash + ".tmp");
            Files.write(tmp, data);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            images.put(hash, ext);
            return true;
        } catch (IOException e) {
            RhodesTerminal.LOGGER.error("[RhodesTerminal] cannot save image {}", f, e);
            return false;
        }
    }

    /** 删除没有被任何动态或头像引用的图片，返回删除数量。只删除 10 分钟前的文件，避免误删正在发布中的图。 */
    public int cleanUnusedImages() {
        Set<String> used = new HashSet<>();
        for (ProfileData p : profiles.values()) used.add(p.avatar);
        for (PostData p : posts.values()) used.addAll(p.images);
        long cutoff = System.currentTimeMillis() - 10 * 60_000L;
        int removed = 0;
        for (Iterator<Map.Entry<String, String>> it = images.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, String> e = it.next();
            if (used.contains(e.getKey())) continue;
            Path f = imagesDir.resolve(e.getKey() + "." + e.getValue());
            try {
                if (Files.getLastModifiedTime(f).toMillis() > cutoff) continue;
                Files.deleteIfExists(f);
                it.remove();
                removed++;
            } catch (IOException ex) {
                RhodesTerminal.LOGGER.warn("[RhodesTerminal] cannot delete {}", f);
            }
        }
        return removed;
    }

    public int imageCount() { return images.size(); }

    // ------------------------------------------------------------------ 写文件

    private void writeAsync(Path file, String json) {
        io.execute(() -> writeNow(file, json));
    }

    private static void writeNow(Path file, String json) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            RhodesTerminal.LOGGER.error("[RhodesTerminal] cannot write {}", file, e);
        }
    }

    private void writeReadme() {
        Path f = root.resolve("README.txt");
        if (Files.exists(f)) return;
        writeNow(f, """
                Rhodes Terminal 社区数据文件夹
                ================================
                config.json      服务端配置（图片大小、每条动态图片数、字数、冷却时间等）
                profiles.json    玩家档案：UUID -> 名字 / 头像图片哈希 / MC 用户名
                posts/*.json     每条动态一个文件，包含正文、图片哈希、点赞列表和全部评论
                images/*         上传的图片和头像，文件名是内容的 SHA-1 哈希

                * 备份：直接复制整个文件夹即可。
                * 手动修改文件后，在游戏里执行 /rhodesterminal reload 重新加载（需要 OP）。
                * /rhodesterminal cleanimages 会删除没有被任何动态或头像使用的图片。
                * 删掉 posts 里的某个文件 = 删除那条动态。
                """);
    }
}
