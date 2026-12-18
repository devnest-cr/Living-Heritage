package com.heritage.museum.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.MediaCheckView;
import com.heritage.museum.dto.MediaView;
import com.heritage.museum.dto.MergeRequest;
import com.heritage.museum.entity.MediaKind;
import com.heritage.museum.security.SecurityUtils;
import com.heritage.museum.service.MediaService;
import com.heritage.museum.service.MediaStreamService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * 媒体接口。上传和媒体库需要编辑或管理员角色（SecurityConfig 中 /api/media/** 的规则）；
 * stream 和 thumbnail 公开，前台页面直接引用。
 */
@RestController
@RequestMapping("/api/media")
public class MediaController {

    private final MediaService mediaService;
    private final MediaStreamService mediaStreamService;

    public MediaController(MediaService mediaService, MediaStreamService mediaStreamService) {
        this.mediaService = mediaService;
        this.mediaStreamService = mediaStreamService;
    }

    /** GET /api/media/check?md5=&filename=&size=  秒传检测，并返回已上传的分片（断点续传） */
    @GetMapping("/check")
    public Result<MediaCheckView> check(@RequestParam("md5") String md5,
            @RequestParam("filename") String filename,
            @RequestParam("size") long size) {
        return Result.ok(mediaService.check(md5, filename, size));
    }

    /** POST /api/media/chunk  multipart：md5、index（从 0 开始）、file（不超过 5MB） */
    @PostMapping(value = "/chunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> chunk(@RequestParam("md5") String md5,
            @RequestParam("index") int index,
            @RequestPart("file") MultipartFile file) {
        mediaService.saveChunk(md5, index, file);
        return Result.ok();
    }

    /** POST /api/media/merge  {md5, filename, size}，合并分片并写入 MinIO */
    @PostMapping("/merge")
    public Result<MediaView> merge(@Valid @RequestBody MergeRequest req) {
        return Result.ok(mediaService.merge(req, SecurityUtils.current()));
    }

    /** GET /api/media?kind=IMAGE&keyword=&page=1&size=20  媒体库 */
    @GetMapping
    public Result<PageResult<MediaView>> list(
            @RequestParam(name = "kind", required = false) MediaKind kind,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return Result.ok(mediaService.list(kind, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<MediaView> get(@PathVariable("id") Long id) {
        return Result.ok(mediaService.get(id));
    }

    /** 只能删除没有被任何内容引用的文件 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        mediaService.delete(id, SecurityUtils.current());
        return Result.ok();
    }

    /** 公开：原文件，支持 Range */
    @GetMapping("/{id}/stream")
    public void stream(@PathVariable("id") Long id, HttpServletRequest req, HttpServletResponse resp) {
        mediaStreamService.stream(id, req, resp);
    }

    /** 公开：图片缩略图 */
    @GetMapping("/{id}/thumbnail")
    public void thumbnail(@PathVariable("id") Long id, HttpServletRequest req, HttpServletResponse resp) {
        mediaStreamService.thumbnail(id, req, resp);
    }
}
