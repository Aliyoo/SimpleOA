package com.example.simpleoa.controller;

import com.example.simpleoa.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
public class FileUploadController {

    @Value("${file.upload.path:uploads}")
    private String uploadPath;

    @PostMapping("/upload")
    public ApiResponse<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return ApiResponse.error("文件不能为空");
            }

            // 检查文件大小（限制为50MB）
            if (file.getSize() > 50 * 1024 * 1024) {
                return ApiResponse.error("文件大小不能超过50MB");
            }

            // 检查文件类型（application/octet-stream 时回退到扩展名判断，部分浏览器上传 rar 时不带标准 MIME）
            String contentType = file.getContentType();
            if (!isAllowedFileType(contentType, file.getOriginalFilename())) {
                return ApiResponse.error("不支持的文件类型");
            }

            // 创建上传目录
            Path uploadDir = Paths.get(uploadPath);
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }

            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String uniqueFilename = timestamp + "_" + UUID.randomUUID().toString().substring(0, 8) + extension;

            // 保存文件
            Path filePath = uploadDir.resolve(uniqueFilename);
            Files.copy(file.getInputStream(), filePath);

            // 返回文件信息
            Map<String, String> result = new HashMap<>();
            result.put("filename", uniqueFilename);
            result.put("originalName", originalFilename);
            result.put("url", "/uploads/" + uniqueFilename);
            result.put("size", String.valueOf(file.getSize()));

            return ApiResponse.success("文件上传成功", result);

        } catch (IOException e) {
            return ApiResponse.error("文件上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/preview")
    public ResponseEntity<Resource> previewFile(
            @RequestParam("path") String path,
            @RequestParam(value = "download", defaultValue = "false") boolean download
    ) {
        try {
            if (path == null || path.isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }

            String normalizedPath = normalizePath(path);
            if (normalizedPath == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }

            Path uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
            Path filePath = uploadDir.resolve(normalizedPath).normalize();

            if (!filePath.startsWith(uploadDir)) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }
            if (!Files.exists(filePath) || Files.isDirectory(filePath)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }

            Resource resource = new UrlResource(filePath.toUri());
            String contentType = Files.probeContentType(filePath);
            if (contentType == null) {
                contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }

            String filename = filePath.getFileName().toString();
            ContentDisposition disposition = download
                    ? ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build()
                    : ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(contentType));
            headers.setContentDisposition(disposition);

            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (IOException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private String normalizePath(String path) {
        String normalized = path.trim();
        if (normalized.startsWith("http://") || normalized.startsWith("https://")) {
            try {
                URI uri = URI.create(normalized);
                normalized = uri.getPath();
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        normalized = normalized.replace("\\", "/");
        if (normalized.startsWith("/uploads/")) {
            normalized = normalized.substring("/uploads/".length());
        }
        if (normalized.contains("..")) {
            return null;
        }
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    private boolean isAllowedFileType(String contentType, String filename) {
        if (contentType != null && (contentType.startsWith("image/") ||
               contentType.equals("application/pdf") ||
               contentType.equals("application/msword") ||
               contentType.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document") ||
               contentType.equals("application/vnd.ms-excel") ||
                contentType.equals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") ||
               contentType.equals("application/zip") ||
               contentType.equals("application/x-zip-compressed") ||
               contentType.equals("application/x-rar-compressed") ||
               contentType.equals("application/vnd.rar"))) {
            return true;
        }
        // 部分浏览器将 rar 识别为 octet-stream，按扩展名放行
        if (contentType != null && contentType.equals("application/octet-stream")
                && filename != null && filename.toLowerCase().endsWith(".rar")) {
            return true;
        }
        return false;
    }
}
