package com.example.kafka.controller;

import com.example.kafka.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class FileController {
    
    private final FileService fileService;
    
    @Value("${app.upload.max-file-size:5242880}") // 5MB
    private long maxFileSize;
    
    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file) {
        Map<String, Object> response = new HashMap<>();
        
        try {
            log.info("이미지 업로드 요청: filename={}, size={}bytes", file.getOriginalFilename(), file.getSize());
            
            // 파일 크기 검증
            if (file.getSize() > maxFileSize) {
                log.warn("파일 크기 초과: size={}bytes, max={}bytes", file.getSize(), maxFileSize);
                response.put("success", false);
                response.put("message", "파일 크기가 너무 큽니다. 최대 5MB까지 업로드 가능합니다.");
                return ResponseEntity.badRequest().body(response);
            }
            
            // 파일 타입 검증
            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                log.warn("지원하지 않는 파일 형식: contentType={}", contentType);
                response.put("success", false);
                response.put("message", "이미지 파일만 업로드 가능합니다.");
                return ResponseEntity.badRequest().body(response);
            }
            
            // 지원하는 이미지 형식 확인
            if (!contentType.matches("image/(jpeg|jpg|png|gif|webp)")) {
                log.warn("지원하지 않는 이미지 형식: contentType={}", contentType);
                response.put("success", false);
                response.put("message", "JPG, PNG, GIF, WebP 형식의 이미지만 지원합니다.");
                return ResponseEntity.badRequest().body(response);
            }
            
            String imageUrl = fileService.saveImage(file);
            
            response.put("success", true);
            response.put("imageUrl", imageUrl);
            response.put("filename", file.getOriginalFilename());
            
            log.info("이미지 업로드 성공: filename={}, url={}", file.getOriginalFilename(), imageUrl);
            return ResponseEntity.ok(response);
            
        } catch (IOException e) {
            log.error("이미지 업로드 중 오류 발생", e);
            response.put("success", false);
            response.put("message", "이미지 업로드 중 오류가 발생했습니다.");
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    @GetMapping("/images/{filename}")
    public ResponseEntity<Resource> getImage(@PathVariable String filename) {
        try {
            Resource resource = fileService.loadImage(filename);
            
            // 파일 확장자에 따른 Content-Type 설정
            String contentType = getContentType(filename);
            
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .body(resource);
                
        } catch (Exception e) {
            log.error("이미지 로드 중 오류 발생: filename={}", filename, e);
            return ResponseEntity.notFound().build();
        }
    }
    
    @DeleteMapping("/images/{filename}")
    public ResponseEntity<Map<String, Object>> deleteImage(@PathVariable String filename) {
        Map<String, Object> response = new HashMap<>();
        
        try {
            boolean deleted = fileService.deleteImage(filename);
            
            if (deleted) {
                response.put("success", true);
                response.put("message", "이미지가 삭제되었습니다.");
                log.info("이미지 삭제 성공: filename={}", filename);
                return ResponseEntity.ok(response);
            } else {
                response.put("success", false);
                response.put("message", "이미지를 찾을 수 없습니다.");
                return ResponseEntity.status(404).body(response);
            }
            
        } catch (Exception e) {
            log.error("이미지 삭제 중 오류 발생: filename={}", filename, e);
            response.put("success", false);
            response.put("message", "이미지 삭제 중 오류가 발생했습니다.");
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    private String getContentType(String filename) {
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        switch (extension) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "gif":
                return "image/gif";
            case "webp":
                return "image/webp";
            default:
                return "application/octet-stream";
        }
    }
}