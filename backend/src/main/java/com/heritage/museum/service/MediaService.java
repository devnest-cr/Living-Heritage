package com.heritage.museum.service;

import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.heritage.museum.common.FileSignature;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.config.UploadProperties;
import com.heritage.museum.dto.MediaCheckView;
import com.heritage.museum.dto.MediaView;
import com.heritage.museum.dto.MergeRequest;
import com.heritage.museum.entity.MediaFile;
import com.heritage.museum.entity.MediaKind;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.exception.StorageException;
import com.heritage.museum.repository.MediaFileRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;

import jakarta.persistence.criteria.Predicate;
import net.coobird.thumbnailator.Thumbnails;

/**
 * 媒体上传：秒传检测、分片上传（支持断点续传）、合并后写入 MinIO，以及孤儿文件和过期分片的清理。
 * <p>
 * 分片临时存放在 app.upload.chunk-dir/&lt;md5&gt;/&lt;序号&gt;.part。同一个 MD5 的合并、删除串行执行。
 */
@Service
public class MediaService {

    private static final Logger log = LoggerFactory.getLogger(MediaService.class);

    /** 分片大小 5MB，前端按 check 接口返回的 chunkSize 切片 */
    public static final int CHUNK_SIZE = 5 * 1024 * 1024;
    /** 最大文件（视频 2GB）对应的分片数，用来限制分片序号 */
    private static final int MAX_CHUNKS = (int) ((Arrays.stream(MediaKind.values())
            .mapToLong(MediaKind::getMaxSize).max().orElse(0) + CHUNK_SIZE - 1) / CHUNK_SIZE);
    private static final Pattern MD5_PATTERN = Pattern.compile("^[0-9a-f]{32}$");
    private static final Pattern CHUNK_FILE = Pattern.compile("^(\\d+)\\.part$");
    private static final String MERGED_FILE = "merged.tmp";
    /** 缩略图最长边（像素） */
    private static final int THUMB_SIZE = 400;
    /** 超过这个像素数的图片不生成缩略图，避免解码时占用过多内存 */
    private static final long MAX_THUMB_PIXELS = 25_000_000L;
    private static final DateTimeFormatter KEY_MONTH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final int LOCK_STRIPES = 64;

    private final MediaFileRepository mediaFileRepository;
    private final UserRepository userRepository;
    private final MinioStorageService storage;
    private final TransactionTemplate tx;
    private final Path chunkRoot;
    private final ReentrantLock[] locks = new ReentrantLock[LOCK_STRIPES];

    public MediaService(MediaFileRepository mediaFileRepository, UserRepository userRepository,
            MinioStorageService storage, PlatformTransactionManager transactionManager, UploadProperties props) {
        this.mediaFileRepository = mediaFileRepository;
        this.userRepository = userRepository;
        this.storage = storage;
        this.tx = new TransactionTemplate(transactionManager);
        String dir = props.chunkDir() == null || props.chunkDir().isBlank() ? "./data/chunks" : props.chunkDir();
        this.chunkRoot = Path.of(dir).toAbsolutePath().normalize();
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new ReentrantLock();
        }
    }

    // ===================== 秒传检测 / 断点续传 =====================

    /**
     * 上传前调用：文件已存在则直接返回（秒传）；否则返回已上传且大小正确的分片序号，前端只补传缺少的。
     */
    @Transactional(readOnly = true)
    public MediaCheckView check(String md5, String filename, long size) {
        String key = normalizeMd5(md5);
        MediaKind kind = resolveKind(filename);
        checkSize(kind, size);
        int total = totalChunks(size);
        Optional<MediaFile> existing = mediaFileRepository.findByMd5(key);
        if (existing.isPresent()) {
            return MediaCheckView.hit(MediaView.from(existing.get(), null), CHUNK_SIZE, total);
        }
        return MediaCheckView.miss(CHUNK_SIZE, total, uploadedChunks(key, size, total));
    }

    /**
     * 保存一个分片。同一分片重复上传会覆盖；先写临时文件再改名，合并时不会读到写了一半的分片。
     */
    public void saveChunk(String md5, int index, MultipartFile file) {
        String key = normalizeMd5(md5);
        if (index < 0 || index >= MAX_CHUNKS) {
            throw BusinessException.badRequest("分片序号不正确");
        }
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("分片内容为空");
        }
        if (file.getSize() > CHUNK_SIZE) {
            throw BusinessException.badRequest("单个分片不能超过 " + humanSize(CHUNK_SIZE));
        }
        if (mediaFileRepository.findByMd5(key).isPresent()) {
            return; // 已有同样的文件，分片用不上了，合并时会直接秒传
        }
        Path dir = chunkDir(key);
        Path tmp = null;
        try {
            Files.createDirectories(dir);
            tmp = Files.createTempFile(dir, index + "-", ".tmp");
            file.transferTo(tmp);
            moveReplacing(tmp, dir.resolve(index + ".part"));
        } catch (IOException e) {
            throw new StorageException("保存分片失败", e);
        } finally {
            deleteQuietly(tmp);
        }
    }

    // ===================== 合并 =====================

    /**
     * 合并分片：校验 MD5 和文件头 → 图片读宽高、生成缩略图 → 写入 MinIO → 保存元数据。
     * 整个过程不开数据库事务，避免大文件 IO 期间一直占着连接。
     */
    public MediaView merge(MergeRequest req, CurrentUser user) {
        String key = normalizeMd5(req.md5());
        String filename = cleanFilename(req.filename());
        String ext = MediaKind.extensionOf(filename);
        MediaKind kind = resolveKind(filename);
        long size = req.size();
        checkSize(kind, size);
        int total = totalChunks(size);

        ReentrantLock lock = lockOf(key);
        lock.lock();
        try {
            Optional<MediaFile> existing = mediaFileRepository.findByMd5(key);
            if (existing.isPresent()) {
                deleteChunkDirQuietly(key);
                return MediaView.from(existing.get(), null);
            }
            List<Integer> missing = missingChunks(key, size, total);
            if (!missing.isEmpty()) {
                throw BusinessException.badRequest("还有 " + missing.size() + " 个分片没有上传完成，请继续上传");
            }
            Path merged = chunkDir(key).resolve(MERGED_FILE);
            try {
                return store(key, filename, ext, kind, size, total, merged, user);
            } finally {
                deleteQuietly(merged);
            }
        } catch (IOException e) {
            throw new StorageException("合并分片失败", e);
        } finally {
            lock.unlock();
        }
    }

    private MediaView store(String md5, String filename, String ext, MediaKind kind, long size, int total,
            Path merged, CurrentUser user) throws IOException {
        String actual = concatChunks(chunkDir(md5), total, merged);
        if (!actual.equals(md5)) {
            deleteChunkDirQuietly(md5);
            throw BusinessException.badRequest("文件校验失败（MD5 不一致），请重新上传");
        }
        if (!FileSignature.matches(ext, FileSignature.readHead(merged))) {
            deleteChunkDirQuietly(md5);
            throw BusinessException.badRequest("文件内容与扩展名 ." + ext + " 不符，请上传真实的" + kind.getLabel() + "文件");
        }
        ImageInfo image = kind == MediaKind.IMAGE ? readImage(merged, ext) : ImageInfo.NONE;

        String month = LocalDate.now().format(KEY_MONTH);
        String contentType = kind.contentTypeOf(ext);
        String objectKey = kind.getDir() + "/" + month + "/" + md5 + "." + ext;
        String thumbKey = image.thumbnail() == null ? null
                : "thumb/" + month + "/" + md5 + "." + image.thumbnailExt();
        storage.put(objectKey, merged, size, contentType);
        if (thumbKey != null) {
            storage.put(thumbKey, image.thumbnail(), MediaKind.IMAGE.contentTypeOf(image.thumbnailExt()));
        }

        MediaFile m = new MediaFile();
        m.setMd5(md5);
        m.setOriginalName(filename);
        m.setObjectKey(objectKey);
        m.setThumbnailKey(thumbKey);
        m.setKind(kind);
        m.setContentType(contentType);
        m.setSize(size);
        m.setWidth(image.width());
        m.setHeight(image.height());
        m.setUploader(userRepository.getReferenceById(user.id()));
        MediaFile saved;
        try {
            saved = mediaFileRepository.save(m);
        } catch (DataIntegrityViolationException e) {
            // 多实例部署时进程内的锁管不到：另一个实例刚保存了同一个文件，直接用它的记录
            Optional<MediaFile> other = mediaFileRepository.findByMd5(md5);
            if (other.isPresent()) {
                deleteChunkDirQuietly(md5);
                return MediaView.from(other.get(), null);
            }
            removeObjects(objectKey, thumbKey);
            throw e;
        } catch (RuntimeException e) {
            removeObjects(objectKey, thumbKey);
            throw e;
        }
        deleteChunkDirQuietly(md5);
        log.info("用户 {} 上传{} {}（md5={}, {} 字节）", user.username(), kind.getLabel(), filename, md5, size);
        return MediaView.from(saved, user.username());
    }

    // ===================== 媒体库 =====================

    /** 媒体库列表，按上传时间倒序；编辑之间共享同一个媒体库。 */
    @Transactional(readOnly = true)
    public PageResult<MediaView> list(MediaKind kind, String keyword, int page, int size) {
        String pattern = QueryHelper.containsPattern(keyword);
        Specification<MediaFile> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (kind != null) {
                ps.add(cb.equal(root.get("kind"), kind));
            }
            if (pattern != null) {
                ps.add(cb.like(cb.lower(root.<String>get("originalName")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<MediaFile> p = mediaFileRepository.findAll(spec,
                QueryHelper.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return PageResult.of(p, m -> MediaView.from(m, m.getUploader().getUsername()));
    }

    @Transactional(readOnly = true)
    public MediaView get(Long id) {
        MediaFile m = find(id);
        return MediaView.from(m, m.getUploader().getUsername());
    }

    public MediaFile find(Long id) {
        return mediaFileRepository.findById(id).orElseThrow(() -> BusinessException.notFound("文件不存在"));
    }

    /** 删除没有被引用的文件：管理员可以删任意文件，编辑只能删自己上传的。 */
    public void delete(Long id, CurrentUser user) {
        MediaFile m = find(id);
        if (!user.is(Role.ADMIN) && !m.getUploader().getId().equals(user.id())) {
            throw BusinessException.forbidden("只能删除自己上传的文件");
        }
        if (m.getRefCount() > 0) {
            throw BusinessException.conflict("文件正在被 " + m.getRefCount() + " 处内容使用，不能删除");
        }
        if (!removeUnreferenced(m)) {
            throw BusinessException.conflict("文件正在被使用，不能删除");
        }
        log.info("用户 {} 删除媒体文件 {}（{}）", user.username(), m.getId(), m.getOriginalName());
    }

    // ===================== 清理 =====================

    /**
     * 引用数仍为 0 时删除记录和 MinIO 对象，返回是否删除。和合并共用同一把 MD5 锁，
     * 避免“刚删掉记录，同一文件又被上传到同一路径”时把新上传的对象删掉。
     */
    public boolean removeUnreferenced(MediaFile m) {
        ReentrantLock lock = lockOf(m.getMd5());
        lock.lock();
        try {
            Integer deleted = tx.execute(status -> mediaFileRepository.deleteIfUnreferenced(m.getId()));
            if (deleted == null || deleted == 0) {
                return false;
            }
            removeObjects(m.getObjectKey(), m.getThumbnailKey());
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** 清理一批（最多 100 个）引用数为 0 且超过保留期的文件，返回清理数量。 */
    public int cleanOrphans(Duration retention) {
        LocalDateTime before = LocalDateTime.now().minus(retention);
        int removed = 0;
        for (MediaFile m : mediaFileRepository.findTop100ByRefCountAndCreatedAtBeforeOrderByIdAsc(0, before)) {
            try {
                if (removeUnreferenced(m)) {
                    removed++;
                }
            } catch (DataIntegrityViolationException e) {
                log.warn("媒体文件 {} 引用数为 0 但仍有关联记录，跳过清理", m.getId());
            }
        }
        return removed;
    }

    /** 删除超过 maxAge 没有更新的分片目录（用户放弃了上传），返回删除的目录数。 */
    public int cleanStaleChunks(Duration maxAge) {
        if (!Files.isDirectory(chunkRoot)) {
            return 0;
        }
        Instant threshold = Instant.now().minus(maxAge);
        int removed = 0;
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(chunkRoot)) {
            for (Path dir : dirs) {
                String name = dir.getFileName().toString();
                if (!Files.isDirectory(dir) || !MD5_PATTERN.matcher(name).matches()) {
                    continue;
                }
                ReentrantLock lock = lockOf(name);
                if (!lock.tryLock()) {
                    continue; // 正在合并
                }
                try {
                    if (lastModified(dir).isBefore(threshold)) {
                        deleteChunkDirQuietly(name);
                        removed++;
                    }
                } catch (IOException e) {
                    log.debug("检查分片目录失败 {}: {}", dir, e.getMessage());
                } finally {
                    lock.unlock();
                }
            }
        } catch (IOException e) {
            log.warn("清理过期分片失败: {}", e.getMessage());
        }
        return removed;
    }

    // ===================== 工具方法 =====================

    private Path chunkDir(String md5) {
        return chunkRoot.resolve(md5);
    }

    private List<Integer> uploadedChunks(String md5, long size, int total) {
        Path dir = chunkDir(md5);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Integer> result = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.part")) {
            for (Path f : files) {
                Matcher mt = CHUNK_FILE.matcher(f.getFileName().toString());
                if (!mt.matches()) {
                    continue;
                }
                int idx;
                try {
                    idx = Integer.parseInt(mt.group(1));
                } catch (NumberFormatException e) {
                    continue;
                }
                if (idx < total && Files.size(f) == expectedChunkSize(idx, size, total)) {
                    result.add(idx);
                }
            }
        } catch (IOException e) {
            log.warn("读取分片目录失败 {}: {}", dir, e.getMessage());
            return List.of();
        }
        result.sort(Comparator.naturalOrder());
        return result;
    }

    private List<Integer> missingChunks(String md5, long size, int total) throws IOException {
        Path dir = chunkDir(md5);
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            Path f = dir.resolve(i + ".part");
            if (!Files.isRegularFile(f) || Files.size(f) != expectedChunkSize(i, size, total)) {
                missing.add(i);
            }
        }
        return missing;
    }

    /** 按序拼接分片，同时计算整个文件的 MD5。 */
    private static String concatChunks(Path dir, int total, Path target) throws IOException {
        MessageDigest digest = md5Digest();
        try (OutputStream out = new DigestOutputStream(
                new BufferedOutputStream(Files.newOutputStream(target), 64 * 1024), digest)) {
            for (int i = 0; i < total; i++) {
                Files.copy(dir.resolve(i + ".part"), out);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest md5Digest() {
        try {
            return MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 不支持 MD5", e);
        }
    }

    /** 图片宽高和缩略图；thumbnail 为 null 表示没有生成缩略图。 */
    private record ImageInfo(Integer width, Integer height, byte[] thumbnail, String thumbnailExt) {
        static final ImageInfo NONE = new ImageInfo(null, null, null, null);
    }

    /**
     * 读图片宽高并生成缩略图。ImageIO 不支持的格式（如 WebP）或损坏的图片不报错，只是没有宽高和缩略图；
     * 本身就不超过缩略图尺寸的图片也不生成，前端直接用原图。
     */
    private static ImageInfo readImage(Path file, String ext) {
        Integer width = null;
        Integer height = null;
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            if (in == null) {
                return ImageInfo.NONE;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return ImageInfo.NONE;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                width = reader.getWidth(0);
                height = reader.getHeight(0);
                if ((width <= THUMB_SIZE && height <= THUMB_SIZE) || (long) width * height > MAX_THUMB_PIXELS) {
                    return new ImageInfo(width, height, null, null);
                }
                BufferedImage img = reader.read(0);
                String thumbExt = "jpg".equals(ext) || "jpeg".equals(ext) ? "jpg" : "png";
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                Thumbnails.of(img).size(THUMB_SIZE, THUMB_SIZE).outputFormat(thumbExt).toOutputStream(out);
                return new ImageInfo(width, height, out.toByteArray(), thumbExt);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            log.warn("读取图片失败，跳过缩略图: {}", e.getMessage());
            return new ImageInfo(width, height, null, null);
        }
    }

    private static Instant lastModified(Path dir) throws IOException {
        Instant latest = Files.getLastModifiedTime(dir).toInstant();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                Instant t = Files.getLastModifiedTime(f).toInstant();
                if (t.isAfter(latest)) {
                    latest = t;
                }
            }
        }
        return latest;
    }

    private static long expectedChunkSize(int index, long size, int total) {
        return index < total - 1 ? CHUNK_SIZE : size - (long) CHUNK_SIZE * (total - 1);
    }

    private static int totalChunks(long size) {
        return (int) ((size + CHUNK_SIZE - 1) / CHUNK_SIZE);
    }

    private static String normalizeMd5(String md5) {
        String v = md5 == null ? "" : md5.strip().toLowerCase(Locale.ROOT);
        if (!MD5_PATTERN.matcher(v).matches()) {
            throw BusinessException.badRequest("文件 MD5 格式不正确");
        }
        return v;
    }

    private static MediaKind resolveKind(String filename) {
        String ext = MediaKind.extensionOf(filename);
        return MediaKind.ofExtension(ext).orElseThrow(() -> BusinessException.badRequest(
                "不支持的文件类型，支持的格式：" + MediaKind.supportedExtensions()));
    }

    private static void checkSize(MediaKind kind, long size) {
        if (size <= 0) {
            throw BusinessException.badRequest("文件为空");
        }
        if (size > kind.getMaxSize()) {
            throw BusinessException.badRequest(kind.getLabel() + "不能超过 " + humanSize(kind.getMaxSize()));
        }
    }

    private static String humanSize(long bytes) {
        long gb = 1024L * 1024 * 1024;
        long mb = 1024L * 1024;
        if (bytes >= gb && bytes % gb == 0) {
            return bytes / gb + "GB";
        }
        return bytes / mb + "MB";
    }

    /** 去掉路径部分和控制字符；过长时保留末尾（扩展名在末尾）。 */
    private static String cleanFilename(String filename) {
        String name = filename == null ? "" : filename;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        name = name.substring(slash + 1).replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            throw BusinessException.badRequest("文件名不能为空");
        }
        if (name.length() > 255) {
            name = name.substring(name.length() - 255);
        }
        return name;
    }

    private ReentrantLock lockOf(String md5) {
        return locks[Math.floorMod(md5.hashCode(), LOCK_STRIPES)];
    }

    private void removeObjects(String objectKey, String thumbKey) {
        storage.removeQuietly(objectKey);
        storage.removeQuietly(thumbKey);
    }

    private void deleteChunkDirQuietly(String md5) {
        Path dir = chunkDir(md5);
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(MediaService::deleteQuietly);
        } catch (IOException e) {
            log.warn("删除分片目录失败 {}: {}", dir, e.getMessage());
        }
    }

    private static void deleteQuietly(Path p) {
        if (p == null) {
            return;
        }
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.debug("删除临时文件失败 {}: {}", p, e.getMessage());
        }
    }

    private static void moveReplacing(Path src, Path target) throws IOException {
        try {
            Files.move(src, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(src, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
