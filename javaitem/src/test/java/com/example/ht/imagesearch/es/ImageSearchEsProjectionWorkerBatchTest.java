package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ImageSearchEsProjectionWorker.ProjectionTask;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * 批量完成/失败语句的等价性与语句数回归：防止回退成"每条任务一次 UPDATE"。
 *
 * <p>用记录用的 {@link JdbcTemplate} 子类而不是 Mockito 捕获，避免 varargs
 * {@code update(String, Object...)} 在 {@code ArgumentCaptor} 上的展开歧义。
 */
class ImageSearchEsProjectionWorkerBatchTest {

    private static final String TOKEN = "tok123";

    private static ProjectionTask task(long id, int retryCount) {
        return new ProjectionTask(id, "key-" + id, id * 10, "UPSERT", retryCount);
    }

    private static List<ProjectionTask> tasks(int count, int retryCount) {
        List<ProjectionTask> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(task(i, retryCount));
        }
        return list;
    }

    private static ImageSearchEsProjectionWorker worker(
            RecordingJdbcTemplate jdbcTemplate, Integer maxRetries) {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        if (maxRetries != null) {
            config.setElasticsearchTaskMaxRetries(maxRetries);
        }
        return new ImageSearchEsProjectionWorker(
                jdbcTemplate, config, mock(ImageSearchElasticsearchClient.class));
    }

    @Test
    void completeTasksUsesOneStatementForTwoHundredTasks() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate();
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        worker.completeTasks(tasks(200, 0), TOKEN);

        assertEquals(1, jdbcTemplate.statements.size(), "批 200 只应发 1 条完成语句（改前是 200 条）");
        String statement = jdbcTemplate.statements.get(0);
        assertTrue(statement.contains("(id, task_key) IN ("), statement);
        assertTrue(statement.contains("status=1 AND lease_token=?"), statement);
        assertTrue(statement.contains(
                "status=CASE WHEN claimed_version=event_version THEN 2 ELSE 0 END"), statement);
        assertTrue(statement.contains(
                "retry_count=CASE WHEN claimed_version=event_version THEN retry_count ELSE 0 END"), statement);
        assertEquals(200, occurrences(statement, "(?,?)"), "守卫必须逐一列出 200 组 (id,task_key)");

        Object[] args = jdbcTemplate.argumentRows.get(0);
        assertEquals(401, args.length, "1 个 token + 200 组 (id,task_key)");
        assertEquals(TOKEN, args[0]);
        assertEquals(1L, args[1]);
        assertEquals("key-1", args[2]);
        assertEquals(200L, args[399]);
        assertEquals("key-200", args[400]);
    }

    @Test
    void completeTasksSplitsLongBatchesToKeepParameterCountBounded() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate();
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        worker.completeTasks(tasks(1200, 0), TOKEN);

        assertEquals(3, jdbcTemplate.statements.size(), "1200 条按 500/片切成 3 条语句");
        for (String statement : jdbcTemplate.statements) {
            assertTrue(statement.contains("(id, task_key) IN ("), statement);
        }
        assertEquals(500, jdbcTemplate.argumentRows.get(0).length / 2);
        assertEquals(500, jdbcTemplate.argumentRows.get(1).length / 2);
        assertEquals(200, jdbcTemplate.argumentRows.get(2).length / 2);
    }

    @Test
    void completeTasksThrowsWhenGuardDidNotMatchEveryTask() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate(199);
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        assertThrows(IllegalStateException.class, () -> worker.completeTasks(tasks(200, 0), TOKEN));
    }

    @Test
    void completeTasksOnEmptyBatchIssuesNothing() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate(0);
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        worker.completeTasks(new ArrayList<>(), TOKEN);

        assertEquals(0, jdbcTemplate.statements.size());
    }

    @Test
    void failTasksGroupsByClaimedRetryCountAndPreservesBackoffPerRow() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate(1);
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        List<ProjectionTask> batch = new ArrayList<>();
        batch.add(task(1, 0));
        batch.add(task(2, 0));
        batch.add(task(3, 2));
        batch.add(task(4, 2));
        batch.add(task(5, 2));

        worker.failTasks(batch, TOKEN, new RuntimeException("boom"));

        assertEquals(2, jdbcTemplate.statements.size(), "5 条按认领 retry_count 分成 2 组 → 2 条语句");
        String sqlWithRetryOne = jdbcTemplate.statements.get(0);
        assertTrue(sqlWithRetryOne.contains("claimed_version<>event_version"), sqlWithRetryOne);

        // 组 1：认领 retry_count=0 → 写入 1、退避 30*2^0=30 秒、目标状态 3
        Object[] first = jdbcTemplate.argumentRows.get(0);
        assertEquals(3, first[0], "目标状态：未达上限写 3");
        assertEquals(1, first[1], "写入 retry_count = 认领值 + 1");
        assertEquals(30, first[2], "退避 = min(3600, 30*2^min(认领值,7))");
        assertEquals(TOKEN, first[4], "WHERE 守卫仍是本轮租约");
        assertEquals(2, occurrences(jdbcTemplate.statements.get(0), "(?,?)"), "组内 2 行合并成 1 条语句");

        // 组 2：认领 retry_count=2 → 写入 3、退避 30*2^2=120 秒
        Object[] second = jdbcTemplate.argumentRows.get(1);
        assertEquals(3, second[0]);
        assertEquals(3, second[1]);
        assertEquals(120, second[2]);
        assertEquals(3, occurrences(jdbcTemplate.statements.get(1), "(?,?)"));
    }

    @Test
    void failTasksMarksDeadLetterRowsWhenRetryBudgetIsExhausted() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate(1);
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, 3);

        worker.failTasks(tasks(1, 2), TOKEN, new IllegalArgumentException("bad"));

        Object[] args = jdbcTemplate.argumentRows.get(0);
        assertEquals(4, args[0], "认领 2 + 1 >= 上限 3 → 终态 4（死信）");
        assertEquals(3, args[1]);
        assertEquals(120, args[2]);
        assertEquals("IllegalArgumentException: bad", args[3]);
        assertEquals(TOKEN, args[4]);
    }

    @Test
    void failTasksKeepsPerRowBackoffWhenRetryCountsDifferAcrossTheBatch() {
        RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate(1);
        ImageSearchEsProjectionWorker worker = worker(jdbcTemplate, null);

        List<ProjectionTask> batch = new ArrayList<>();
        for (int retry = 0; retry <= 7; retry++) {
            batch.add(task(retry + 1, retry));
        }

        worker.failTasks(batch, TOKEN, new RuntimeException("boom"));

        // 8 个不同认领 retry_count → 8 条语句（改前 8 条），且退避逐行按下标公式
        assertEquals(8, jdbcTemplate.statements.size());
        int[] expectedBackoff = {30, 60, 120, 240, 480, 960, 1920, 3600};
        for (int i = 0; i < expectedBackoff.length; i++) {
            assertEquals(i + 1, jdbcTemplate.argumentRows.get(i)[1], "retry_count 写入值");
            assertEquals(expectedBackoff[i], jdbcTemplate.argumentRows.get(i)[2], "退避秒数");
        }
    }

    private static int occurrences(String haystack, String needle) {
        int count = 0;
        int index = haystack.indexOf(needle);
        while (index >= 0) {
            count++;
            index = haystack.indexOf(needle, index + needle.length());
        }
        return count;
    }

    /** 记录每次 update 的 SQL 与参数，不触碰任何 DataSource。 */
    private static final class RecordingJdbcTemplate extends JdbcTemplate {
        private final List<String> statements = new ArrayList<>();
        private final List<Object[]> argumentRows = new ArrayList<>();
        /** >=0 时固定返回该影响行数（用于模拟守卫未命中）；<0 时按语句结构推断自然行数。 */
        private final int fixedAffectedRows;

        private RecordingJdbcTemplate(int fixedAffectedRows) {
            this.fixedAffectedRows = fixedAffectedRows;
        }

        private RecordingJdbcTemplate() {
            this(-1);
        }

        @Override
        public int update(String sql, Object... args) {
            statements.add(sql);
            argumentRows.add(args);
            return fixedAffectedRows >= 0 ? fixedAffectedRows : inferAffectedRows(sql, args);
        }

        private static int inferAffectedRows(String sql, Object[] args) {
            // 完成语句：1 个 token 前导参数；失败语句：5 个前导参数，其余都是 (id,task_key) 对。
            int leading = sql.contains("INTERVAL ? SECOND") ? 5 : 1;
            return Math.max(0, (args.length - leading) / 2);
        }
    }
}
