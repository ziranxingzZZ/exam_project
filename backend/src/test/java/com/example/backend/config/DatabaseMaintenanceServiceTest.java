package com.example.backend.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.sql.*;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("数据库维护服务测试")
class DatabaseMaintenanceServiceTest {

    @Mock
    private DataSource dataSource;
    @Mock
    private Connection connection;
    @Mock
    private Statement statement;
    @Mock
    private ResultSet resultSet;
    @Mock
    private ResultSetMetaData metaData;

    @InjectMocks
    private DatabaseMaintenanceService service;

    @BeforeEach
    void setUp() throws SQLException {
        lenient().when(dataSource.getConnection()).thenReturn(connection);
        lenient().when(connection.createStatement()).thenReturn(statement);
    }

    @Nested
    @DisplayName("获取表状态")
    class GetTableStatus {

        @Test
        @DisplayName("成功获取表状态列表")
        void successGetTableStatus() throws SQLException {
            when(statement.executeQuery("SHOW TABLE STATUS")).thenReturn(resultSet);
            when(resultSet.getMetaData()).thenReturn(metaData);
            when(metaData.getColumnCount()).thenReturn(2);
            when(metaData.getColumnLabel(1)).thenReturn("Name");
            when(metaData.getColumnLabel(2)).thenReturn("Rows");
            when(resultSet.next()).thenReturn(true, true, false);
            when(resultSet.getObject(1)).thenReturn("users", "exams");
            when(resultSet.getObject(2)).thenReturn(100, 50);

            List<Map<String, Object>> result = service.getTableStatus();

            assertEquals(2, result.size());
            assertEquals("users", result.get(0).get("Name"));
            assertEquals("exams", result.get(1).get("Name"));
        }

        @Test
        @DisplayName("无表时返回空列表")
        void emptyTableStatus() throws SQLException {
            when(statement.executeQuery("SHOW TABLE STATUS")).thenReturn(resultSet);
            when(resultSet.getMetaData()).thenReturn(metaData);
            when(metaData.getColumnCount()).thenReturn(1);
            when(resultSet.next()).thenReturn(false);

            List<Map<String, Object>> result = service.getTableStatus();

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery("SHOW TABLE STATUS")).thenThrow(new SQLException("连接失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.getTableStatus());
            assertTrue(ex.getMessage().contains("获取表状态失败"));
        }
    }

    @Nested
    @DisplayName("分析表")
    class AnalyzeTable {

        @Test
        @DisplayName("成功分析表")
        void successAnalyzeTable() throws SQLException {
            when(statement.executeQuery("ANALYZE TABLE users")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Table")).thenReturn("users");
            when(resultSet.getString("Op")).thenReturn("analyze");
            when(resultSet.getString("Msg_type")).thenReturn("status");
            when(resultSet.getString("Msg_text")).thenReturn("OK");

            Map<String, Object> result = service.analyzeTable("users");

            assertEquals("users", result.get("table"));
            assertEquals("OK", result.get("msgText"));
        }

        @Test
        @DisplayName("表名为null时抛出IllegalArgumentException")
        void nullTableName() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.analyzeTable(null));
            assertEquals("表名不能为空", ex.getMessage());
        }

        @Test
        @DisplayName("表名为空字符串时抛出IllegalArgumentException")
        void emptyTableName() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.analyzeTable(""));
            assertEquals("表名不能为空", ex.getMessage());
        }

        @Test
        @DisplayName("表名含非法字符时抛出IllegalArgumentException")
        void invalidTableName() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.analyzeTable("users; DROP TABLE exams"));
            assertTrue(ex.getMessage().contains("无效的表名"));
        }

        @Test
        @DisplayName("表名以数字开头时抛出IllegalArgumentException")
        void tableNameStartsWithNumber() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.analyzeTable("1users"));
            assertTrue(ex.getMessage().contains("无效的表名"));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery("ANALYZE TABLE users")).thenThrow(new SQLException("分析失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.analyzeTable("users"));
            assertTrue(ex.getMessage().contains("分析表失败"));
        }
    }

    @Nested
    @DisplayName("优化表")
    class OptimizeTable {

        @Test
        @DisplayName("成功优化表")
        void successOptimizeTable() throws SQLException {
            when(statement.executeQuery("OPTIMIZE TABLE users")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Table")).thenReturn("users");
            when(resultSet.getString("Op")).thenReturn("optimize");
            when(resultSet.getString("Msg_type")).thenReturn("status");
            when(resultSet.getString("Msg_text")).thenReturn("OK");

            Map<String, Object> result = service.optimizeTable("users");

            assertEquals("users", result.get("table"));
            assertEquals("OK", result.get("msgText"));
        }

        @Test
        @DisplayName("表名无效时抛出IllegalArgumentException")
        void invalidTableName() {
            assertThrows(IllegalArgumentException.class, () -> service.optimizeTable("drop table"));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery("OPTIMIZE TABLE users")).thenThrow(new SQLException("优化失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.optimizeTable("users"));
            assertTrue(ex.getMessage().contains("优化表失败"));
        }
    }

    @Nested
    @DisplayName("获取慢查询信息")
    class GetSlowQueries {

        @Test
        @DisplayName("成功获取慢查询信息")
        void successGetSlowQueries() throws SQLException {
            ResultSet rs1 = mock(ResultSet.class);
            ResultSet rs2 = mock(ResultSet.class);
            ResultSet rs3 = mock(ResultSet.class);

            when(statement.executeQuery("SHOW VARIABLES LIKE 'slow_query%'")).thenReturn(rs1);
            when(rs1.next()).thenReturn(true, false);
            when(rs1.getString("Variable_name")).thenReturn("slow_query_log");
            when(rs1.getString("Value")).thenReturn("ON");

            when(statement.executeQuery("SHOW VARIABLES LIKE 'long_query_time'")).thenReturn(rs2);
            when(rs2.next()).thenReturn(true, false);
            when(rs2.getString("Variable_name")).thenReturn("long_query_time");
            when(rs2.getString("Value")).thenReturn("10");

            when(statement.executeQuery("SHOW STATUS LIKE 'Slow_queries'")).thenReturn(rs3);
            when(rs3.next()).thenReturn(true, false);
            when(rs3.getString("Variable_name")).thenReturn("Slow_queries");
            when(rs3.getString("Value")).thenReturn("5");

            List<Map<String, Object>> result = service.getSlowQueries();

            assertEquals(3, result.size());
            assertEquals("variable", result.get(0).get("category"));
            assertEquals("status", result.get(2).get("category"));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery(anyString())).thenThrow(new SQLException("查询失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.getSlowQueries());
            assertTrue(ex.getMessage().contains("获取慢查询信息失败"));
        }
    }

    @Nested
    @DisplayName("获取索引信息")
    class GetIndexInfo {

        @Test
        @DisplayName("成功获取索引信息")
        void successGetIndexInfo() throws SQLException {
            when(statement.executeQuery("SHOW INDEX FROM users")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Table")).thenReturn("users");
            when(resultSet.getBoolean("Non_unique")).thenReturn(false);
            when(resultSet.getString("Key_name")).thenReturn("PRIMARY");
            when(resultSet.getInt("Seq_in_index")).thenReturn(1);
            when(resultSet.getString("Column_name")).thenReturn("id");
            when(resultSet.getString("Collation")).thenReturn("A");
            when(resultSet.getLong("Cardinality")).thenReturn(100L);
            when(resultSet.getObject("Sub_part")).thenReturn(null);
            when(resultSet.getString("Null")).thenReturn("");
            when(resultSet.getString("Index_type")).thenReturn("BTREE");
            when(resultSet.getString("Comment")).thenReturn("");

            List<Map<String, Object>> result = service.getIndexInfo("users");

            assertEquals(1, result.size());
            assertEquals("PRIMARY", result.get(0).get("indexName"));
            assertEquals("BTREE", result.get(0).get("indexType"));
        }

        @Test
        @DisplayName("表名无效时抛出IllegalArgumentException")
        void invalidTableName() {
            assertThrows(IllegalArgumentException.class, () -> service.getIndexInfo("invalid-name"));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery("SHOW INDEX FROM users")).thenThrow(new SQLException("查询失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.getIndexInfo("users"));
            assertTrue(ex.getMessage().contains("获取索引信息失败"));
        }
    }

    @Nested
    @DisplayName("获取表结构")
    class GetTableColumns {

        @Test
        @DisplayName("成功获取表结构")
        void successGetTableColumns() throws SQLException {
            when(statement.executeQuery("SHOW COLUMNS FROM users")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Field")).thenReturn("id");
            when(resultSet.getString("Type")).thenReturn("bigint");
            when(resultSet.getString("Null")).thenReturn("NO");
            when(resultSet.getString("Key")).thenReturn("PRI");
            when(resultSet.getObject("Default")).thenReturn(null);
            when(resultSet.getString("Extra")).thenReturn("auto_increment");

            Map<String, Object> result = service.getTableColumns("users");

            assertEquals("users", result.get("tableName"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> columns = (List<Map<String, Object>>) result.get("columns");
            assertEquals(1, columns.size());
            assertEquals("id", columns.get(0).get("field"));
        }

        @Test
        @DisplayName("表名无效时抛出IllegalArgumentException")
        void invalidTableName() {
            assertThrows(IllegalArgumentException.class, () -> service.getTableColumns(""));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeQuery("SHOW COLUMNS FROM users")).thenThrow(new SQLException("查询失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.getTableColumns("users"));
            assertTrue(ex.getMessage().contains("获取表结构失败"));
        }
    }

    @Nested
    @DisplayName("清理孤儿数据")
    class CleanOrphanData {

        @Test
        @DisplayName("成功清理孤儿数据")
        void successCleanOrphanData() throws SQLException {
            when(statement.executeUpdate("DELETE FROM exam_submissions WHERE exam_id NOT IN (SELECT id FROM exams)"))
                    .thenReturn(3);
            when(statement.executeUpdate("DELETE FROM homework_submissions WHERE homework_id NOT IN (SELECT id FROM homeworks)"))
                    .thenReturn(2);
            when(statement.executeUpdate("DELETE FROM class_students WHERE class_id NOT IN (SELECT id FROM classes)"))
                    .thenReturn(1);
            when(statement.executeUpdate("DELETE FROM course_teachers WHERE course_id NOT IN (SELECT id FROM courses)"))
                    .thenReturn(0);

            Map<String, Object> result = service.cleanOrphanData();

            @SuppressWarnings("unchecked")
            Map<String, Integer> cleaned = (Map<String, Integer>) result.get("cleaned");
            assertEquals(3, cleaned.get("exam_submissions"));
            assertEquals(2, cleaned.get("homework_submissions"));
            assertEquals(1, cleaned.get("class_students"));
            assertEquals(0, cleaned.get("course_teachers"));
            assertEquals(6, result.get("totalCleaned"));
        }

        @Test
        @DisplayName("无孤儿数据时返回0")
        void noOrphanData() throws SQLException {
            when(statement.executeUpdate(anyString())).thenReturn(0);

            Map<String, Object> result = service.cleanOrphanData();

            assertEquals(0, result.get("totalCleaned"));
        }

        @Test
        @DisplayName("SQL异常时抛出RuntimeException")
        void sqlExceptionThrowsRuntimeException() throws SQLException {
            when(statement.executeUpdate(anyString())).thenThrow(new SQLException("清理失败"));

            RuntimeException ex = assertThrows(RuntimeException.class, () -> service.cleanOrphanData());
            assertTrue(ex.getMessage().contains("清理孤儿数据失败"));
        }
    }

    @Nested
    @DisplayName("表名验证")
    class ValidateTableName {

        @Test
        @DisplayName("合法表名通过验证")
        void validTableName() throws SQLException {
            when(statement.executeQuery("ANALYZE TABLE valid_table_name")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Table")).thenReturn("valid_table_name");
            when(resultSet.getString("Op")).thenReturn("analyze");
            when(resultSet.getString("Msg_type")).thenReturn("status");
            when(resultSet.getString("Msg_text")).thenReturn("OK");

            assertDoesNotThrow(() -> service.analyzeTable("valid_table_name"));
        }

        @Test
        @DisplayName("下划线开头的表名通过验证")
        void underscoreStartTableName() throws SQLException {
            when(statement.executeQuery("ANALYZE TABLE _private_table")).thenReturn(resultSet);
            when(resultSet.next()).thenReturn(true, false);
            when(resultSet.getString("Table")).thenReturn("_private_table");
            when(resultSet.getString("Op")).thenReturn("analyze");
            when(resultSet.getString("Msg_type")).thenReturn("status");
            when(resultSet.getString("Msg_text")).thenReturn("OK");

            assertDoesNotThrow(() -> service.analyzeTable("_private_table"));
        }

        @Test
        @DisplayName("含特殊字符的表名被拒绝")
        void specialCharsTableName() {
            assertThrows(IllegalArgumentException.class, () -> service.analyzeTable("table;name"));
            assertThrows(IllegalArgumentException.class, () -> service.analyzeTable("table name"));
            assertThrows(IllegalArgumentException.class, () -> service.analyzeTable("table'name"));
        }
    }
}
