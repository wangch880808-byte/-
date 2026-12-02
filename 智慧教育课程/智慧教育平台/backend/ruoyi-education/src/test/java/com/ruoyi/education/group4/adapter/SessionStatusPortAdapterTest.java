package com.ruoyi.education.group4.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.education.group4.mapper.EduClassSessionMapper;
import com.ruoyi.education.overview.domain.SessionStatus;
import com.ruoyi.education.overview.dto.OverviewWindow;
import com.ruoyi.education.overview.exception.OverviewValidationException;

/**
 * 课堂会话时间窗查询与总览端口适配的回归。
 *
 * <p>覆盖 6-01 约定的口径：会话区间与窗口重叠（左闭右开）、跨天会话、
 * 首尾边界、未来窗口、空结果、ENDED 会话保留、每个请求 key 都有条目、
 * 以及查询异常不被吞掉。</p>
 */
class SessionStatusPortAdapterTest
{
    private static final String JDBC_URL =
            "jdbc:h2:mem:session_status_port;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    /** 服务端当前时点：2026-12-02T12:00:00Z。 */
    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private static SqlSessionFactory sqlSessionFactory;

    private EduClassSessionMapper mapper;

    private SqlSession sqlSession;

    private SessionStatusPortAdapter adapter;

    @BeforeAll
    static void setUpFactory() throws Exception
    {
        DataSource dataSource = new UnpooledDataSource("org.h2.Driver", JDBC_URL, "sa", "");
        Environment environment = new Environment("test", new JdbcTransactionFactory(), dataSource);
        Configuration configuration = new Configuration(environment);
        String resource = "mapper/education/EduClassSessionMapper.xml";
        try (InputStream inputStream = Resources.getResourceAsStream(resource))
        {
            new XMLMapperBuilder(inputStream, configuration, resource, configuration.getSqlFragments()).parse();
        }
        sqlSessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    /**
     * 固定夹具：
     * <ul>
     * <li>1 跨天 ENDED：12-01T23:00 → 12-02T01:00</li>
     * <li>2 RUNNING：12-02T10:00 → 未结束，关联课次 500</li>
     * <li>3 PAUSED：12-02T11:00 → 未结束</li>
     * <li>4 ENDED：12-02T08:00 → 12-02T09:30</li>
     * <li>5 未来 RUNNING：12-03T08:00 → 未结束</li>
     * <li>6 绑定 200 的 ENDED：12-02T05:00 → 12-02T06:00</li>
     * </ul>
     */
    @BeforeEach
    void resetDatabase() throws Exception
    {
        try (Connection connection = DriverManager.getConnection(JDBC_URL, "sa", ""))
        {
            try (Statement statement = connection.createStatement())
            {
                statement.execute("DROP TABLE IF EXISTS edu_class_session");
                statement.execute("DROP TABLE IF EXISTS edu_lesson");
                statement.execute("""
                        CREATE TABLE edu_lesson (
                            id BIGINT PRIMARY KEY,
                            binding_id BIGINT NOT NULL,
                            title VARCHAR(160) NOT NULL
                        )
                        """);
                statement.execute("""
                        CREATE TABLE edu_class_session (
                            id BIGINT PRIMARY KEY,
                            binding_id BIGINT NOT NULL,
                            lesson_id BIGINT,
                            plan_id BIGINT,
                            status VARCHAR(16) NOT NULL,
                            started_by_user_id BIGINT,
                            started_at TIMESTAMP(3),
                            ended_by_user_id BIGINT,
                            ended_at TIMESTAMP(3),
                            created_at TIMESTAMP(3)
                        )
                        """);
            }
            try (PreparedStatement lesson = connection.prepareStatement(
                    "INSERT INTO edu_lesson (id, binding_id, title) VALUES (?, ?, ?)"))
            {
                lesson.setLong(1, 500L);
                lesson.setLong(2, 100L);
                lesson.setString(3, "第一讲");
                lesson.executeUpdate();
            }
            insert(connection, 1L, 100L, null, "ENDED",
                    LocalDateTime.of(2026, 12, 1, 23, 0), LocalDateTime.of(2026, 12, 2, 1, 0));
            insert(connection, 2L, 100L, 500L, "RUNNING",
                    LocalDateTime.of(2026, 12, 2, 10, 0), null);
            insert(connection, 3L, 100L, null, "PAUSED",
                    LocalDateTime.of(2026, 12, 2, 11, 0), null);
            insert(connection, 4L, 100L, null, "ENDED",
                    LocalDateTime.of(2026, 12, 2, 8, 0), LocalDateTime.of(2026, 12, 2, 9, 30));
            insert(connection, 5L, 100L, null, "RUNNING",
                    LocalDateTime.of(2026, 12, 3, 8, 0), null);
            insert(connection, 6L, 200L, null, "ENDED",
                    LocalDateTime.of(2026, 12, 2, 5, 0), LocalDateTime.of(2026, 12, 2, 6, 0));
        }
        sqlSession = sqlSessionFactory.openSession();
        mapper = sqlSession.getMapper(EduClassSessionMapper.class);
        adapter = new SessionStatusPortAdapter(mapper, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void returnsEveryRequestedBindingKeyEvenWhenNoSessionMatches()
    {
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L, 300L),
                window("2026-12-02T00:00:00Z", "2026-12-02T02:00:00Z"));

        assertEquals(2, result.size());
        assertTrue(result.containsKey(300L));
        assertTrue(result.get(300L).isEmpty());
        // 跨天会话 1 与窗口 [00:00, 02:00) 重叠
        assertEquals(List.of(1L), ids(result.get(100L)));
        assertTrue(result.get(100L).get(0).startedAt().isBefore(Instant.parse("2026-12-02T00:00:00Z")));
    }

    @Test
    void keepsRunningPausedAndEndedWithOriginalStatus()
    {
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L),
                window("2026-12-02T09:00:00Z", "2026-12-02T12:00:00Z"));

        // 按 started_at 升序：4 (08:00, ENDED)、2 (10:00, RUNNING)、3 (11:00, PAUSED)
        assertEquals(List.of(4L, 2L, 3L), ids(result.get(100L)));
        assertEquals("ENDED", result.get(100L).get(0).status());
        assertEquals("RUNNING", result.get(100L).get(1).status());
        assertEquals("PAUSED", result.get(100L).get(2).status());
    }

    @Test
    void joinsLessonTitleAndKeepsNullableFields()
    {
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L),
                window("2026-12-02T09:30:00Z", "2026-12-02T10:30:00Z"));

        List<SessionStatus> sessions = result.get(100L);
        assertEquals(1, sessions.size());
        assertEquals(Long.valueOf(500L), sessions.get(0).lessonId());
        assertEquals("第一讲", sessions.get(0).lessonTitle());
    }

    @Test
    void excludesSessionStartingExactlyAtWindowEnd()
    {
        // 会话 2 在 10:00 开始，窗口右端 10:00 不含；会话 4 仍在窗口内
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L),
                window("2026-12-02T07:00:00Z", "2026-12-02T10:00:00Z"));

        assertEquals(List.of(4L), ids(result.get(100L)));
    }

    @Test
    void excludesSessionEndingExactlyAtWindowStart()
    {
        // 会话 4 在 09:30 结束，窗口左端 09:30 要求 ended_at > startsAt，等于不算重叠
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L),
                window("2026-12-02T09:30:00Z", "2026-12-02T12:00:00Z"));

        assertEquals(List.of(2L, 3L), ids(result.get(100L)));
    }

    @Test
    void includesSessionRunningAcrossWholeWindow()
    {
        // 会话 2 从 10:00 起一直未结束，覆盖整个窗口
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L, 200L),
                window("2026-12-02T10:30:00Z", "2026-12-02T11:30:00Z"));

        assertEquals(List.of(2L, 3L), ids(result.get(100L)));
        assertTrue(result.get(200L).isEmpty());
    }

    @Test
    void futureWindowReturnsEmptyListsWithoutExtrapolatingOpenSessions()
    {
        // 未结束会话的 ended_at 为空，若参与重叠判定会被外推到未来；必须返回空。
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L, 200L),
                window("2026-12-03T00:00:00Z", "2026-12-03T12:00:00Z"));

        assertEquals(2, result.size());
        assertTrue(result.get(100L).isEmpty());
        assertTrue(result.get(200L).isEmpty());
    }

    @Test
    void partiallyFutureWindowStillQueriesCurrentSessions()
    {
        // 窗口跨过当前时点：不短路，仍按重叠口径返回当前进行中的会话
        Map<Long, List<SessionStatus>> result = adapter.findSessions(List.of(100L),
                window("2026-12-02T11:30:00Z", "2026-12-02T13:00:00Z"));

        assertEquals(List.of(2L, 3L), ids(result.get(100L)));
    }

    @Test
    void rejectsEmptyBindingIds()
    {
        assertThrows(OverviewValidationException.class,
                () -> adapter.findSessions(List.of(), window("2026-12-02T00:00:00Z", "2026-12-02T01:00:00Z")));
    }

    @Test
    void rejectsNullBindingId()
    {
        assertThrows(OverviewValidationException.class,
                () -> adapter.findSessions(java.util.Arrays.asList(100L, null),
                        window("2026-12-02T00:00:00Z", "2026-12-02T01:00:00Z")));
    }

    @Test
    void rejectsNullWindow()
    {
        assertThrows(OverviewValidationException.class, () -> adapter.findSessions(List.of(100L), null));
    }

    @Test
    void mapperReturningNullIsUnavailableNotEmptyData()
    {
        // 空列表表示「窗口内没有课堂」；null 表示查询层没有正常返回，必须抛给 Guard 记 UNAVAILABLE。
        EduClassSessionMapper nullMapper = mock(EduClassSessionMapper.class);
        when(nullMapper.selectSessionsInWindow(anyCollection(), any(), any())).thenReturn(null);
        SessionStatusPortAdapter nullAdapter =
                new SessionStatusPortAdapter(nullMapper, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(IllegalStateException.class, () -> nullAdapter.findSessions(List.of(100L, 200L),
                window("2026-12-02T00:00:00Z", "2026-12-02T01:00:00Z")));
    }

    @Test
    void mapperFailurePropagatesInsteadOfReturningEmptyLists()
    {
        EduClassSessionMapper failing = mock(EduClassSessionMapper.class);
        when(failing.selectSessionsInWindow(anyCollection(), any(), any()))
                .thenThrow(new IllegalStateException("db down"));
        SessionStatusPortAdapter failingAdapter =
                new SessionStatusPortAdapter(failing, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(IllegalStateException.class, () -> failingAdapter.findSessions(List.of(100L),
                window("2026-12-02T00:00:00Z", "2026-12-02T01:00:00Z")));
    }

    private static OverviewWindow window(String startsAt, String endsAt)
    {
        return new OverviewWindow(Instant.parse(startsAt), Instant.parse(endsAt));
    }

    private static List<Long> ids(List<SessionStatus> sessions)
    {
        return sessions.stream().map(SessionStatus::sessionId).toList();
    }

    private static void insert(Connection connection, long id, long bindingId, Long lessonId,
            String status, LocalDateTime startedAt, LocalDateTime endedAt) throws Exception
    {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO edu_class_session
                    (id, binding_id, lesson_id, status, started_at, ended_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """))
        {
            statement.setLong(1, id);
            statement.setLong(2, bindingId);
            if (lessonId == null)
            {
                statement.setNull(3, java.sql.Types.BIGINT);
            }
            else
            {
                statement.setLong(3, lessonId);
            }
            statement.setString(4, status);
            statement.setTimestamp(5, Timestamp.valueOf(startedAt));
            if (endedAt == null)
            {
                statement.setNull(6, java.sql.Types.TIMESTAMP);
            }
            else
            {
                statement.setTimestamp(6, Timestamp.valueOf(endedAt));
            }
            statement.setTimestamp(7, Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 0, 0)));
            statement.executeUpdate();
        }
    }
}
