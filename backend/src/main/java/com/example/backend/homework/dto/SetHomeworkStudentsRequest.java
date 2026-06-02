package com.example.backend.homework.dto;

import java.util.List;

public record SetHomeworkStudentsRequest(
    List<Long> studentIds
) {}
