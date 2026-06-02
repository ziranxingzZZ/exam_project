package com.example.backend.similarity;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkSubmission;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.dto.SimilarityResultResponse;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OpenSourceSimilarityService {

    private final PlagiarismCheckConfig plagiarismCheckConfig;
    private final ExamUserMapper userMapper;
    private final QuestionMapper questionMapper;
    private final ExamMapper examMapper;
    private final ExamSubmissionMapper examSubmissionMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;
    private final CodeSimilarityResultMapper similarityResultMapper;
    private final RestTemplate restTemplate;

    private static final List<PatternEntry> LOCAL_PATTERNS = buildLocalPatterns();

    public OpenSourceSimilarityService(
            PlagiarismCheckConfig plagiarismCheckConfig,
            ExamUserMapper userMapper,
            QuestionMapper questionMapper,
            ExamMapper examMapper,
            ExamSubmissionMapper examSubmissionMapper,
            HomeworkMapper homeworkMapper,
            HomeworkSubmissionMapper homeworkSubmissionMapper,
            CodeSimilarityResultMapper similarityResultMapper,
            RestTemplate restTemplate) {
        this.plagiarismCheckConfig = plagiarismCheckConfig;
        this.userMapper = userMapper;
        this.questionMapper = questionMapper;
        this.examMapper = examMapper;
        this.examSubmissionMapper = examSubmissionMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkSubmissionMapper = homeworkSubmissionMapper;
        this.similarityResultMapper = similarityResultMapper;
        this.restTemplate = restTemplate;
    }

    public List<SimilarityResultResponse> checkAgainstOpenSource(ExamUserDetails actor, Long examId, Long questionId) {
        assertTeacherOrAdmin(actor);

        if (!plagiarismCheckConfig.isEnabled()) {
            throw new IllegalStateException("开源代码检测功能未启用");
        }

        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权进行开源代码检测");
        }

        similarityResultMapper.delete(new QueryWrapper<CodeSimilarityResult>()
                .eq("exam_id", examId)
                .eq("source_type", "OPEN_SOURCE")
                .eq(questionId != null, "question_id", questionId));

        QueryWrapper<ExamSubmission> wrapper = new QueryWrapper<>();
        wrapper.eq("exam_id", examId);
        if (questionId != null) {
            wrapper.eq("question_id", questionId);
        }
        wrapper.isNotNull("source_code");
        wrapper.orderByDesc("created_at");

        List<ExamSubmission> submissions = examSubmissionMapper.selectList(wrapper);

        Map<Long, List<ExamSubmission>> submissionsByQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<CodeSimilarityResult> results = new ArrayList<>();

        for (Map.Entry<Long, List<ExamSubmission>> entry : submissionsByQuestion.entrySet()) {
            Long qId = entry.getKey();
            List<ExamSubmission> questionSubmissions = entry.getValue();

            Map<Long, ExamSubmission> latestByStudent = new LinkedHashMap<>();
            for (ExamSubmission sub : questionSubmissions) {
                if (!latestByStudent.containsKey(sub.getStudentId())) {
                    latestByStudent.put(sub.getStudentId(), sub);
                }
            }

            for (ExamSubmission sub : latestByStudent.values()) {
                String language = resolveLanguage(sub.getLanguageId());
                OpenSourceCheckResult checkResult = checkCodeAgainstOpenSource(sub.getSourceCode(), language);

                if (checkResult.score > 0) {
                    CodeSimilarityResult result = new CodeSimilarityResult();
                    result.setExamId(examId);
                    result.setSourceType("OPEN_SOURCE");
                    result.setQuestionId(qId);
                    result.setSubmission1Id(sub.getId());
                    result.setSubmission2Id(null);
                    result.setStudent1Id(sub.getStudentId());
                    result.setStudent2Id(null);
                    result.setSimilarityScore(checkResult.score);
                    result.setAlgorithm("OPEN_SOURCE_CHECK");
                    result.setMatchSource(checkResult.matchSource);
                    result.setDetails("开源代码相似度检测");
                    result.setCreatedAt(LocalDateTime.now());

                    similarityResultMapper.insert(result);
                    results.add(result);
                }
            }
        }

        return convertToResponse(results);
    }

    public List<SimilarityResultResponse> checkHomeworkAgainstOpenSource(ExamUserDetails actor, Long homeworkId, Long questionId) {
        assertTeacherOrAdmin(actor);

        if (!plagiarismCheckConfig.isEnabled()) {
            throw new IllegalStateException("开源代码检测功能未启用");
        }

        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权进行开源代码检测");
        }

        similarityResultMapper.delete(new QueryWrapper<CodeSimilarityResult>()
                .eq("exam_id", homeworkId)
                .eq("source_type", "OPEN_SOURCE")
                .eq(questionId != null, "question_id", questionId));

        QueryWrapper<HomeworkSubmission> wrapper = new QueryWrapper<>();
        wrapper.eq("homework_id", homeworkId);
        if (questionId != null) {
            wrapper.eq("question_id", questionId);
        }
        wrapper.isNotNull("source_code");
        wrapper.orderByDesc("created_at");

        List<HomeworkSubmission> submissions = homeworkSubmissionMapper.selectList(wrapper);

        Map<Long, List<HomeworkSubmission>> submissionsByQuestion = submissions.stream()
                .collect(Collectors.groupingBy(HomeworkSubmission::getQuestionId));

        List<CodeSimilarityResult> results = new ArrayList<>();

        for (Map.Entry<Long, List<HomeworkSubmission>> entry : submissionsByQuestion.entrySet()) {
            Long qId = entry.getKey();
            List<HomeworkSubmission> questionSubmissions = entry.getValue();

            Map<Long, HomeworkSubmission> latestByStudent = new LinkedHashMap<>();
            for (HomeworkSubmission sub : questionSubmissions) {
                if (!latestByStudent.containsKey(sub.getStudentId())) {
                    latestByStudent.put(sub.getStudentId(), sub);
                }
            }

            for (HomeworkSubmission sub : latestByStudent.values()) {
                String language = resolveLanguage(sub.getLanguageId());
                OpenSourceCheckResult checkResult = checkCodeAgainstOpenSource(sub.getSourceCode(), language);

                if (checkResult.score > 0) {
                    CodeSimilarityResult result = new CodeSimilarityResult();
                    result.setExamId(homeworkId);
                    result.setSourceType("OPEN_SOURCE");
                    result.setQuestionId(qId);
                    result.setSubmission1Id(sub.getId());
                    result.setSubmission2Id(null);
                    result.setStudent1Id(sub.getStudentId());
                    result.setStudent2Id(null);
                    result.setSimilarityScore(checkResult.score);
                    result.setAlgorithm("OPEN_SOURCE_CHECK");
                    result.setMatchSource(checkResult.matchSource);
                    result.setDetails("开源代码相似度检测");
                    result.setCreatedAt(LocalDateTime.now());

                    similarityResultMapper.insert(result);
                    results.add(result);
                }
            }
        }

        return convertToResponse(results);
    }

    private OpenSourceCheckResult checkCodeAgainstOpenSource(String sourceCode, String language) {
        if (sourceCode == null || sourceCode.isBlank()) {
            return new OpenSourceCheckResult(0.0, null);
        }

        if (plagiarismCheckConfig.getServiceUrl() != null && !plagiarismCheckConfig.getServiceUrl().isBlank()
                && plagiarismCheckConfig.getApiKey() != null && !plagiarismCheckConfig.getApiKey().isBlank()) {
            double score = checkWithExternalApi(sourceCode, language);
            return new OpenSourceCheckResult(score, plagiarismCheckConfig.getServiceUrl());
        }

        return checkWithLocalPatterns(sourceCode);
    }

    private double checkWithExternalApi(String sourceCode, String language) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + plagiarismCheckConfig.getApiKey());

            Map<String, String> body = new HashMap<>();
            body.put("code", sourceCode);
            body.put("language", language);

            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    plagiarismCheckConfig.getServiceUrl(),
                    entity,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object scoreObj = response.getBody().get("similarity_score");
                if (scoreObj instanceof Number) {
                    return ((Number) scoreObj).doubleValue();
                }
            }
            return 0.0;
        } catch (Exception e) {
            return 0.0;
        }
    }

    private OpenSourceCheckResult checkWithLocalPatterns(String sourceCode) {
        String normalized = normalizeCode(sourceCode);
        Set<String> codeTokens = new HashSet<>(Arrays.asList(normalized.split("\\s+")));

        double maxScore = 0.0;
        String bestMatch = null;

        for (PatternEntry pattern : LOCAL_PATTERNS) {
            String normalizedPattern = normalizeCode(pattern.code);
            Set<String> patternTokens = new HashSet<>(Arrays.asList(normalizedPattern.split("\\s+")));

            Set<String> intersection = new HashSet<>(codeTokens);
            intersection.retainAll(patternTokens);

            Set<String> union = new HashSet<>(codeTokens);
            union.addAll(patternTokens);

            if (!union.isEmpty()) {
                double score = (double) intersection.size() / union.size();
                if (score > maxScore) {
                    maxScore = score;
                    bestMatch = pattern.name;
                }
            }
        }

        return new OpenSourceCheckResult(maxScore, bestMatch);
    }

    private String normalizeCode(String code) {
        String normalized = code.replaceAll("//.*", "");
        normalized = normalized.replaceAll("/\\*[\\s\\S]*?\\*/", "");
        normalized = normalized.replaceAll("\\s+", " ");
        normalized = normalized.trim();
        return normalized.toLowerCase();
    }

    private String resolveLanguage(Integer languageId) {
        if (languageId == null) return "java";
        return switch (languageId) {
            case 4, 27, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62 -> "c";
            case 5, 11, 34, 75 -> "cpp";
            case 7, 13, 26, 36, 41, 43, 68, 72 -> "python";
            case 8, 19, 21, 22, 35, 38, 44, 63 -> "java";
            case 20, 30 -> "javascript";
            default -> "java";
        };
    }

    private List<SimilarityResultResponse> convertToResponse(List<CodeSimilarityResult> results) {
        Map<Long, ExamUser> userCache = new HashMap<>();
        Map<Long, Question> questionCache = new HashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        return results.stream().map(result -> {
            SimilarityResultResponse response = new SimilarityResultResponse();
            response.setId(result.getId());
            response.setExamId(result.getExamId());
            response.setQuestionId(result.getQuestionId());
            response.setStudent1Id(result.getStudent1Id());
            response.setStudent2Id(result.getStudent2Id());
            response.setSimilarityScore(result.getSimilarityScore());
            response.setAlgorithm(result.getAlgorithm());
            response.setMatchSource(result.getMatchSource());

            if (result.getCreatedAt() != null) {
                response.setCreatedAt(result.getCreatedAt().format(formatter));
            }

            if (result.getStudent1Id() != null) {
                ExamUser user1 = userCache.computeIfAbsent(result.getStudent1Id(),
                        id -> userMapper.selectById(id));
                if (user1 != null) {
                    response.setStudent1Name(user1.getRealName() != null ? user1.getRealName() : user1.getUsername());
                }
            }

            if (result.getStudent2Id() != null) {
                ExamUser user2 = userCache.computeIfAbsent(result.getStudent2Id(),
                        id -> userMapper.selectById(id));
                if (user2 != null) {
                    response.setStudent2Name(user2.getRealName() != null ? user2.getRealName() : user2.getUsername());
                }
            }

            Question question = questionCache.computeIfAbsent(result.getQuestionId(),
                    id -> questionMapper.selectById(id));
            if (question != null) {
                response.setQuestionTitle(question.getTitle());
            }

            return response;
        }).sorted((a, b) -> Double.compare(b.getSimilarityScore(), a.getSimilarityScore()))
          .collect(Collectors.toList());
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    private static List<PatternEntry> buildLocalPatterns() {
        List<PatternEntry> patterns = new ArrayList<>();

        patterns.add(new PatternEntry("QUICK_SORT_TEMPLATE",
                "void quickSort(int[] arr, int low, int high) { " +
                "if (low < high) { " +
                "int pi = partition(arr, low, high); " +
                "quickSort(arr, low, pi - 1); " +
                "quickSort(arr, pi + 1, high); " +
                "} } " +
                "int partition(int[] arr, int low, int high) { " +
                "int pivot = arr[high]; " +
                "int i = low - 1; " +
                "for (int j = low; j < high; j++) { " +
                "if (arr[j] <= pivot) { " +
                "i++; " +
                "int temp = arr[i]; " +
                "arr[i] = arr[j]; " +
                "arr[j] = temp; " +
                "} } " +
                "int temp = arr[i + 1]; " +
                "arr[i + 1] = arr[high]; " +
                "arr[high] = temp; " +
                "return i + 1; }"
        ));

        patterns.add(new PatternEntry("BUBBLE_SORT_TEMPLATE",
                "void bubbleSort(int[] arr) { " +
                "int n = arr.length; " +
                "for (int i = 0; i < n - 1; i++) { " +
                "for (int j = 0; j < n - i - 1; j++) { " +
                "if (arr[j] > arr[j + 1]) { " +
                "int temp = arr[j]; " +
                "arr[j] = arr[j + 1]; " +
                "arr[j + 1] = temp; " +
                "} } } }"
        ));

        patterns.add(new PatternEntry("BINARY_SEARCH_TEMPLATE",
                "int binarySearch(int[] arr, int target) { " +
                "int left = 0; " +
                "int right = arr.length - 1; " +
                "while (left <= right) { " +
                "int mid = left + (right - left) / 2; " +
                "if (arr[mid] == target) { " +
                "return mid; " +
                "} else if (arr[mid] < target) { " +
                "left = mid + 1; " +
                "} else { " +
                "right = mid - 1; " +
                "} } " +
                "return -1; }"
        ));

        patterns.add(new PatternEntry("DFS_TEMPLATE",
                "void dfs(int[][] graph, boolean[] visited, int node) { " +
                "visited[node] = true; " +
                "for (int neighbor : graph[node]) { " +
                "if (!visited[neighbor]) { " +
                "dfs(graph, visited, neighbor); " +
                "} } }"
        ));

        patterns.add(new PatternEntry("BFS_TEMPLATE",
                "void bfs(int[][] graph, int start) { " +
                "boolean[] visited = new boolean[graph.length]; " +
                "Queue<Integer> queue = new LinkedList<>(); " +
                "visited[start] = true; " +
                "queue.offer(start); " +
                "while (!queue.isEmpty()) { " +
                "int node = queue.poll(); " +
                "for (int neighbor : graph[node]) { " +
                "if (!visited[neighbor]) { " +
                "visited[neighbor] = true; " +
                "queue.offer(neighbor); " +
                "} } } }"
        ));

        patterns.add(new PatternEntry("MERGE_SORT_TEMPLATE",
                "void mergeSort(int[] arr, int left, int right) { " +
                "if (left < right) { " +
                "int mid = left + (right - left) / 2; " +
                "mergeSort(arr, left, mid); " +
                "mergeSort(arr, mid + 1, right); " +
                "merge(arr, left, mid, right); " +
                "} } " +
                "void merge(int[] arr, int left, int mid, int right) { " +
                "int n1 = mid - left + 1; " +
                "int n2 = right - mid; " +
                "int[] L = new int[n1]; " +
                "int[] R = new int[n2]; " +
                "for (int i = 0; i < n1; i++) L[i] = arr[left + i]; " +
                "for (int j = 0; j < n2; j++) R[j] = arr[mid + 1 + j]; " +
                "int i = 0, j = 0, k = left; " +
                "while (i < n1 && j < n2) { " +
                "if (L[i] <= R[j]) { arr[k] = L[i]; i++; } " +
                "else { arr[k] = R[j]; j++; } " +
                "k++; } " +
                "while (i < n1) { arr[k] = L[i]; i++; k++; } " +
                "while (j < n2) { arr[k] = R[j]; j++; k++; } }"
        ));

        patterns.add(new PatternEntry("INSERTION_SORT_TEMPLATE",
                "void insertionSort(int[] arr) { " +
                "int n = arr.length; " +
                "for (int i = 1; i < n; i++) { " +
                "int key = arr[i]; " +
                "int j = i - 1; " +
                "while (j >= 0 && arr[j] > key) { " +
                "arr[j + 1] = arr[j]; " +
                "j--; } " +
                "arr[j + 1] = key; } }"
        ));

        patterns.add(new PatternEntry("SELECTION_SORT_TEMPLATE",
                "void selectionSort(int[] arr) { " +
                "int n = arr.length; " +
                "for (int i = 0; i < n - 1; i++) { " +
                "int minIdx = i; " +
                "for (int j = i + 1; j < n; j++) { " +
                "if (arr[j] < arr[minIdx]) { " +
                "minIdx = j; } } " +
                "int temp = arr[minIdx]; " +
                "arr[minIdx] = arr[i]; " +
                "arr[i] = temp; } }"
        ));

        patterns.add(new PatternEntry("DIJKSTRA_TEMPLATE",
                "int[] dijkstra(int[][] graph, int src) { " +
                "int n = graph.length; " +
                "int[] dist = new int[n]; " +
                "boolean[] visited = new boolean[n]; " +
                "Arrays.fill(dist, Integer.MAX_VALUE); " +
                "dist[src] = 0; " +
                "for (int count = 0; count < n - 1; count++) { " +
                "int u = minDistance(dist, visited); " +
                "visited[u] = true; " +
                "for (int v = 0; v < n; v++) { " +
                "if (!visited[v] && graph[u][v] != 0 && dist[u] != Integer.MAX_VALUE " +
                "&& dist[u] + graph[u][v] < dist[v]) { " +
                "dist[v] = dist[u] + graph[u][v]; } } } " +
                "return dist; }"
        ));

        patterns.add(new PatternEntry("STACK_TEMPLATE",
                "class Stack { " +
                "private int[] arr; " +
                "private int top; " +
                "private int capacity; " +
                "Stack(int size) { arr = new int[size]; capacity = size; top = -1; } " +
                "void push(int x) { if (isFull()) return; arr[++top] = x; } " +
                "int pop() { if (isEmpty()) return -1; return arr[top--]; } " +
                "int peek() { if (isEmpty()) return -1; return arr[top]; } " +
                "boolean isEmpty() { return top == -1; } " +
                "boolean isFull() { return top == capacity - 1; } }"
        ));

        patterns.add(new PatternEntry("QUEUE_TEMPLATE",
                "class Queue { " +
                "private int[] arr; " +
                "private int front; " +
                "private int rear; " +
                "private int capacity; " +
                "Queue(int size) { arr = new int[size]; capacity = size; front = 0; rear = -1; } " +
                "void enqueue(int x) { if (isFull()) return; arr[++rear] = x; } " +
                "int dequeue() { if (isEmpty()) return -1; return arr[front++]; } " +
                "int peek() { if (isEmpty()) return -1; return arr[front]; } " +
                "boolean isEmpty() { return front > rear; } " +
                "boolean isFull() { return rear == capacity - 1; } }"
        ));

        patterns.add(new PatternEntry("LINKED_LIST_TEMPLATE",
                "class Node { int data; Node next; Node(int d) { data = d; next = null; } } " +
                "class LinkedList { " +
                "Node head; " +
                "void insert(int data) { " +
                "Node newNode = new Node(data); " +
                "newNode.next = head; " +
                "head = newNode; } " +
                "void delete(int key) { " +
                "Node temp = head, prev = null; " +
                "if (temp != null && temp.data == key) { head = temp.next; return; } " +
                "while (temp != null && temp.data != key) { prev = temp; temp = temp.next; } " +
                "if (temp == null) return; " +
                "prev.next = temp.next; } }"
        ));

        patterns.add(new PatternEntry("BINARY_TREE_TEMPLATE",
                "class TreeNode { int val; TreeNode left; TreeNode right; " +
                "TreeNode(int x) { val = x; } } " +
                "void inorder(TreeNode root) { " +
                "if (root != null) { " +
                "inorder(root.left); " +
                "System.out.print(root.val + \" \"); " +
                "inorder(root.right); } } " +
                "void preorder(TreeNode root) { " +
                "if (root != null) { " +
                "System.out.print(root.val + \" \"); " +
                "preorder(root.left); " +
                "preorder(root.right); } } " +
                "void postorder(TreeNode root) { " +
                "if (root != null) { " +
                "postorder(root.left); " +
                "postorder(root.right); " +
                "System.out.print(root.val + \" \"); } }"
        ));

        return patterns;
    }

    private static class PatternEntry {
        final String name;
        final String code;

        PatternEntry(String name, String code) {
            this.name = name;
            this.code = code;
        }
    }

    private static class OpenSourceCheckResult {
        final double score;
        final String matchSource;

        OpenSourceCheckResult(double score, String matchSource) {
            this.score = score;
            this.matchSource = matchSource;
        }
    }
}
