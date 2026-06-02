package com.example.backend.homework.dto;

import java.util.List;

public record SetHomeworkQuestionsRequest(
    List<HomeworkQuestionItemRequest> questions
) {}
