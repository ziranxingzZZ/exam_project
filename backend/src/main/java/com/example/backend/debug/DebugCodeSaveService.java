package com.example.backend.debug;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.DebugCodeSaveMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DebugCodeSaveService {

    private final DebugCodeSaveMapper debugCodeSaveMapper;

    public DebugCodeSaveService(DebugCodeSaveMapper debugCodeSaveMapper) {
        this.debugCodeSaveMapper = debugCodeSaveMapper;
    }

    @Transactional
    public DebugCodeSave save(Long userId, Integer languageId, String sourceCode, String stdin, String name) {
        DebugCodeSave save = new DebugCodeSave();
        save.setUserId(userId);
        save.setLanguageId(languageId);
        save.setSourceCode(sourceCode);
        save.setStdin(stdin);
        save.setName(name != null ? name : "未命名代码");
        save.setCreatedAt(LocalDateTime.now());
        save.setUpdatedAt(LocalDateTime.now());
        debugCodeSaveMapper.insert(save);
        return save;
    }

    @Transactional
    public DebugCodeSave update(Long userId, Long saveId, Integer languageId, String sourceCode, String stdin, String name) {
        DebugCodeSave save = debugCodeSaveMapper.selectById(saveId);
        if (save == null || !save.getUserId().equals(userId)) {
            throw new IllegalArgumentException("保存记录不存在");
        }
        if (languageId != null) {
            save.setLanguageId(languageId);
        }
        if (sourceCode != null) {
            save.setSourceCode(sourceCode);
        }
        if (stdin != null) {
            save.setStdin(stdin);
        }
        if (name != null) {
            save.setName(name);
        }
        save.setUpdatedAt(LocalDateTime.now());
        debugCodeSaveMapper.updateById(save);
        return save;
    }

    public List<DebugCodeSave> listByUser(Long userId) {
        return debugCodeSaveMapper.selectList(
                new QueryWrapper<DebugCodeSave>()
                        .eq("user_id", userId)
                        .orderByDesc("updated_at"));
    }

    public DebugCodeSave getById(Long userId, Long saveId) {
        DebugCodeSave save = debugCodeSaveMapper.selectById(saveId);
        if (save == null || !save.getUserId().equals(userId)) {
            throw new IllegalArgumentException("保存记录不存在");
        }
        return save;
    }

    @Transactional
    public void delete(Long userId, Long saveId) {
        DebugCodeSave save = debugCodeSaveMapper.selectById(saveId);
        if (save != null && save.getUserId().equals(userId)) {
            debugCodeSaveMapper.deleteById(saveId);
        }
    }
}
