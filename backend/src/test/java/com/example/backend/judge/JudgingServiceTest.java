package com.example.backend.judge;

import com.example.backend.pojo.JudgeResult;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.util.Judge0Util;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class JudgingServiceTest {

    @Mock
    private Judge0Util judge0Util;

    private JudgingService judgingService;

    @BeforeEach
    void setUp() {
        judgingService = new JudgingService(judge0Util, new ObjectMapper());
        // Use lenient stubs to avoid UnnecessaryStubbingException across different tests
        // Order matters: specific matchers must come AFTER the generic anyInt() matcher
        lenient().when(judge0Util.getStatusText(anyInt())).thenReturn("判题异常");
        lenient().when(judge0Util.getStatusText(3)).thenReturn("答案正确(AC)");
        lenient().when(judge0Util.getStatusText(4)).thenReturn("答案错误(WA)");
        lenient().when(judge0Util.getStatusText(5)).thenReturn("时间超限(TLE)");
        lenient().when(judge0Util.getStatusText(6)).thenReturn("内存超限(MLE)");
        lenient().when(judge0Util.getStatusText(7)).thenReturn("编译错误(CE)");
        lenient().when(judge0Util.getStatusText(8)).thenReturn("运行错误(RE)");
    }

    private Question createQuestion() {
        Question q = new Question();
        q.setId(1L);
        q.setTimeLimitMs(1000);
        q.setMemoryLimitMb(256);
        return q;
    }

    private QuestionTestCase createTestCase(String input, String expected, Integer hidden) {
        QuestionTestCase tc = new QuestionTestCase();
        tc.setInputData(input);
        tc.setExpectedOutput(expected);
        tc.setHidden(hidden);
        return tc;
    }

    private JudgeResult createAcResult(String stdout) {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(3);
        jr.setStdout(stdout);
        jr.setStderr("");
        jr.setCompileOutput(null);
        jr.setTime("0.01");
        jr.setMemory("1024");
        return jr;
    }

    private JudgeResult createWaResult(String stdout) {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(4);
        jr.setStdout(stdout);
        jr.setStderr("");
        jr.setCompileOutput(null);
        jr.setTime("0.01");
        jr.setMemory("1024");
        return jr;
    }

    private JudgeResult createCeResult() {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(7);
        jr.setStdout(null);
        jr.setStderr("");
        jr.setCompileOutput("error: cannot find symbol");
        jr.setTime(null);
        jr.setMemory(null);
        return jr;
    }

    private JudgeResult createTleResult() {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(5);
        jr.setStdout(null);
        jr.setStderr("Time Limit Exceeded");
        jr.setCompileOutput(null);
        jr.setTime("1.0");
        jr.setMemory("1024");
        return jr;
    }

    private JudgeResult createMleResult() {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(6);
        jr.setStdout(null);
        jr.setStderr("Memory Limit Exceeded");
        jr.setCompileOutput(null);
        jr.setTime("0.5");
        jr.setMemory("262144");
        return jr;
    }

    private JudgeResult createReResult() {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(8);
        jr.setStdout(null);
        jr.setStderr("Runtime Error");
        jr.setCompileOutput(null);
        jr.setTime("0.01");
        jr.setMemory("512");
        return jr;
    }

    private void mockSubmitAndGet(String input, JudgeResult result) {
        when(judge0Util.submitCode(anyString(), eq(input == null ? "" : input), anyInt(), anyInt(), anyInt()))
                .thenReturn("token-" + input);
        when(judge0Util.getJudgeResult("token-" + input)).thenReturn(result);
    }

    @Test
    void judgeForScore_allPass_returnsFullScore() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0),
                createTestCase("3", "3", 1)
        );

        mockSubmitAndGet("1", createAcResult("1"));
        mockSubmitAndGet("2", createAcResult("2"));
        mockSubmitAndGet("3", createAcResult("3"));

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(3, outcome.passedCount());
        assertEquals(3, outcome.totalCount());
        assertEquals(100, outcome.earnedScore());
        assertEquals("答案正确(AC)", outcome.status());
        assertEquals(3, outcome.statusId());
    }

    @Test
    void judgeForScore_someFail_returnsProportionalScore() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0),
                createTestCase("3", "3", 1)
        );

        mockSubmitAndGet("1", createAcResult("1"));
        mockSubmitAndGet("2", createWaResult("wrong"));
        mockSubmitAndGet("3", createAcResult("3"));

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(2, outcome.passedCount());
        assertEquals(3, outcome.totalCount());
        assertEquals(67, outcome.earnedScore()); // round(100 * 2 / 3) = 67
        assertEquals(4, outcome.statusId()); // WA
    }

    @Test
    void judgeForScore_allFail_returnsZero() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        mockSubmitAndGet("1", createWaResult("wrong1"));
        mockSubmitAndGet("2", createWaResult("wrong2"));

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(0, outcome.passedCount());
        assertEquals(2, outcome.totalCount());
        assertEquals(0, outcome.earnedScore());
        assertEquals(4, outcome.statusId()); // WA
    }

    @Test
    void judgeForScore_compilationError_returnsZero() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        mockSubmitAndGet("1", createCeResult());
        mockSubmitAndGet("2", createCeResult());

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(0, outcome.passedCount());
        assertEquals(0, outcome.earnedScore());
        assertEquals(7, outcome.statusId()); // CE
        assertEquals("编译错误(CE)", outcome.status());
    }

    @Test
    void statusText_AC() {
        assertEquals("答案正确(AC)", judge0Util.getStatusText(3));
    }

    @Test
    void statusText_WA() {
        assertEquals("答案错误(WA)", judge0Util.getStatusText(4));
    }

    @Test
    void statusText_TLE() {
        assertEquals("时间超限(TLE)", judge0Util.getStatusText(5));
    }

    @Test
    void statusText_MLE() {
        assertEquals("内存超限(MLE)", judge0Util.getStatusText(6));
    }

    @Test
    void statusText_CE() {
        assertEquals("编译错误(CE)", judge0Util.getStatusText(7));
    }

    @Test
    void statusText_RE() {
        assertEquals("运行错误(RE)", judge0Util.getStatusText(8));
    }

    @Test
    void scoreCalculation_roundsCorrectly() {
        Question q = createQuestion();
        // 4 test cases, 1 passing, fullScore=30 => round(30 * 1 / 4) = round(7.5) = 8
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0),
                createTestCase("3", "3", 0),
                createTestCase("4", "4", 0)
        );

        mockSubmitAndGet("1", createAcResult("1"));
        mockSubmitAndGet("2", createWaResult("wrong"));
        mockSubmitAndGet("3", createWaResult("wrong"));
        mockSubmitAndGet("4", createWaResult("wrong"));

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 30);

        assertEquals(1, outcome.passedCount());
        assertEquals(8, outcome.earnedScore()); // round(30 * 1.0 / 4) = round(7.5) = 8
    }

    @Test
    void judgeForScore_emptyCases_returnsWA() {
        Question q = createQuestion();
        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, Collections.emptyList(), "code", 71, 100);

        assertEquals(0, outcome.passedCount());
        assertEquals(0, outcome.totalCount());
        assertEquals(0, outcome.earnedScore());
        assertEquals(4, outcome.statusId()); // WA (no cases)
    }

    @Test
    void judgeForScore_mixedErrors_worstStatusIsCE() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        // CE has highest priority in mergeWorstStatus
        mockSubmitAndGet("1", createWaResult("wrong"));
        mockSubmitAndGet("2", createCeResult());

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(7, outcome.statusId()); // CE takes priority over WA
    }

    @Test
    void judgeForScore_tleAndWa_worstStatusIsTLE() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        mockSubmitAndGet("1", createWaResult("wrong"));
        mockSubmitAndGet("2", createTleResult());

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(5, outcome.statusId()); // TLE takes priority over WA
    }

    @Test
    void judgeForScore_reAndWa_worstStatusIsRE() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        mockSubmitAndGet("1", createWaResult("wrong"));
        mockSubmitAndGet("2", createReResult());

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(8, outcome.statusId()); // RE takes priority over WA
    }

    @Test
    void judgeForScore_mleAndWa_worstStatusIsMLE() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 0)
        );

        mockSubmitAndGet("1", createWaResult("wrong"));
        mockSubmitAndGet("2", createMleResult());

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(6, outcome.statusId()); // MLE takes priority over WA
    }

    @Test
    void caseDetails_hiddenFieldSetCorrectly() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Arrays.asList(
                createTestCase("1", "1", 0),
                createTestCase("2", "2", 1)
        );

        mockSubmitAndGet("1", createAcResult("1"));
        mockSubmitAndGet("2", createAcResult("2"));

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertFalse(outcome.cases().get(0).hidden());
        assertTrue(outcome.cases().get(1).hidden());
    }

    @Test
    void caseDetails_outputNormalization_trailingWhitespace() {
        Question q = createQuestion();
        List<QuestionTestCase> cases = Collections.singletonList(
                createTestCase("1", "1", 0)
        );

        // stdout has trailing whitespace but should still match after normalize
        JudgeResult jr = createAcResult("1  ");
        mockSubmitAndGet("1", jr);

        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(q, cases, "code", 71, 100);

        assertEquals(1, outcome.passedCount());
        assertTrue(outcome.cases().get(0).passed());
    }
}
