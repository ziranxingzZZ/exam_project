package com.example.backend.common;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.OperationLogMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class OperationLogService {
    private final OperationLogMapper operationLogMapper;

    public OperationLogService(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    public void save(OperationLog log) {
        log.setCreatedAt(LocalDateTime.now());
        operationLogMapper.insert(log);
    }

    public List<OperationLog> list(ExamUserDetails actor) {
        assertAdmin(actor);
        return operationLogMapper.selectList(
                new QueryWrapper<OperationLog>().orderByDesc("id")
        );
    }

    public List<OperationLog> search(ExamUserDetails actor, Long userId, String module, LocalDateTime startTime, LocalDateTime endTime) {
        assertAdmin(actor);
        QueryWrapper<OperationLog> qw = buildSearchWrapper(userId, module, startTime, endTime);
        qw.orderByDesc("created_at");
        return operationLogMapper.selectList(qw);
    }

    public PageResult<OperationLog> searchPaged(ExamUserDetails actor,
                                                Long userId,
                                                String module,
                                                LocalDateTime startTime,
                                                LocalDateTime endTime,
                                                long page,
                                                long size) {
        assertAdmin(actor);
        long safePage = normalizePage(page);
        long safeSize = normalizeSize(size);
        QueryWrapper<OperationLog> countQw = buildSearchWrapper(userId, module, startTime, endTime);
        long total = operationLogMapper.selectCount(countQw);
        long offset = (safePage - 1) * safeSize;

        QueryWrapper<OperationLog> pageQw = buildSearchWrapper(userId, module, startTime, endTime);
        pageQw.orderByDesc("created_at").last("LIMIT " + safeSize + " OFFSET " + offset);
        List<OperationLog> records = operationLogMapper.selectList(pageQw);
        return PageResult.ok(records, total, safePage, safeSize);
    }

    private QueryWrapper<OperationLog> buildSearchWrapper(Long userId, String module, LocalDateTime startTime, LocalDateTime endTime) {
        QueryWrapper<OperationLog> qw = new QueryWrapper<>();
        if (userId != null) {
            qw.eq("user_id", userId);
        }
        if (module != null && !module.isBlank()) {
            qw.eq("module", module.trim());
        }
        if (startTime != null) {
            qw.ge("created_at", startTime);
        }
        if (endTime != null) {
            qw.le("created_at", endTime);
        }
        return qw;
    }

    public OperationLog getByIdOrThrow(ExamUserDetails actor, Long logId) {
        assertAdmin(actor);
        OperationLog log = operationLogMapper.selectById(logId);
        if (log == null) {
            throw new IllegalArgumentException("日志不存在");
        }
        return log;
    }

    public List<OperationLog> listByUserId(ExamUserDetails actor, Long userId) {
        assertAdmin(actor);
        return operationLogMapper.selectList(
                new QueryWrapper<OperationLog>()
                        .eq("user_id", userId)
                        .orderByDesc("id")
        );
    }

    public List<OperationLog> listByModule(ExamUserDetails actor, String module) {
        assertAdmin(actor);
        return operationLogMapper.selectList(
                new QueryWrapper<OperationLog>()
                        .eq("module", module)
                        .orderByDesc("id")
        );
    }

    private void assertAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("权限不足");
        }
    }

    private long normalizePage(long page) {
        return page <= 0 ? 1 : page;
    }

    private long normalizeSize(long size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 200);
    }

    @org.springframework.transaction.annotation.Transactional
    public int cleanOldLogs(ExamUserDetails actor, int retainDays) {
        assertAdmin(actor);
        if (retainDays <= 0) {
            throw new IllegalArgumentException("保留天数必须大于0");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retainDays);
        QueryWrapper<OperationLog> qw = new QueryWrapper<OperationLog>()
                .lt("created_at", cutoff);
        int count = operationLogMapper.selectCount(qw).intValue();
        if (count > 0) {
            operationLogMapper.delete(qw);
        }
        return count;
    }

    @org.springframework.transaction.annotation.Transactional
    public int archiveOldLogs(ExamUserDetails actor, int archiveBeforeDays) {
        assertAdmin(actor);
        if (archiveBeforeDays <= 0) {
            throw new IllegalArgumentException("归档天数必须大于0");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(archiveBeforeDays);
        QueryWrapper<OperationLog> qw = new QueryWrapper<OperationLog>()
                .lt("created_at", cutoff);
        return operationLogMapper.selectCount(qw).intValue();
    }

    public long countLogsOlderThan(int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        return operationLogMapper.selectCount(
                new QueryWrapper<OperationLog>().lt("created_at", cutoff));
    }
}
