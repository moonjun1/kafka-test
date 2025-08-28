package com.example.kafka.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {
    
    private final JavaMailSender mailSender;
    
    @Value("${app.mail.from:noreply@votingapp.com}")
    private String fromEmail;
    
    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;
    
    public void sendNotificationEmail(String to, String subject, String content) {
        if (!mailEnabled) {
            log.info("이메일 발송 비활성화됨 - 시뮬레이션: to={}, subject={}", to, subject);
            return;
        }
        
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject("[투표 알림] " + subject);
            message.setText(buildEmailContent(subject, content));
            
            mailSender.send(message);
            log.info("이메일 발송 성공: to={}, subject={}", to, subject);
            
        } catch (Exception e) {
            log.error("이메일 발송 실패: to={}, subject={}", to, subject, e);
            throw new RuntimeException("이메일 발송 실패", e);
        }
    }
    
    public void sendHtmlNotificationEmail(String to, String subject, String htmlContent) {
        if (!mailEnabled) {
            log.info("HTML 이메일 발송 비활성화됨 - 시뮬레이션: to={}, subject={}", to, subject);
            return;
        }
        
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject("[투표 알림] " + subject);
            helper.setText(buildHtmlEmailContent(subject, htmlContent), true);
            
            mailSender.send(message);
            log.info("HTML 이메일 발송 성공: to={}, subject={}", to, subject);
            
        } catch (Exception e) {
            log.error("HTML 이메일 발송 실패: to={}, subject={}", to, subject, e);
            throw new RuntimeException("HTML 이메일 발송 실패", e);
        }
    }
    
    public void sendPollResultEmail(String to, String pollTitle, String resultContent) {
        String subject = "투표 결과: " + pollTitle;
        String htmlContent = buildPollResultHtmlContent(pollTitle, resultContent);
        
        sendHtmlNotificationEmail(to, subject, htmlContent);
    }
    
    private String buildEmailContent(String subject, String content) {
        StringBuilder sb = new StringBuilder();
        sb.append("안녕하세요!\n\n");
        sb.append(content).append("\n\n");
        sb.append("투표 시스템에서 발송된 알림입니다.\n");
        sb.append("더 자세한 내용은 웹사이트를 방문해주세요.\n\n");
        sb.append("감사합니다.\n");
        sb.append("투표 시스템 팀");
        
        return sb.toString();
    }
    
    private String buildHtmlEmailContent(String subject, String content) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <style>
                    body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: linear-gradient(135deg, #3498db, #2980b9); color: white; padding: 20px; border-radius: 8px 8px 0 0; }
                    .content { background: #f8f9fa; padding: 20px; border-radius: 0 0 8px 8px; }
                    .footer { text-align: center; margin-top: 20px; color: #7f8c8d; font-size: 12px; }
                    .button { display: inline-block; background: #3498db; color: white; padding: 12px 24px; text-decoration: none; border-radius: 6px; margin: 10px 0; }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <h2>🗳️ 투표 시스템 알림</h2>
                    </div>
                    <div class="content">
                        <h3>%s</h3>
                        <p>%s</p>
                        <a href="#" class="button">투표 시스템 바로가기</a>
                    </div>
                    <div class="footer">
                        <p>이 이메일은 투표 시스템에서 자동으로 발송되었습니다.</p>
                    </div>
                </div>
            </body>
            </html>
            """, subject, content.replace("\n", "<br>"));
    }
    
    private String buildPollResultHtmlContent(String pollTitle, String resultContent) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <style>
                    body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: linear-gradient(135deg, #27ae60, #229954); color: white; padding: 20px; border-radius: 8px 8px 0 0; }
                    .content { background: #f8f9fa; padding: 20px; border-radius: 0 0 8px 8px; }
                    .result-box { background: white; padding: 15px; border-radius: 6px; margin: 15px 0; border-left: 4px solid #27ae60; }
                    .footer { text-align: center; margin-top: 20px; color: #7f8c8d; font-size: 12px; }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <h2>📊 투표 결과 안내</h2>
                    </div>
                    <div class="content">
                        <h3>투표: %s</h3>
                        <div class="result-box">
                            %s
                        </div>
                        <p>자세한 결과는 투표 시스템에서 확인하실 수 있습니다.</p>
                    </div>
                    <div class="footer">
                        <p>투표 시스템에서 발송된 결과 알림입니다.</p>
                    </div>
                </div>
            </body>
            </html>
            """, pollTitle, resultContent.replace("\n", "<br>"));
    }
}