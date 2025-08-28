package com.example.kafka.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@Slf4j
public class FileService {
    
    @Value("${app.upload.dir:uploads}")
    private String uploadDir;
    
    private Path getUploadPath() {
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            try {
                Files.createDirectories(uploadPath);
                log.info("업로드 디렉토리 생성: {}", uploadPath.toAbsolutePath());
            } catch (IOException e) {
                log.error("업로드 디렉토리 생성 실패: {}", uploadPath.toAbsolutePath(), e);
                throw new RuntimeException("업로드 디렉토리를 생성할 수 없습니다.", e);
            }
        }
        return uploadPath;
    }
    
    public String saveImage(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 없습니다.");
        }
        
        Path uploadPath = getUploadPath();
        
        // 고유한 파일명 생성 (타임스탬프 + UUID + 원본 확장자)
        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename != null && originalFilename.contains(".") 
            ? originalFilename.substring(originalFilename.lastIndexOf(".")) 
            : "";
        
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        String filename = "poll_image_" + timestamp + "_" + uniqueId + extension;
        
        Path filePath = uploadPath.resolve(filename);
        
        // 파일 저장
        try {
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            log.info("이미지 저장 완료: {} -> {}", originalFilename, filename);
            
            // 웹에서 접근 가능한 URL 반환
            return "/api/files/images/" + filename;
            
        } catch (IOException e) {
            log.error("이미지 저장 실패: {}", filename, e);
            throw new IOException("이미지 저장 중 오류가 발생했습니다.", e);
        }
    }
    
    public Resource loadImage(String filename) {
        try {
            Path uploadPath = getUploadPath();
            Path filePath = uploadPath.resolve(filename).normalize();
            
            // 경로 조작 공격 방지
            if (!filePath.startsWith(uploadPath)) {
                throw new SecurityException("잘못된 파일 경로입니다.");
            }
            
            Resource resource = new UrlResource(filePath.toUri());
            
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new RuntimeException("파일을 읽을 수 없습니다: " + filename);
            }
            
        } catch (Exception e) {
            log.error("이미지 로드 실패: {}", filename, e);
            throw new RuntimeException("이미지를 로드할 수 없습니다: " + filename, e);
        }
    }
    
    public boolean deleteImage(String filename) {
        try {
            Path uploadPath = getUploadPath();
            Path filePath = uploadPath.resolve(filename).normalize();
            
            // 경로 조작 공격 방지
            if (!filePath.startsWith(uploadPath)) {
                log.warn("잘못된 파일 경로 삭제 시도: {}", filename);
                return false;
            }
            
            boolean deleted = Files.deleteIfExists(filePath);
            if (deleted) {
                log.info("이미지 삭제 완료: {}", filename);
            } else {
                log.warn("삭제할 이미지를 찾을 수 없음: {}", filename);
            }
            
            return deleted;
            
        } catch (IOException e) {
            log.error("이미지 삭제 실패: {}", filename, e);
            return false;
        }
    }
    
    public String extractFilename(String imageUrl) {
        if (imageUrl == null || !imageUrl.contains("/")) {
            return null;
        }
        return imageUrl.substring(imageUrl.lastIndexOf("/") + 1);
    }
}