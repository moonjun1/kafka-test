package com.example.kafka.service;

import com.example.kafka.entity.Poll;
import com.example.kafka.entity.PollOption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExportService {
    
    private final VoteService voteService;
    
    // Excel 리포트 생성
    public byte[] generateExcelReport(Long pollId) throws IOException {
        Poll poll = voteService.getPollById(pollId);
        if (poll == null) {
            throw new IllegalArgumentException("투표를 찾을 수 없습니다.");
        }
        
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("투표 결과");
            
            // 스타일 생성
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 14);
            headerStyle.setFont(headerFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            
            CellStyle titleStyle = workbook.createCellStyle();
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 16);
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            
            int rowNum = 0;
            
            // 제목 행
            Row titleRow = sheet.createRow(rowNum++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("투표 결과 리포트");
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 3));
            
            // 빈 행
            rowNum++;
            
            // 투표 정보
            Row pollTitleRow = sheet.createRow(rowNum++);
            pollTitleRow.createCell(0).setCellValue("투표 제목:");
            pollTitleRow.createCell(1).setCellValue(poll.getTitle());
            
            if (poll.getDescription() != null) {
                Row descRow = sheet.createRow(rowNum++);
                descRow.createCell(0).setCellValue("설명:");
                descRow.createCell(1).setCellValue(poll.getDescription());
            }
            
            Row createdRow = sheet.createRow(rowNum++);
            createdRow.createCell(0).setCellValue("생성일:");
            createdRow.createCell(1).setCellValue(poll.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            
            if (poll.getEndsAt() != null) {
                Row endRow = sheet.createRow(rowNum++);
                endRow.createCell(0).setCellValue("종료일:");
                endRow.createCell(1).setCellValue(poll.getEndsAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            }
            
            // 빈 행
            rowNum++;
            
            // 결과 테이블 헤더
            Row headerRow = sheet.createRow(rowNum++);
            Cell[] headerCells = {
                headerRow.createCell(0),
                headerRow.createCell(1),
                headerRow.createCell(2),
                headerRow.createCell(3)
            };
            
            String[] headers = {"선택지", "투표수", "비율", "순위"};
            for (int i = 0; i < headers.length; i++) {
                headerCells[i].setCellValue(headers[i]);
                headerCells[i].setCellStyle(headerStyle);
            }
            
            // 전체 투표 수 계산
            int totalVotes = poll.getOptions().stream().mapToInt(PollOption::getVoteCount).sum();
            
            // 투표 결과 데이터 (득표순으로 정렬)
            poll.getOptions().stream()
                .sorted((o1, o2) -> Integer.compare(o2.getVoteCount(), o1.getVoteCount()))
                .forEach(option -> {
                    Row dataRow = sheet.createRow(sheet.getLastRowNum() + 1);
                    dataRow.createCell(0).setCellValue(option.getText());
                    dataRow.createCell(1).setCellValue(option.getVoteCount());
                    
                    double percentage = totalVotes > 0 ? (double) option.getVoteCount() / totalVotes * 100 : 0;
                    dataRow.createCell(2).setCellValue(String.format("%.1f%%", percentage));
                    
                    // 순위는 동점자 고려하여 계산 (간단히 현재 행 번호 기준)
                    int rank = dataRow.getRowNum() - headerRow.getRowNum();
                    dataRow.createCell(3).setCellValue(rank);
                });
            
            // 총계 행
            Row totalRow = sheet.createRow(sheet.getLastRowNum() + 2);
            Cell totalLabelCell = totalRow.createCell(0);
            totalLabelCell.setCellValue("총 투표수:");
            totalLabelCell.setCellStyle(headerStyle);
            
            Cell totalValueCell = totalRow.createCell(1);
            totalValueCell.setCellValue(totalVotes);
            totalValueCell.setCellStyle(headerStyle);
            
            // 열 너비 자동 조정
            for (int i = 0; i < 4; i++) {
                sheet.autoSizeColumn(i);
            }
            
            workbook.write(baos);
            return baos.toByteArray();
        }
    }
    
    // PDF 리포트 생성 (간단한 버전)
    public byte[] generatePdfReport(Long pollId) throws IOException {
        Poll poll = voteService.getPollById(pollId);
        if (poll == null) {
            throw new IllegalArgumentException("투표를 찾을 수 없습니다.");
        }
        
        // PDF 라이브러리가 완전히 설정될 때까지 텍스트 기반 리포트 반환
        StringBuilder report = new StringBuilder();
        report.append("=== 투표 결과 리포트 ===\n\n");
        report.append("투표 제목: ").append(poll.getTitle()).append("\n");
        
        if (poll.getDescription() != null) {
            report.append("설명: ").append(poll.getDescription()).append("\n");
        }
        
        report.append("생성일: ").append(poll.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        
        if (poll.getEndsAt() != null) {
            report.append("종료일: ").append(poll.getEndsAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        }
        
        report.append("\n=== 투표 결과 ===\n");
        
        int totalVotes = poll.getOptions().stream().mapToInt(PollOption::getVoteCount).sum();
        
        poll.getOptions().stream()
            .sorted((o1, o2) -> Integer.compare(o2.getVoteCount(), o1.getVoteCount()))
            .forEach(option -> {
                double percentage = totalVotes > 0 ? (double) option.getVoteCount() / totalVotes * 100 : 0;
                report.append(String.format("%s: %d표 (%.1f%%)\n", 
                    option.getText(), option.getVoteCount(), percentage));
            });
        
        report.append("\n총 투표수: ").append(totalVotes).append("표\n");
        report.append("\n* PDF 형식은 iText 라이브러리 설정 완료 후 제공됩니다.");
        
        return report.toString().getBytes("UTF-8");
    }
}