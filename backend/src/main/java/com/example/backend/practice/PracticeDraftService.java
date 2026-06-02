package com.example.backend.practice;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.PracticeDraftMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PracticeDraftService {

    private final PracticeDraftMapper practiceDraftMapper;

    public PracticeDraftService(PracticeDraftMapper practiceDraftMapper) {
        this.practiceDraftMapper = practiceDraftMapper;
    }

    public void saveDraft(Long userId, Long questionId, String content, Integer languageId) {
        PracticeDraft existing = practiceDraftMapper.selectOne(
            new QueryWrapper<PracticeDraft>()
                .eq("user_id", userId)
                .eq("question_id", questionId)
        );
        if (existing != null) {
            existing.setContent(content);
            existing.setLanguageId(languageId);
            existing.setUpdatedAt(LocalDateTime.now());
            practiceDraftMapper.updateById(existing);
        } else {
            PracticeDraft draft = new PracticeDraft();
            draft.setUserId(userId);
            draft.setQuestionId(questionId);
            draft.setContent(content);
            draft.setLanguageId(languageId);
            draft.setUpdatedAt(LocalDateTime.now());
            practiceDraftMapper.insert(draft);
        }
    }

    public PracticeDraft getDraft(Long userId, Long questionId) {
        return practiceDraftMapper.selectOne(
            new QueryWrapper<PracticeDraft>()
                .eq("user_id", userId)
                .eq("question_id", questionId)
        );
    }

    public Map<Long, String> listDrafts(Long userId) {
        List<PracticeDraft> drafts = practiceDraftMapper.selectList(
            new QueryWrapper<PracticeDraft>()
                .eq("user_id", userId)
        );
        Map<Long, String> result = new HashMap<>();
        for (PracticeDraft draft : drafts) {
            result.put(draft.getQuestionId(), draft.getContent());
        }
        return result;
    }

    public void deleteDraft(Long userId, Long questionId) {
        practiceDraftMapper.delete(
            new QueryWrapper<PracticeDraft>()
                .eq("user_id", userId)
                .eq("question_id", questionId)
        );
    }
}
