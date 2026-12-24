package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageResult;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.entity.BaseVisitCountAdjustLog;
import com.example.ht.mapper.BaseVisitCountAdjustLogMapper;
import com.example.ht.service.BaseVisitCountAdjustLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 店铺人气基数调整日志 Service 实现
 *
 * @author ht
 * @since 2026-07-11
 */
@Slf4j
@Service
public class BaseVisitCountAdjustLogServiceImpl
        extends ServiceImpl<BaseVisitCountAdjustLogMapper, BaseVisitCountAdjustLog>
        implements BaseVisitCountAdjustLogService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private SysDocService sysDocService;

    @Override
    public boolean save(BaseVisitCountAdjustLog log) {
        return this.baseMapper.insert(log) > 0;
    }

    @Override
    public PageResult<BaseVisitCountAdjustLog> pageHistory(int page, int size, String keyword,
                                                           Long userId, String startTime, String endTime) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        String trimmedKeyword = StringUtils.isBlank(keyword) ? null : keyword.trim();
        LocalDateTime parsedStartTime = parseDateTime(startTime, false);
        LocalDateTime parsedEndTime = parseDateTime(endTime, true);
        long offset = (long) (safePage - 1) * safeSize;

        List<BaseVisitCountAdjustLog> items = this.baseMapper.selectHistoryPage(
                offset, safeSize, trimmedKeyword, userId, parsedStartTime, parsedEndTime);
        resolveAvatarUrls(items);
        long total = this.baseMapper.selectHistoryCount(
                trimmedKeyword, userId, parsedStartTime, parsedEndTime);
        return new PageResult<>(
                items,
                total,
                safePage,
                safeSize
        );
    }

    /**
     * 头像解析：优先用 avatar_doc_id 解析，解析不到时保留 avatar_url，
     * 与用户资料/用户列表接口的优先级保持一致。
     */
    private void resolveAvatarUrls(List<BaseVisitCountAdjustLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        List<Long> docIds = logs.stream()
                .map(BaseVisitCountAdjustLog::getAvatarDocId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (docIds.isEmpty()) {
            return;
        }
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
        for (BaseVisitCountAdjustLog log : logs) {
            if (log.getAvatarDocId() == null) {
                continue;
            }
            String url = urlMap.get(log.getAvatarDocId());
            if (StringUtils.isNotBlank(url)) {
                log.setAvatarUrl(url);
            }
        }
    }

    private LocalDateTime parseDateTime(String value, boolean endOfDay) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            if (trimmed.length() == 10) {
                LocalDate date = LocalDate.parse(trimmed);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            return LocalDateTime.parse(trimmed, DATE_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            log.warn("忽略无效的人气历史时间筛选参数: {}", value);
            return null;
        }
    }
}
