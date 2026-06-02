package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamDraftMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class AutoSaveTask {

    private final ExamMapper examMapper;
    private final ExamParticipantMapper participantMapper;
    private final ExamSubmissionMapper submissionMapper;
    private final ExamDraftMapper draftMapper;

    public AutoSaveTask(ExamMapper examMapper,
                        ExamParticipantMapper participantMapper,
                        ExamSubmissionMapper submissionMapper,
                        ExamDraftMapper draftMapper) {
        this.examMapper = examMapper;
        this.participantMapper = participantMapper;
        this.submissionMapper = submissionMapper;
        this.draftMapper = draftMapper;
    }

    @Scheduled(fixedDelay = 60000)
    public void autoSaveDrafts() {
        LocalDateTime now = LocalDateTime.now();
        List<Exam> activeExams = examMapper.selectList(new QueryWrapper<Exam>()
                .eq("published", 1)
                .eq("deleted", 0)
                .le("start_at", now)
                .ge("end_at", now));

        int saved = 0;
        for (Exam exam : activeExams) {
            try {
                saved += autoSaveForExam(exam, now);
            } catch (Exception e) {
                log.warn("自动保存失败, examId={}: {}", exam.getId(), e.getMessage());
            }
        }

        if (saved > 0) {
            log.info("自动保存完成, 共保存 {} 条草稿到提交记录", saved);
        }
    }

    @Transactional
    public int autoSaveForExam(Exam exam, LocalDateTime now) {
        List<ExamParticipant> activeParticipants = participantMapper.selectList(
                new QueryWrapper<ExamParticipant>()
                        .eq("exam_id", exam.getId())
                        .isNull("finished_at")
                        .isNotNull("started_at")
                        .ge("deadline_at", now));

        int saved = 0;
        for (ExamParticipant participant : activeParticipants) {
            try {
                saved += autoSaveForParticipant(participant);
            } catch (Exception e) {
                log.warn("自动保存失败, examId={}, studentId={}: {}",
                        participant.getExamId(), participant.getStudentId(), e.getMessage());
            }
        }
        return saved;
    }

    @Transactional
    public int autoSaveForParticipant(ExamParticipant participant) {
        List<ExamDraft> drafts = draftMapper.selectList(
                new QueryWrapper<ExamDraft>()
                        .eq("exam_id", participant.getExamId())
                        .eq("student_id", participant.getStudentId()));

        int saved = 0;
        for (ExamDraft draft : drafts) {
            if (draft.getContent() == null || draft.getContent().isBlank()) {
                continue;
            }

            ExamSubmission existingSubmission = submissionMapper.selectOne(
                    new QueryWrapper<ExamSubmission>()
                            .eq("exam_id", draft.getExamId())
                            .eq("student_id", draft.getStudentId())
                            .eq("question_id", draft.getQuestionId())
                            .orderByDesc("created_at")
                            .last("LIMIT 1"));

            if (existingSubmission == null) {
                ExamSubmission submission = new ExamSubmission();
                submission.setExamId(draft.getExamId());
                submission.setStudentId(draft.getStudentId());
                submission.setQuestionId(draft.getQuestionId());
                applyDraftContentToSubmission(submission, draft.getContent());
                submission.setStatus("DRAFT_SAVED");
                submission.setScore(0);
                submission.setCreatedAt(LocalDateTime.now());
                submissionMapper.insert(submission);
            } else {
                if (!"DRAFT_SAVED".equals(existingSubmission.getStatus())) {
                    continue;
                }
                applyDraftContentToSubmission(existingSubmission, draft.getContent());
                existingSubmission.setStatus("DRAFT_SAVED");
                existingSubmission.setCreatedAt(LocalDateTime.now());
                submissionMapper.updateById(existingSubmission);
            }
            saved++;
        }
        return saved;
    }

    private void applyDraftContentToSubmission(ExamSubmission submission, String content) {
        if (isCodeContent(content)) {
            submission.setSourceCode(content);
            submission.setSelectedOption(null);
        } else {
            submission.setSelectedOption(content);
            submission.setSourceCode(null);
        }
    }

    private boolean isCodeContent(String content) {
        return content.contains("\n") || content.contains("public ") || content.contains("class ")
                || content.contains("def ") || content.contains("import ") || content.contains("#include")
                || content.contains("int main") || content.contains("void ") || content.contains("function ");
    }
}
