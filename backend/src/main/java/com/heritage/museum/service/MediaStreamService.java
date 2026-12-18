package com.heritage.museum.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

import com.heritage.museum.entity.MediaFile;
import com.heritage.museum.entity.MediaKind;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.MediaFileRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 文件下载。支持单段 HTTP Range（返回 206），视频、音频可以拖动进度条。
 * 同一 id 的内容不会变（按 MD5 去重），所以用 MD5 作 ETag，并允许浏览器缓存。
 */
@Service
public class MediaStreamService {

    private static final Logger log = LoggerFactory.getLogger(MediaStreamService.class);
    private static final String CACHE_CONTROL = "public, max-age=604800";
    private static final long[] IGNORE_RANGE = new long[0];

    private final MediaFileRepository mediaFileRepository;
    private final MinioStorageService storage;

    public MediaStreamService(MediaFileRepository mediaFileRepository, MinioStorageService storage) {
        this.mediaFileRepository = mediaFileRepository;
        this.storage = storage;
    }

    public void stream(Long id, HttpServletRequest req, HttpServletResponse resp) {
        serveOriginal(find(id), req, resp);
    }

    /** 缩略图；没有缩略图的图片（尺寸本来就小，或格式不支持）返回原图。 */
    public void thumbnail(Long id, HttpServletRequest req, HttpServletResponse resp) {
        MediaFile m = find(id);
        if (m.getKind() != MediaKind.IMAGE) {
            throw BusinessException.notFound("该文件没有缩略图");
        }
        if (m.getThumbnailKey() == null) {
            serveOriginal(m, req, resp);
            return;
        }
        String etag = quote(m.getMd5() + "-thumb");
        if (notModified(req, resp, etag)) {
            return;
        }
        String contentType = MediaKind.IMAGE.contentTypeOf(MediaKind.extensionOf(m.getThumbnailKey()));
        // 先打开对象再写响应头：MinIO 出错时还能正常返回 JSON 错误
        InputStream in = isHead(req) ? null : storage.get(m.getThumbnailKey(), 0, null);
        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType(contentType);
        resp.setHeader(HttpHeaders.ETAG, etag);
        resp.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL);
        copy(in, resp);
    }

    private void serveOriginal(MediaFile m, HttpServletRequest req, HttpServletResponse resp) {
        String etag = quote(m.getMd5());
        if (notModified(req, resp, etag)) {
            return;
        }
        long size = m.getSize();
        long start = 0;
        long end = size - 1;
        boolean partial = false;
        String range = req.getHeader(HttpHeaders.RANGE);
        String ifRange = req.getHeader(HttpHeaders.IF_RANGE);
        if (range != null && (ifRange == null || ifRange.strip().equals(etag))) {
            long[] r = parseRange(range, size);
            if (r == null) {
                resp.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
                resp.setHeader(HttpHeaders.CONTENT_RANGE, "bytes */" + size);
                return;
            }
            if (r.length == 2) {
                start = r[0];
                end = r[1];
                partial = true;
            }
        }
        long length = end - start + 1;
        InputStream in = isHead(req) ? null : storage.get(m.getObjectKey(), start, partial ? length : null);
        resp.setStatus(partial ? HttpServletResponse.SC_PARTIAL_CONTENT : HttpServletResponse.SC_OK);
        resp.setContentType(m.getContentType());
        resp.setContentLengthLong(length);
        resp.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
        if (partial) {
            resp.setHeader(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + size);
        }
        resp.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                .filename(m.getOriginalName(), StandardCharsets.UTF_8).build().toString());
        resp.setHeader(HttpHeaders.ETAG, etag);
        resp.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL);
        copy(in, resp);
    }

    /**
     * 解析单段 Range：bytes=a-b、bytes=a-、bytes=-n。
     * 返回 null 表示范围无法满足（416）；返回空数组表示格式不认识或是多段，按规范忽略 Range、返回整个文件。
     */
    static long[] parseRange(String header, long size) {
        String h = header.strip();
        if (!h.regionMatches(true, 0, "bytes=", 0, 6)) {
            return IGNORE_RANGE;
        }
        String spec = h.substring(6).strip();
        int dash = spec.indexOf('-');
        if (spec.contains(",") || dash < 0) {
            return IGNORE_RANGE;
        }
        String a = spec.substring(0, dash).strip();
        String b = spec.substring(dash + 1).strip();
        try {
            if (a.isEmpty()) {
                if (b.isEmpty()) {
                    return IGNORE_RANGE;
                }
                long suffix = Long.parseLong(b);
                if (suffix <= 0) {
                    return null;
                }
                return new long[] {Math.max(0, size - suffix), size - 1};
            }
            long start = Long.parseLong(a);
            if (b.isEmpty()) {
                return start >= size ? null : new long[] {start, size - 1};
            }
            long end = Long.parseLong(b);
            if (end < start) {
                return IGNORE_RANGE;
            }
            if (start >= size) {
                return null;
            }
            return new long[] {start, Math.min(end, size - 1)};
        } catch (NumberFormatException e) {
            return IGNORE_RANGE;
        }
    }

    private MediaFile find(Long id) {
        return mediaFileRepository.findById(id).orElseThrow(() -> BusinessException.notFound("文件不存在"));
    }

    private static boolean notModified(HttpServletRequest req, HttpServletResponse resp, String etag) {
        String header = req.getHeader(HttpHeaders.IF_NONE_MATCH);
        if (header == null) {
            return false;
        }
        for (String token : header.split(",")) {
            String v = token.strip();
            if (v.startsWith("W/")) {
                v = v.substring(2);
            }
            if (v.equals(etag) || v.equals("*")) {
                resp.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
                resp.setHeader(HttpHeaders.ETAG, etag);
                resp.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL);
                return true;
            }
        }
        return false;
    }

    private static void copy(InputStream in, HttpServletResponse resp) {
        if (in == null) {
            return; // HEAD 请求只返回响应头
        }
        try (InputStream src = in) {
            OutputStream out = resp.getOutputStream();
            src.transferTo(out);
            out.flush();
        } catch (IOException e) {
            // 播放器拖动进度条时会主动断开旧连接，属于正常情况
            log.debug("文件传输中断: {}", e.getMessage());
        }
    }

    private static boolean isHead(HttpServletRequest req) {
        return "HEAD".equalsIgnoreCase(req.getMethod());
    }

    private static String quote(String v) {
        return '"' + v + '"';
    }
}
