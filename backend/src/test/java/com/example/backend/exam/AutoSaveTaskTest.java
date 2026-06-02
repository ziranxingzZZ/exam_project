package com.example.backend.exam;

import com.example.backend.mapper.ExamDraftMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutoSaveTaskTest {

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamParticipantMapper participantMapper;

    @Mock
    private ExamSubmissionMapper submissionMapper;

    @Mock
    private ExamDraftMapper draftMapper;

    @InjectMocks
    private AutoSaveTask autoSaveTask;

    private static final Long EXAM_ID = 100L;
    private static final Long STUDENT_ID = 10L;
    private static final Long QUESTION_ID_1 = 200L;
    private static final Long QUESTION_ID_2 = 201L;

    // ════════════════════════════════════════════════════════════════════
    //  autoSaveDrafts() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("autoSaveDrafts()")
    class AutoSaveDraftsTests {

        @Test
        @DisplayName("查询进行中的考试并为每个考试调用autoSaveForExam")
        void autoSaveDrafts_shouldFindActiveExamsAndCallAutoSaveForExam() {
            Exam exam1 = new Exam();
            exam1.setId(EXAM_ID);
            Exam exam2 = new Exam();
            exam2.setId(EXAM_ID + 1);

            when(examMapper.selectList(any())).thenReturn(List.of(exam1, exam2));
            when(participantMapper.selectList(any())).thenReturn(List.of());

            autoSaveTask.autoSaveDrafts();

            verify(examMapper).selectList(any());
            verify(participantMapper, times(2)).selectList(any());
        }

        @Test
        @DisplayName("没有进行中的考试时不调用autoSaveForExam")
        void autoSaveDrafts_noActiveExams_shouldNotCallAutoSaveForExam() {
            when(examMapper.selectList(any())).thenReturn(List.of());

            autoSaveTask.autoSaveDrafts();

            verify(examMapper).selectList(any());
            verify(participantMapper, never()).selectList(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  autoSaveForExam() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("autoSaveForExam()")
    class AutoSaveForExamTests {

        @Test
        @DisplayName("查询未完成的参与者并为每个参与者自动保存")
        void autoSaveForExam_shouldFindActiveParticipantsAndSave() {
            Exam exam = new Exam();
            exam.setId(EXAM_ID);

            ExamParticipant p1 = new ExamParticipant();
            p1.setExamId(EXAM_ID);
            p1.setStudentId(STUDENT_ID);
            ExamParticipant p2 = new ExamParticipant();
            p2.setExamId(EXAM_ID);
            p2.setStudentId(STUDENT_ID + 1);

            when(participantMapper.selectList(any())).thenReturn(List.of(p1, p2));
            when(draftMapper.selectList(any())).thenReturn(List.of());

            int saved = autoSaveTask.autoSaveForExam(exam, LocalDateTime.now());

            verify(participantMapper).selectList(any());
            assertEquals(0, saved);
        }

        @Test
        @DisplayName("没有未完成参与者时返回0")
        void autoSaveForExam_noActiveParticipants_shouldReturnZero() {
            Exam exam = new Exam();
            exam.setId(EXAM_ID);

            when(participantMapper.selectList(any())).thenReturn(List.of());

            int saved = autoSaveTask.autoSaveForExam(exam, LocalDateTime.now());

            assertEquals(0, saved);
        }

        @Test
        @DisplayName("多个参与者的草稿保存数量应累加")
        void autoSaveForExam_shouldAccumulateSavedCount() {
            Exam exam = new Exam();
            exam.setId(EXAM_ID);

            ExamParticipant p1 = new ExamParticipant();
            p1.setExamId(EXAM_ID);
            p1.setStudentId(STUDENT_ID);
            ExamParticipant p2 = new ExamParticipant();
            p2.setExamId(EXAM_ID);
            p2.setStudentId(STUDENT_ID + 1);

            ExamDraft draft1 = new ExamDraft();
            draft1.setExamId(EXAM_ID);
            draft1.setStudentId(STUDENT_ID);
            draft1.setQuestionId(QUESTION_ID_1);
            draft1.setContent("A");

            ExamDraft draft2 = new ExamDraft();
            draft2.setExamId(EXAM_ID);
            draft2.setStudentId(STUDENT_ID + 1);
            draft2.setQuestionId(QUESTION_ID_2);
            draft2.setContent("B");

            when(participantMapper.selectList(any())).thenReturn(List.of(p1, p2));
            when(draftMapper.selectList(any()))
                    .thenReturn(List.of(draft1))
                    .thenReturn(List.of(draft2));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            int saved = autoSaveTask.autoSaveForExam(exam, LocalDateTime.now());

            assertEquals(2, saved);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  autoSaveForParticipant() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("autoSaveForParticipant()")
    class AutoSaveForParticipantTests {

        @Test
        @DisplayName("已有提交记录且状态为DRAFT_SAVED时应更新提交")
        void autoSaveForParticipant_existingSubmission_shouldUpdate() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent("A");

            ExamSubmission existingSubmission = new ExamSubmission();
            existingSubmission.setId(1L);
            existingSubmission.setExamId(EXAM_ID);
            existingSubmission.setStudentId(STUDENT_ID);
            existingSubmission.setQuestionId(QUESTION_ID_1);
            existingSubmission.setStatus("DRAFT_SAVED");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(existingSubmission);

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(1, saved);
            verify(submissionMapper).updateById(existingSubmission);
            verify(submissionMapper, never()).insert(any());
            assertEquals("A", existingSubmission.getSelectedOption());
            assertNull(existingSubmission.getSourceCode());
        }

        @Test
        @DisplayName("已有提交记录但状态不是DRAFT_SAVED时应跳过更新")
        void autoSaveForParticipant_existingSubmissionNotDraftSaved_shouldSkip() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent("A");

            ExamSubmission existingSubmission = new ExamSubmission();
            existingSubmission.setId(1L);
            existingSubmission.setExamId(EXAM_ID);
            existingSubmission.setStudentId(STUDENT_ID);
            existingSubmission.setQuestionId(QUESTION_ID_1);
            existingSubmission.setStatus("SUBMITTED");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(existingSubmission);

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(0, saved);
            verify(submissionMapper, never()).updateById(any());
            verify(submissionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("没有提交记录时应新增提交")
        void autoSaveForParticipant_noExistingSubmission_shouldInsert() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent("B");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(1, saved);
            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            ExamSubmission inserted = captor.getValue();
            assertEquals(EXAM_ID, inserted.getExamId());
            assertEquals(STUDENT_ID, inserted.getStudentId());
            assertEquals(QUESTION_ID_1, inserted.getQuestionId());
            assertEquals("B", inserted.getSelectedOption());
            assertNull(inserted.getSourceCode());
            assertEquals("DRAFT_SAVED", inserted.getStatus());
            assertEquals(0, inserted.getScore());
            assertNotNull(inserted.getCreatedAt());
            verify(submissionMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("代码内容应设置到sourceCode字段并清空selectedOption")
        void autoSaveForParticipant_codeContent_shouldSetSourceCode() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            String codeContent = "public class Solution { public static void main(String[] args) {} }";
            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent(codeContent);

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            autoSaveTask.autoSaveForParticipant(participant);

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            ExamSubmission inserted = captor.getValue();
            assertEquals(codeContent, inserted.getSourceCode());
            assertNull(inserted.getSelectedOption());
        }

        @Test
        @DisplayName("选择题内容应设置到selectedOption字段并清空sourceCode")
        void autoSaveForParticipant_optionContent_shouldSetSelectedOption() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent("C");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            autoSaveTask.autoSaveForParticipant(participant);

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            ExamSubmission inserted = captor.getValue();
            assertNull(inserted.getSourceCode());
            assertEquals("C", inserted.getSelectedOption());
        }

        @Test
        @DisplayName("多个草稿应全部保存并返回总数")
        void autoSaveForParticipant_multipleDrafts_shouldSaveAll() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft1 = new ExamDraft();
            draft1.setExamId(EXAM_ID);
            draft1.setStudentId(STUDENT_ID);
            draft1.setQuestionId(QUESTION_ID_1);
            draft1.setContent("A");

            ExamDraft draft2 = new ExamDraft();
            draft2.setExamId(EXAM_ID);
            draft2.setStudentId(STUDENT_ID);
            draft2.setQuestionId(QUESTION_ID_2);
            draft2.setContent("public class Main {}");

            ExamSubmission existingSubmission = new ExamSubmission();
            existingSubmission.setId(1L);
            existingSubmission.setExamId(EXAM_ID);
            existingSubmission.setStudentId(STUDENT_ID);
            existingSubmission.setQuestionId(QUESTION_ID_1);
            existingSubmission.setStatus("DRAFT_SAVED");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft1, draft2));
            when(submissionMapper.selectOne(any()))
                    .thenReturn(existingSubmission)
                    .thenReturn(null);

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(2, saved);
            verify(submissionMapper).updateById(existingSubmission);
            verify(submissionMapper).insert(any(ExamSubmission.class));
        }

        @Test
        @DisplayName("没有草稿时返回0")
        void autoSaveForParticipant_noDrafts_shouldReturnZero() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            when(draftMapper.selectList(any())).thenReturn(List.of());

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(0, saved);
            verify(submissionMapper, never()).selectOne(any());
            verify(submissionMapper, never()).updateById(any());
            verify(submissionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("草稿内容为空时应跳过")
        void autoSaveForParticipant_blankContent_shouldSkip() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent("   ");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));

            int saved = autoSaveTask.autoSaveForParticipant(participant);

            assertEquals(0, saved);
            verify(submissionMapper, never()).selectOne(any());
            verify(submissionMapper, never()).updateById(any());
            verify(submissionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("包含import关键字的代码内容应设置到sourceCode字段")
        void autoSaveForParticipant_importKeyword_shouldSetSourceCode() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            String codeContent = "import java.util.*;";
            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent(codeContent);

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            autoSaveTask.autoSaveForParticipant(participant);

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            assertEquals(codeContent, captor.getValue().getSourceCode());
            assertNull(captor.getValue().getSelectedOption());
        }

        @Test
        @DisplayName("包含def关键字的代码内容应设置到sourceCode字段")
        void autoSaveForParticipant_defKeyword_shouldSetSourceCode() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            String codeContent = "def hello():";
            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent(codeContent);

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(null);

            autoSaveTask.autoSaveForParticipant(participant);

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            assertEquals(codeContent, captor.getValue().getSourceCode());
        }

        @Test
        @DisplayName("已有提交记录时更新代码内容到sourceCode字段")
        void autoSaveForParticipant_existingSubmissionWithCode_shouldUpdateSourceCode() {
            ExamParticipant participant = new ExamParticipant();
            participant.setExamId(EXAM_ID);
            participant.setStudentId(STUDENT_ID);

            String codeContent = "public class Solution {}";
            ExamDraft draft = new ExamDraft();
            draft.setExamId(EXAM_ID);
            draft.setStudentId(STUDENT_ID);
            draft.setQuestionId(QUESTION_ID_1);
            draft.setContent(codeContent);

            ExamSubmission existingSubmission = new ExamSubmission();
            existingSubmission.setId(1L);
            existingSubmission.setExamId(EXAM_ID);
            existingSubmission.setStudentId(STUDENT_ID);
            existingSubmission.setQuestionId(QUESTION_ID_1);
            existingSubmission.setStatus("DRAFT_SAVED");

            when(draftMapper.selectList(any())).thenReturn(List.of(draft));
            when(submissionMapper.selectOne(any())).thenReturn(existingSubmission);

            autoSaveTask.autoSaveForParticipant(participant);

            verify(submissionMapper).updateById(existingSubmission);
            assertEquals(codeContent, existingSubmission.getSourceCode());
            assertNull(existingSubmission.getSelectedOption());
        }
    }
}
