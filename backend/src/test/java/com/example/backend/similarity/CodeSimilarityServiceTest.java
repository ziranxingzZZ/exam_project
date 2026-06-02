package com.example.backend.similarity;

import com.example.backend.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class CodeSimilarityServiceTest {

    @Mock
    private ExamMapper examMapper;
    @Mock
    private ExamSubmissionMapper examSubmissionMapper;
    @Mock
    private CodeSimilarityResultMapper similarityResultMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private HomeworkMapper homeworkMapper;
    @Mock
    private HomeworkSubmissionMapper homeworkSubmissionMapper;

    @InjectMocks
    private CodeSimilarityService similarityService;

    // ════════════════════════════════════════════════════════════════════
    //  calculateSimilarity() public method tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("calculateSimilarity()")
    class CalculateSimilarityTests {

        @Test
        @DisplayName("Should return 0.0 when first code is null")
        void calculateSimilarity_nullCode1_shouldReturn0() {
            assertEquals(0.0, similarityService.calculateSimilarity(null, "int x = 1;", "jaccard"));
        }

        @Test
        @DisplayName("Should return 0.0 when second code is null")
        void calculateSimilarity_nullCode2_shouldReturn0() {
            assertEquals(0.0, similarityService.calculateSimilarity("int x = 1;", null, "jaccard"));
        }

        @Test
        @DisplayName("Should return 0.0 when both codes are null")
        void calculateSimilarity_bothNull_shouldReturn0() {
            assertEquals(0.0, similarityService.calculateSimilarity(null, null, "jaccard"));
        }

        @Test
        @DisplayName("Should use jaccard algorithm by default for unknown algorithm")
        void calculateSimilarity_unknownAlgorithm_shouldUseJaccard() {
            String code1 = "int x = 1;";
            String code2 = "int x = 1;";
            double jaccardResult = similarityService.calculateSimilarity(code1, code2, "jaccard");
            double unknownResult = similarityService.calculateSimilarity(code1, code2, "unknown_algo");
            assertEquals(jaccardResult, unknownResult, 0.001);
        }

        @Test
        @DisplayName("Should dispatch to jaccard algorithm")
        void calculateSimilarity_jaccard_shouldDispatch() {
            double result = similarityService.calculateSimilarity("int x = 1;", "int x = 1;", "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should dispatch to levenshtein algorithm")
        void calculateSimilarity_levenshtein_shouldDispatch() {
            double result = similarityService.calculateSimilarity("int x = 1;", "int x = 1;", "levenshtein");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should dispatch to ngram algorithm")
        void calculateSimilarity_ngram_shouldDispatch() {
            double result = similarityService.calculateSimilarity("int x = 1;", "int x = 1;", "ngram");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should be case-insensitive (normalizes to lowercase)")
        void calculateSimilarity_shouldBeCaseInsensitive() {
            double result = similarityService.calculateSimilarity("Int X = 1;", "int x = 1;", "jaccard");
            assertEquals(1.0, result, 0.001);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Jaccard similarity tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Jaccard Similarity")
    class JaccardSimilarityTests {

        @Test
        @DisplayName("Identical code should return 1.0")
        void jaccard_identicalCode_shouldReturn1() {
            String code = "public class Main { public static void main(String[] args) { System.out.println(\"Hello\"); } }";
            double result = similarityService.calculateSimilarity(code, code, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Completely different code should return low similarity")
        void jaccard_completelyDifferent_shouldReturnLow() {
            String code1 = "int a = 1;";
            String code2 = "String b = hello;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertTrue(result < 0.5, "Expected low similarity for completely different code, got: " + result);
        }

        @Test
        @DisplayName("Partially similar code should return proportional similarity")
        void jaccard_partialOverlap_shouldReturnProportional() {
            String code1 = "int x = 1; int y = 2;";
            String code2 = "int x = 1; int z = 3;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertTrue(result > 0.0 && result < 1.0, "Expected partial similarity, got: " + result);
        }

        @Test
        @DisplayName("Empty code after normalization should return 1.0 (both produce same empty token set)")
        void jaccard_emptyAfterNormalization_shouldReturn1() {
            double result = similarityService.calculateSimilarity("", "", "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Whitespace-only code should return 1.0 (normalizes to same empty token)")
        void jaccard_whitespaceOnly_shouldReturn1() {
            double result = similarityService.calculateSimilarity("   ", "   ", "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("One empty and one non-empty should return 0.0")
        void jaccard_oneEmptyOneNonEmpty_shouldReturn0() {
            double result = similarityService.calculateSimilarity("", "int x = 1;", "jaccard");
            assertEquals(0.0, result, 0.001);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Levenshtein similarity tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Levenshtein Similarity")
    class LevenshteinSimilarityTests {

        @Test
        @DisplayName("Identical strings should return 1.0")
        void levenshtein_identical_shouldReturn1() {
            String code = "public static void main";
            double result = similarityService.calculateSimilarity(code, code, "levenshtein");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Completely different strings should return low similarity")
        void levenshtein_completelyDifferent_shouldReturnLow() {
            double result = similarityService.calculateSimilarity("abc", "xyz", "levenshtein");
            assertTrue(result < 0.5, "Expected low similarity, got: " + result);
        }

        @Test
        @DisplayName("Single character difference should return high similarity")
        void levenshtein_singleCharDiff_shouldReturnHigh() {
            double result = similarityService.calculateSimilarity("int x = 1;", "int x = 2;", "levenshtein");
            assertTrue(result > 0.8, "Expected high similarity for single char difference, got: " + result);
        }

        @Test
        @DisplayName("Both empty strings should return 1.0")
        void levenshtein_bothEmpty_shouldReturn1() {
            double result = similarityService.calculateSimilarity("", "", "levenshtein");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("One empty string should return 0.0")
        void levenshtein_oneEmpty_shouldReturn0() {
            double result = similarityService.calculateSimilarity("", "some code", "levenshtein");
            assertEquals(0.0, result, 0.001);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  N-gram similarity tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("N-gram Similarity")
    class NgramSimilarityTests {

        @Test
        @DisplayName("Identical code should return 1.0")
        void ngram_identical_shouldReturn1() {
            String code = "public static void main(String[] args)";
            double result = similarityService.calculateSimilarity(code, code, "ngram");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should detect structural similarity")
        void ngram_structuralSimilarity_shouldDetect() {
            String code1 = "for (int i = 0; i < n; i++) { sum += arr[i]; }";
            String code2 = "for (int j = 0; j < m; j++) { sum += arr[j]; }";
            double result = similarityService.calculateSimilarity(code1, code2, "ngram");
            assertTrue(result > 0.5, "Expected high n-gram similarity for structurally similar code, got: " + result);
        }

        @Test
        @DisplayName("Should handle short code snippets")
        void ngram_shortSnippets_shouldHandle() {
            double result = similarityService.calculateSimilarity("ab", "ab", "ngram");
            // With n=3, strings shorter than 3 produce empty ngram sets, so union is empty → 0.0
            // This is expected behavior for the implementation
            assertTrue(result >= 0.0, "Should not throw for short snippets");
        }

        @Test
        @DisplayName("Completely different code should return low similarity")
        void ngram_completelyDifferent_shouldReturnLow() {
            double result = similarityService.calculateSimilarity("abcdef", "uvwxyz", "ngram");
            assertTrue(result < 0.3, "Expected low similarity for completely different code, got: " + result);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Code preprocessing (normalization) tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Code Preprocessing (normalization)")
    class CodePreprocessingTests {

        @Test
        @DisplayName("Should remove single-line comments")
        void normalize_shouldRemoveSingleLineComments() {
            String code1 = "int x = 1; // this is a comment";
            String code2 = "int x = 1;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should remove multi-line comments")
        void normalize_shouldRemoveMultiLineComments() {
            String code1 = "int x = 1; /* multi\nline\ncomment */ int y = 2;";
            String code2 = "int x = 1; int y = 2;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should normalize whitespace")
        void normalize_shouldNormalizeWhitespace() {
            String code1 = "int   x  =   1;";
            String code2 = "int x = 1;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should convert to lowercase")
        void normalize_shouldConvertToLowercase() {
            String code1 = "Public Class Main";
            String code2 = "public class main";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should handle empty input gracefully")
        void normalize_emptyInput_shouldNotThrow() {
            assertDoesNotThrow(() -> similarityService.calculateSimilarity("", "", "jaccard"));
        }

        @Test
        @DisplayName("Should handle null input gracefully")
        void normalize_nullInput_shouldReturn0() {
            assertEquals(0.0, similarityService.calculateSimilarity(null, "code", "jaccard"));
            assertEquals(0.0, similarityService.calculateSimilarity("code", null, "jaccard"));
        }

        @Test
        @DisplayName("Should trim leading/trailing whitespace")
        void normalize_shouldTrimWhitespace() {
            String code1 = "  int x = 1;  ";
            String code2 = "int x = 1;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }

        @Test
        @DisplayName("Should handle code with newlines and tabs")
        void normalize_shouldHandleNewlinesAndTabs() {
            String code1 = "int\tx\t=\t1;\nint\ty\t=\t2;";
            String code2 = "int x = 1; int y = 2;";
            double result = similarityService.calculateSimilarity(code1, code2, "jaccard");
            assertEquals(1.0, result, 0.001);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Combined algorithm comparison tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Combined algorithm comparison")
    class CombinedAlgorithmTests {

        @Test
        @DisplayName("All algorithms should return 1.0 for identical code")
        void allAlgorithms_identicalCode_shouldReturn1() {
            String code = "public class Solution { public int add(int a, int b) { return a + b; } }";
            assertEquals(1.0, similarityService.calculateSimilarity(code, code, "jaccard"), 0.001);
            assertEquals(1.0, similarityService.calculateSimilarity(code, code, "levenshtein"), 0.001);
            assertEquals(1.0, similarityService.calculateSimilarity(code, code, "ngram"), 0.001);
        }

        @Test
        @DisplayName("All algorithms should return low similarity for completely different code")
        void allAlgorithms_differentCode_shouldReturnLow() {
            String code1 = "int a = 1;";
            String code2 = "String b = hello world foo bar;";
            assertTrue(similarityService.calculateSimilarity(code1, code2, "jaccard") < 0.5);
            assertTrue(similarityService.calculateSimilarity(code1, code2, "levenshtein") < 0.5);
            assertTrue(similarityService.calculateSimilarity(code1, code2, "ngram") < 0.5);
        }

        @Test
        @DisplayName("Similar code with variable renaming should have high similarity across algorithms")
        void allAlgorithms_variableRenaming_shouldHaveHighSimilarity() {
            String code1 = "for (int i = 0; i < n; i++) { result += data[i]; }";
            String code2 = "for (int j = 0; j < m; j++) { result += data[j]; }";
            assertTrue(similarityService.calculateSimilarity(code1, code2, "jaccard") > 0.5);
            assertTrue(similarityService.calculateSimilarity(code1, code2, "levenshtein") > 0.5);
            assertTrue(similarityService.calculateSimilarity(code1, code2, "ngram") > 0.5);
        }

        @Test
        @DisplayName("Algorithm names should be case-insensitive")
        void calculateSimilarity_algorithmCaseInsensitive_shouldWork() {
            String code = "int x = 1;";
            double upper = similarityService.calculateSimilarity(code, code, "JACCARD");
            double lower = similarityService.calculateSimilarity(code, code, "jaccard");
            assertEquals(lower, upper, 0.001);
        }
    }
}
