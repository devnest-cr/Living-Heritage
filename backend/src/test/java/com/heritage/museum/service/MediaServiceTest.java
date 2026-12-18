package com.heritage.museum.service;

import static com.heritage.museum.TestSupport.expectBusinessError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.heritage.museum.config.UploadProperties;
import com.heritage.museum.dto.MediaCheckView;
import com.heritage.museum.dto.MediaView;
import com.heritage.museum.dto.MergeRequest;
import com.heritage.museum.entity.MediaFile;
import com.heritage.museum.entity.MediaKind;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.MediaFileRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;

/**
 * 分片上传：分片真实写入临时目录并拼接，MinIO 和数据库用 Mockito 模拟。
 * 测试文件 3 个分片（两个整片 + 一个尾片），内容以 ID3 开头，能通过 mp3 的文件头校验。
 */
class MediaServiceTest {

    private static final int SIZE = MediaService.CHUNK_SIZE * 2 + 1234;

    @TempDir
    Path chunkRoot;

    private MediaFileRepository mediaFileRepository;
    private MinioStorageService storage;
    private MediaService service;
    private final CurrentUser editor = new CurrentUser(10L, "editor1", Role.EDITOR);

    @BeforeEach
    void setUp() {
        mediaFileRepository = mock(MediaFileRepository.class);
        storage = mock(MinioStorageService.class);
        service = new MediaService(mediaFileRepository, mock(UserRepository.class), storage,
                mock(PlatformTransactionManager.class), new UploadProperties(chunkRoot.toString()));
        when(mediaFileRepository.findByMd5(anyString())).thenReturn(Optional.empty());
        when(mediaFileRepository.save(any(MediaFile.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void checkListsUploadedChunksForResume() throws Exception {
        byte[] data = mp3(SIZE);
        String md5 = md5Of(data);
        upload(md5, data, 0, 2);

        MediaCheckView v = service.check(md5, "song.mp3", SIZE);

        assertThat(v.exists()).isFalse();
        assertThat(v.chunkSize()).isEqualTo(MediaService.CHUNK_SIZE);
        assertThat(v.totalChunks()).isEqualTo(3);
        assertThat(v.uploadedChunks()).containsExactly(0, 2);
    }

    @Test
    void checkHitsExistingFile() throws Exception {
        byte[] data = mp3(1000);
        String md5 = md5Of(data);
        MediaFile existing = existing(md5, 1000);
        when(mediaFileRepository.findByMd5(md5)).thenReturn(Optional.of(existing));

        MediaCheckView v = service.check(md5, "song.mp3", 1000);

        assertThat(v.exists()).isTrue();
        assertThat(v.media().id()).isEqualTo(7L);
        assertThat(v.uploadedChunks()).isEmpty();
    }

    @Test
    void mergeFailsWhileChunksAreMissing() throws Exception {
        byte[] data = mp3(SIZE);
        String md5 = md5Of(data);
        upload(md5, data, 0, 1);
        MergeRequest req = mergeRequest(md5, "song.mp3", SIZE);

        BusinessException e = expectBusinessError(() -> service.merge(req, editor), 400);

        assertThat(e.getMessage()).contains("1 个分片");
        verifyNoInteractions(storage);
        // 已上传的分片保留，前端可以继续补传
        assertThat(chunkRoot.resolve(md5)).isDirectory();
    }

    @Test
    void mergeStoresFileWhenMd5Matches() throws Exception {
        byte[] data = mp3(SIZE);
        String md5 = md5Of(data);
        upload(md5, data, 0, 1, 2);

        MediaView view = service.merge(mergeRequest(md5, "song.mp3", SIZE), editor);

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).put(key.capture(), any(Path.class), eq((long) SIZE), eq("audio/mpeg"));
        assertThat(key.getValue()).startsWith("audio/").endsWith("/" + md5 + ".mp3");

        ArgumentCaptor<MediaFile> saved = ArgumentCaptor.forClass(MediaFile.class);
        verify(mediaFileRepository).save(saved.capture());
        assertThat(saved.getValue().getMd5()).isEqualTo(md5);
        assertThat(saved.getValue().getSize()).isEqualTo((long) SIZE);
        assertThat(saved.getValue().getKind()).isEqualTo(MediaKind.AUDIO);
        assertThat(saved.getValue().getOriginalName()).isEqualTo("song.mp3");

        assertThat(view.kind()).isEqualTo(MediaKind.AUDIO);
        assertThat(view.uploaderName()).isEqualTo("editor1");
        assertThat(chunkRoot.resolve(md5)).doesNotExist();
    }

    @Test
    void mergeRejectsMd5Mismatch() throws Exception {
        byte[] data = mp3(SIZE);
        byte[] other = data.clone();
        other[SIZE - 1] ^= 1;
        String declared = md5Of(other);
        upload(declared, data, 0, 1, 2);
        MergeRequest req = mergeRequest(declared, "song.mp3", SIZE);

        BusinessException e = expectBusinessError(() -> service.merge(req, editor), 400);

        assertThat(e.getMessage()).contains("MD5");
        verifyNoInteractions(storage);
        verify(mediaFileRepository, never()).save(any());
        // 校验失败的分片已损坏，直接删掉，让前端重新上传
        assertThat(chunkRoot.resolve(declared)).doesNotExist();
    }

    @Test
    void mergeRejectsContentThatDoesNotMatchExtension() throws Exception {
        byte[] data = mp3(SIZE);
        String md5 = md5Of(data);
        upload(md5, data, 0, 1, 2);
        MergeRequest req = mergeRequest(md5, "photo.png", SIZE);

        BusinessException e = expectBusinessError(() -> service.merge(req, editor), 400);

        assertThat(e.getMessage()).contains(".png");
        verifyNoInteractions(storage);
        verify(mediaFileRepository, never()).save(any());
    }

    @Test
    void mergeReusesExistingFile() throws Exception {
        byte[] data = mp3(SIZE);
        String md5 = md5Of(data);
        upload(md5, data, 0);
        MediaFile existing = existing(md5, SIZE);
        when(mediaFileRepository.findByMd5(md5)).thenReturn(Optional.of(existing));

        MediaView view = service.merge(mergeRequest(md5, "song.mp3", SIZE), editor);

        assertThat(view.id()).isEqualTo(7L);
        verifyNoInteractions(storage);
        verify(mediaFileRepository, never()).save(any());
        assertThat(chunkRoot.resolve(md5)).doesNotExist();
    }

    @Test
    void saveChunkValidatesInput() throws Exception {
        String md5 = md5Of(new byte[] { 1, 2, 3 });
        expectBusinessError(() -> service.saveChunk("not-a-md5", 0, part(new byte[10])), 400);
        expectBusinessError(() -> service.saveChunk(md5, -1, part(new byte[10])), 400);
        expectBusinessError(() -> service.saveChunk(md5, 0, part(new byte[0])), 400);
        expectBusinessError(() -> service.saveChunk(md5, 0, part(new byte[MediaService.CHUNK_SIZE + 1])), 400);
        assertThat(chunkRoot.resolve(md5)).doesNotExist();
    }

    private void upload(String md5, byte[] data, int... indexes) {
        for (int i : indexes) {
            int from = i * MediaService.CHUNK_SIZE;
            int to = Math.min(data.length, from + MediaService.CHUNK_SIZE);
            service.saveChunk(md5, i, part(Arrays.copyOfRange(data, from, to)));
        }
    }

    private static MockMultipartFile part(byte[] bytes) {
        return new MockMultipartFile("file", "blob", "application/octet-stream", bytes);
    }

    private static byte[] mp3(int size) {
        byte[] d = new byte[size];
        new Random(42).nextBytes(d);
        d[0] = 'I';
        d[1] = 'D';
        d[2] = '3';
        return d;
    }

    private static String md5Of(byte[] data) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(data));
    }

    /** 只用到 md5() / filename() / size() 三个访问器，不依赖 record 的参数顺序。 */
    private static MergeRequest mergeRequest(String md5, String filename, long size) {
        MergeRequest req = mock(MergeRequest.class);
        when(req.md5()).thenReturn(md5);
        when(req.filename()).thenReturn(filename);
        when(req.size()).thenReturn(size);
        return req;
    }

    private static MediaFile existing(String md5, long size) {
        MediaFile m = new MediaFile();
        ReflectionTestUtils.setField(m, "id", 7L);
        m.setMd5(md5);
        m.setOriginalName("song.mp3");
        m.setKind(MediaKind.AUDIO);
        m.setContentType("audio/mpeg");
        m.setSize(size);
        return m;
    }
}
