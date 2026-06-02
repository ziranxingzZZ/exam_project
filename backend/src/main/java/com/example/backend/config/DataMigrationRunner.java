package com.example.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

@Slf4j
@Component
public class DataMigrationRunner implements CommandLineRunner {

    private final DataSource dataSource;

    public DataMigrationRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(String... args) {
        try (Connection conn = dataSource.getConnection()) {
            ensureCoursePublishedColumnExists(conn);
            migrateCoursePublishedValues(conn);
            ensureExamQuestionsStudentIdExists(conn);
            ensureCodeSimilarityResultsSourceTypeExists(conn);
            ensureHomeworkClassesTableExists(conn);
            ensureExamSubmissionCooldownFirstSubmitAtExists(conn);
            ensureQuestionsSharedColumnExists(conn);
        } catch (Exception e) {
            log.error("数据迁移失败", e);
        }
    }

    private void ensureExamQuestionsStudentIdExists(Connection conn) throws Exception {
        ResultSet rs = conn.getMetaData().getColumns(null, null, "exam_questions", "student_id");
        if (!rs.next()) {
            log.info("exam_questions表缺少student_id列，正在添加...");
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE exam_questions ADD COLUMN student_id BIGINT NOT NULL DEFAULT 0 COMMENT '随机试卷时每个学生的题目不同，此字段标识所属学生，非随机模式为0'");
                stmt.executeUpdate("ALTER TABLE exam_questions DROP INDEX IF EXISTS uk_exam_question");
                stmt.executeUpdate("ALTER TABLE exam_questions ADD UNIQUE INDEX uk_exam_question (exam_id, question_id, student_id)");
            }
            log.info("exam_questions表student_id列添加成功");
        } else {
            log.info("exam_questions表student_id列已存在");
        }
    }

    private void ensureCodeSimilarityResultsSourceTypeExists(Connection conn) throws Exception {
        ResultSet rs = conn.getMetaData().getColumns(null, null, "code_similarity_results", "source_type");
        if (!rs.next()) {
            log.info("code_similarity_results表缺少source_type列，正在添加...");
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE code_similarity_results ADD COLUMN source_type VARCHAR(20) NOT NULL DEFAULT 'STUDENT'");
                stmt.executeUpdate("ALTER TABLE code_similarity_results ADD COLUMN homework_id BIGINT NULL DEFAULT NULL");
                stmt.executeUpdate("ALTER TABLE code_similarity_results ADD COLUMN match_source VARCHAR(50) NULL DEFAULT NULL");
            }
            log.info("code_similarity_results表source_type列添加成功");
        } else {
            log.info("code_similarity_results表source_type列已存在");
        }
    }

    private void ensureCoursePublishedColumnExists(Connection conn) throws Exception {
        ResultSet rs = conn.getMetaData().getColumns(null, null, "courses", "published");
        if (!rs.next()) {
            log.info("courses表缺少published列，正在添加...");
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE courses ADD COLUMN published TINYINT NOT NULL DEFAULT 1");
            }
            log.info("courses表published列添加成功");
        } else {
            log.info("courses表published列已存在");
        }
    }

    private void migrateCoursePublishedValues(Connection conn) throws Exception {
        try (Statement stmt = conn.createStatement()) {
            int updated = stmt.executeUpdate("UPDATE courses SET published = 1 WHERE published IS NULL OR published = 0");
            if (updated > 0) {
                log.info("已更新 {} 条课程的published字段为1", updated);
            } else {
                log.info("所有课程的published字段已正确");
            }
        }
    }

    private void ensureHomeworkClassesTableExists(Connection conn) throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW TABLES LIKE 'homework_classes'")) {
            if (!rs.next()) {
                log.info("homework_classes表不存在，正在创建...");
                stmt.executeUpdate(
                    "CREATE TABLE homework_classes (" +
                    "  id BIGINT AUTO_INCREMENT PRIMARY KEY," +
                    "  homework_id BIGINT NOT NULL," +
                    "  class_id BIGINT NOT NULL," +
                    "  INDEX idx_homework_id (homework_id)," +
                    "  INDEX idx_class_id (class_id)" +
                    ")");
                log.info("homework_classes表创建成功");
            } else {
                log.info("homework_classes表已存在");
            }
        }
    }

    private void ensureExamSubmissionCooldownFirstSubmitAtExists(Connection conn) throws Exception {
        ResultSet rs = conn.getMetaData().getColumns(null, null, "exam_submission_cooldown", "first_submit_at");
        if (!rs.next()) {
            log.info("exam_submission_cooldown表缺少first_submit_at列，正在添加...");
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE exam_submission_cooldown ADD COLUMN first_submit_at DATETIME NULL");
            }
            log.info("exam_submission_cooldown表first_submit_at列添加成功");
        } else {
            log.info("exam_submission_cooldown表first_submit_at列已存在");
        }
    }

    private void ensureQuestionsSharedColumnExists(Connection conn) throws Exception {
        ResultSet rs = conn.getMetaData().getColumns(null, null, "questions", "shared");
        if (!rs.next()) {
            log.info("questions表缺少shared列，正在添加...");
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("ALTER TABLE questions ADD COLUMN shared TINYINT NOT NULL DEFAULT 0 COMMENT '是否共享给所有教师'");
            }
            log.info("questions表shared列添加成功");
        } else {
            log.info("questions表shared列已存在");
        }
    }
}
