package com.example.backend;

import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamMode;
import com.example.backend.exam.ExamStatus;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.question.Difficulty;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.security.ExamUserDetails;

import java.time.LocalDateTime;

/**
 * Builder utility for creating test data objects.
 */
public class TestDataBuilder {

    public static ExamUser buildUser(Long id, String username, Role role) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRole(role);
        user.setRealName(username + "_real");
        user.setEnabled(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    public static ExamUserDetails buildUserDetails(Long id, String username, Role role) {
        ExamUser user = buildUser(id, username, role);
        return ExamUserDetails.fromEntity(user);
    }

    public static Exam buildExam(Long id, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName("Test Exam " + id);
        exam.setMode(ExamMode.FIXED);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setPublished(0);
        exam.setCreatedBy(createdBy);
        exam.setDurationMinutes(60);
        exam.setTotalScore(100);
        exam.setStartAt(LocalDateTime.now().minusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(1));
        exam.setMaxSwitchCount(3);
        exam.setEnableFullscreen(1);
        exam.setAutoSubmitOnViolation(1);
        exam.setAllowResubmit(0);
        exam.setAllowResume(1);
        exam.setCreatedAt(LocalDateTime.now());
        exam.setUpdatedAt(LocalDateTime.now());
        return exam;
    }

    public static Question buildQuestion(Long id, QuestionType type, Difficulty difficulty) {
        Question q = new Question();
        q.setId(id);
        q.setType(type);
        q.setTitle("Question " + id);
        q.setDescription("Description for question " + id);
        q.setDifficulty(difficulty);
        q.setPublished(1);
        q.setDeleted(0);
        q.setCreatedBy(1L);
        q.setTimeLimitMs(5000);
        q.setMemoryLimitMb(256);
        q.setCreatedAt(LocalDateTime.now());
        return q;
    }
}
