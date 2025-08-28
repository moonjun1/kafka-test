package com.example.kafka.controller;

import com.example.kafka.service.ExportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ExportController {
    
    private final ExportService exportService;
    
    @GetMapping("/polls/{pollId}/pdf")
    public ResponseEntity<byte[]> exportPollToPdf(@PathVariable Long pollId) {
        try {
            log.info("PDF 내보내기 요청: pollId={}", pollId);
            
            byte[] pdfData = exportService.generatePdfReport(pollId);
            
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filename = "poll_result_" + pollId + "_" + timestamp + ".pdf";
            String encodedFilename = URLEncoder.encode(filename, StandardCharsets.UTF_8);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", encodedFilename);
            headers.add("Access-Control-Expose-Headers", "Content-Disposition");
            
            log.info("PDF 생성 완료: pollId={}, size={}bytes", pollId, pdfData.length);
            return new ResponseEntity<>(pdfData, headers, HttpStatus.OK);
            
        } catch (IllegalArgumentException e) {
            log.warn("PDF 내보내기 실패 - 투표 없음: pollId={}", pollId);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.error("PDF 생성 중 오류 발생: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        } catch (Exception e) {
            log.error("PDF 내보내기 중 예상치 못한 오류: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/polls/{pollId}/excel")
    public ResponseEntity<byte[]> exportPollToExcel(@PathVariable Long pollId) {
        try {
            log.info("Excel 내보내기 요청: pollId={}", pollId);
            
            byte[] excelData = exportService.generateExcelReport(pollId);
            
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filename = "poll_result_" + pollId + "_" + timestamp + ".xlsx";
            String encodedFilename = URLEncoder.encode(filename, StandardCharsets.UTF_8);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDispositionFormData("attachment", encodedFilename);
            headers.add("Access-Control-Expose-Headers", "Content-Disposition");
            
            log.info("Excel 생성 완료: pollId={}, size={}bytes", pollId, excelData.length);
            return new ResponseEntity<>(excelData, headers, HttpStatus.OK);
            
        } catch (IllegalArgumentException e) {
            log.warn("Excel 내보내기 실패 - 투표 없음: pollId={}", pollId);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.error("Excel 생성 중 오류 발생: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        } catch (Exception e) {
            log.error("Excel 내보내기 중 예상치 못한 오류: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/polls/{pollId}/image")
    public ResponseEntity<String> exportChartImage(@PathVariable Long pollId) {
        // 차트 이미지는 프론트엔드에서 Canvas API로 생성하여 다운로드
        // 백엔드에서는 차트 데이터만 제공
        log.info("차트 이미지 데이터 요청: pollId={}", pollId);
        return ResponseEntity.ok("{\"message\": \"차트 이미지는 프론트엔드에서 생성됩니다.\"}");
    }
}