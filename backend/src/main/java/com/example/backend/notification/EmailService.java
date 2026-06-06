package com.example.backend.notification;

import com.example.backend.config.SystemConfigService;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.user.ExamUser;
import com.example.backend.mapper.ExamUserMapper;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final ExamUserMapper examUserMapper;
    private final FieldEncryptor fieldEncryptor;
    private final SystemConfigService systemConfigService;

    @Lazy
    @Autowired
    private EmailService self;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Value("${app.site-name:在线考试平台}")
    private String siteName;

    public EmailService(JavaMailSender mailSender,
                        ExamUserMapper examUserMapper,
                        FieldEncryptor fieldEncryptor,
                        SystemConfigService systemConfigService) {
        this.mailSender = mailSender;
        this.examUserMapper = examUserMapper;
        this.fieldEncryptor = fieldEncryptor;
        this.systemConfigService = systemConfigService;
    }

    public boolean isEmailEnabled() {
        return systemConfigService.getConfigAsBoolean("email.notification_enabled", false);
    }

    public boolean isEmailConfigured() {
        return mailFrom != null && !mailFrom.isBlank();
    }

    public String getDecryptedEmail(Long userId) {
        ExamUser user = examUserMapper.selectById(userId);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return null;
        }
        String email = fieldEncryptor.decrypt(user.getEmail());
        if (email == null || email.isBlank() || email.startsWith("ENC:")) {
            return null;
        }
        return email;
    }

    @Async
    public void sendSimpleEmail(String to, String subject, String text) {
        if (!isEmailEnabled() || !isEmailConfigured()) {
            log.debug("邮件通知未启用或未配置，跳过发送");
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
            log.info("简单邮件已发送至: {}", maskEmail(to));
        } catch (Exception e) {
            log.error("发送简单邮件失败: to={}, error={}", maskEmail(to), e.getMessage());
        }
    }

    public void sendSimpleEmailSync(String to, String subject, String text) {
        if (!isEmailEnabled() || !isEmailConfigured()) {
            throw new IllegalStateException("邮件通知未启用或未配置");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
        log.info("同步简单邮件已发送至: {}", maskEmail(to));
    }

    @Async
    public void sendHtmlEmail(String to, String subject, String htmlContent) {
        if (!isEmailEnabled() || !isEmailConfigured()) {
            log.debug("邮件通知未启用或未配置，跳过发送");
            return;
        }
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(mimeMessage);
            log.info("HTML邮件已发送至: {}", maskEmail(to));
        } catch (Exception e) {
            log.error("发送HTML邮件失败: to={}, error={}", maskEmail(to), e.getMessage());
        }
    }

    @Async
    public void sendEmailToUser(Long userId, String subject, String plainText, String htmlContent) {
        String email = getDecryptedEmail(userId);
        if (email == null) {
            log.debug("用户{}无有效邮箱，跳过邮件发送", userId);
            return;
        }
        if (htmlContent != null && !htmlContent.isBlank()) {
            self.sendHtmlEmail(email, subject, htmlContent);
        } else {
            self.sendSimpleEmail(email, subject, plainText);
        }
    }

    public void sendVerificationCodeEmail(String to, String realName, String code, int expireMinutes) {
        String subject = "【" + siteName + "】密码重置验证码";
        String html = buildTemplate("密码重置验证码", realName,
                "您正在进行密码重置操作，验证码为：",
                "<span style=\"font-size:28px;font-weight:bold;color:#409EFF;letter-spacing:4px;\">" + code + "</span>",
                "该验证码将在 " + expireMinutes + " 分钟后失效，请尽快使用。",
                "如果这不是您本人的操作，请忽略此邮件。");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendNewDeviceLoginEmail(String to, String realName, String ipAddress, String userAgent) {
        String subject = "【" + siteName + "】新设备登录提醒";
        String html = buildTemplate("新设备登录提醒", realName,
                "您的账号在新设备上登录成功！",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">登录时间</td><td style=\"padding:6px 12px;font-weight:500;\">" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">登录IP</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(ipAddress) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">浏览器</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(userAgent != null ? userAgent : "未知") + "</td></tr>" +
                        "</table>",
                "",
                "如果这不是您本人的操作，请立即修改密码。");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendExamNotificationEmail(String to, String realName, String examName, String startTime, String endTime) {
        String subject = "【" + siteName + "】考试通知：" + examName;
        String html = buildTemplate("考试通知", realName,
                "您有一场新的考试安排：",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">考试名称</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(examName) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">开始时间</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(startTime) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">结束时间</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(endTime) + "</td></tr>" +
                        "</table>",
                "请提前做好准备，准时参加考试。",
                "");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendHomeworkNotificationEmail(String to, String realName, String homeworkName, String deadline) {
        String subject = "【" + siteName + "】作业通知：" + homeworkName;
        String html = buildTemplate("作业通知", realName,
                "您有一项新的作业需要完成：",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">作业名称</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(homeworkName) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">截止时间</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(deadline) + "</td></tr>" +
                        "</table>",
                "请在截止时间前完成提交。",
                "");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendGradeNotificationEmail(String to, String realName, String type, String name, Integer score) {
        String subject = "【" + siteName + "】成绩发布通知";
        String html = buildTemplate("成绩发布通知", realName,
                "您的成绩已发布：",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">类型</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(type) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">名称</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(name) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">得分</td><td style=\"padding:6px 12px;font-weight:bold;color:#409EFF;font-size:18px;\">" + score + "</td></tr>" +
                        "</table>",
                "",
                "");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendCheatWarningEmail(String to, String realName, String examName, String reason) {
        String subject = "【" + siteName + "】考试违规预警";
        String html = buildTemplate("考试违规预警", realName,
                "您在考试中触发了违规预警：",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">考试名称</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(examName) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">违规原因</td><td style=\"padding:6px 12px;font-weight:500;color:#F56C6C;\">" + escapeHtml(reason) + "</td></tr>" +
                        "</table>",
                "请遵守考试纪律，继续违规可能导致自动交卷。",
                "");
        self.sendHtmlEmail(to, subject, html);
    }

    public void sendDeadlineReminderEmail(String to, String realName, String type, String name, String deadline) {
        String subject = "【" + siteName + "】截止时间提醒：" + name;
        String html = buildTemplate("截止时间提醒", realName,
                "以下" + escapeHtml(type) + "即将到期：",
                "<table style=\"margin:10px 0;border-collapse:collapse;\">" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">名称</td><td style=\"padding:6px 12px;font-weight:500;\">" + escapeHtml(name) + "</td></tr>" +
                        "<tr><td style=\"padding:6px 12px;color:#909399;\">截止时间</td><td style=\"padding:6px 12px;font-weight:500;color:#E6A23C;\">" + escapeHtml(deadline) + "</td></tr>" +
                        "</table>",
                "请尽快完成提交！",
                "");
        self.sendHtmlEmail(to, subject, html);
    }

    private String buildTemplate(String title, String realName, String mainText, String content, String note, String footer) {
        return "<!DOCTYPE html>\n" +
            "<html>\n" +
            "<head><meta charset=\"UTF-8\"></head>\n" +
            "<body style=\"margin:0;padding:0;background:#f0f2f5;font-family:'Microsoft YaHei','Helvetica Neue',Arial,sans-serif;\">\n" +
            "  <div style=\"max-width:600px;margin:20px auto;background:#fff;border-radius:8px;overflow:hidden;box-shadow:0 2px 12px rgba(0,0,0,0.1);\">\n" +
            "    <div style=\"background:linear-gradient(135deg,#409EFF,#66b1ff);padding:24px 30px;\">\n" +
            "      <h2 style=\"margin:0;color:#fff;font-size:20px;\">" + title + "</h2>\n" +
            "    </div>\n" +
            "    <div style=\"padding:30px;\">\n" +
            "      <p style=\"margin:0 0 16px;font-size:15px;color:#303133;\">尊敬的 <strong>" + escapeHtml(realName != null ? realName : "用户") + "</strong>，您好！</p>\n" +
            "      <p style=\"margin:0 0 12px;font-size:14px;color:#606266;\">" + mainText + "</p>\n" +
            "      <div style=\"background:#f5f7fa;border-radius:6px;padding:16px;margin:12px 0;\">\n" +
            "        " + content + "\n" +
            "      </div>\n" +
            "      " + (note != null && !note.isBlank() ? "<p style=\"margin:12px 0 0;font-size:13px;color:#909399;\">" + note + "</p>" : "") + "\n" +
            "      " + (footer != null && !footer.isBlank() ? "<p style=\"margin:12px 0 0;font-size:13px;color:#F56C6C;\">" + footer + "</p>" : "") + "\n" +
            "    </div>\n" +
            "    <div style=\"background:#fafafa;padding:16px 30px;border-top:1px solid #ebeef5;\">\n" +
            "      <p style=\"margin:0;font-size:12px;color:#c0c4cc;text-align:center;\">此邮件由 " + siteName + " 系统自动发送，请勿直接回复</p>\n" +
            "    </div>\n" +
            "  </div>\n" +
            "</body>\n" +
            "</html>";
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String local = parts[0];
        if (local.length() <= 2) {
            return local.charAt(0) + "***@" + parts[1];
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + parts[1];
    }
}
