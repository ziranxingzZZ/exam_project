package com.example.backend.config;

import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

@Service
public class DatabaseMaintenanceService {

    private final DataSource dataSource;

    public DatabaseMaintenanceService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Map<String, Object>> getTableStatus() {
        List<Map<String, Object>> tables = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW TABLE STATUS")) {
            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= colCount; i++) {
                    row.put(meta.getColumnLabel(i), rs.getObject(i));
                }
                tables.add(row);
            }
        } catch (SQLException e) {
            throw new RuntimeException("获取表状态失败: " + e.getMessage(), e);
        }
        return tables;
    }

    public Map<String, Object> analyzeTable(String tableName) {
        validateTableName(tableName);
        Map<String, Object> result = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("ANALYZE TABLE " + tableName)) {
            while (rs.next()) {
                result.put("table", rs.getString("Table"));
                result.put("op", rs.getString("Op"));
                result.put("msgType", rs.getString("Msg_type"));
                result.put("msgText", rs.getString("Msg_text"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("分析表失败: " + e.getMessage(), e);
        }
        return result;
    }

    public Map<String, Object> optimizeTable(String tableName) {
        validateTableName(tableName);
        Map<String, Object> result = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("OPTIMIZE TABLE " + tableName)) {
            while (rs.next()) {
                result.put("table", rs.getString("Table"));
                result.put("op", rs.getString("Op"));
                result.put("msgType", rs.getString("Msg_type"));
                result.put("msgText", rs.getString("Msg_text"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("优化表失败: " + e.getMessage(), e);
        }
        return result;
    }

    public List<Map<String, Object>> getSlowQueries() {
        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("SHOW VARIABLES LIKE 'slow_query%'")) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("category", "variable");
                    row.put("name", rs.getString("Variable_name"));
                    row.put("value", rs.getString("Value"));
                    result.add(row);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SHOW VARIABLES LIKE 'long_query_time'")) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("category", "variable");
                    row.put("name", rs.getString("Variable_name"));
                    row.put("value", rs.getString("Value"));
                    result.add(row);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SHOW STATUS LIKE 'Slow_queries'")) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("category", "status");
                    row.put("name", rs.getString("Variable_name"));
                    row.put("value", rs.getString("Value"));
                    result.add(row);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("获取慢查询信息失败: " + e.getMessage(), e);
        }
        return result;
    }

    public List<Map<String, Object>> getIndexInfo(String tableName) {
        validateTableName(tableName);
        List<Map<String, Object>> indexes = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW INDEX FROM " + tableName)) {
            while (rs.next()) {
                Map<String, Object> index = new LinkedHashMap<>();
                index.put("table", rs.getString("Table"));
                index.put("nonUnique", rs.getBoolean("Non_unique"));
                index.put("indexName", rs.getString("Key_name"));
                index.put("seqInIndex", rs.getInt("Seq_in_index"));
                index.put("columnName", rs.getString("Column_name"));
                index.put("collation", rs.getString("Collation"));
                index.put("cardinality", rs.getLong("Cardinality"));
                index.put("subPart", rs.getObject("Sub_part"));
                index.put("null", rs.getString("Null"));
                index.put("indexType", rs.getString("Index_type"));
                index.put("comment", rs.getString("Comment"));
                indexes.add(index);
            }
        } catch (SQLException e) {
            throw new RuntimeException("获取索引信息失败: " + e.getMessage(), e);
        }
        return indexes;
    }

    public Map<String, Object> getTableColumns(String tableName) {
        validateTableName(tableName);
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> columns = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW COLUMNS FROM " + tableName)) {
            while (rs.next()) {
                Map<String, Object> column = new LinkedHashMap<>();
                column.put("field", rs.getString("Field"));
                column.put("type", rs.getString("Type"));
                column.put("null", rs.getString("Null"));
                column.put("key", rs.getString("Key"));
                column.put("default", rs.getObject("Default"));
                column.put("extra", rs.getString("Extra"));
                columns.add(column);
            }
        } catch (SQLException e) {
            throw new RuntimeException("获取表结构失败: " + e.getMessage(), e);
        }
        result.put("tableName", tableName);
        result.put("columns", columns);
        return result;
    }

    public Map<String, Object> cleanOrphanData() {
        Map<String, Object> result = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            Map<String, Integer> cleaned = new LinkedHashMap<>();

            int examSubmissions = stmt.executeUpdate(
                    "DELETE FROM exam_submissions WHERE exam_id NOT IN (SELECT id FROM exams)");
            cleaned.put("exam_submissions", examSubmissions);

            int homeworkSubmissions = stmt.executeUpdate(
                    "DELETE FROM homework_submissions WHERE homework_id NOT IN (SELECT id FROM homeworks)");
            cleaned.put("homework_submissions", homeworkSubmissions);

            int classStudents = stmt.executeUpdate(
                    "DELETE FROM class_students WHERE class_id NOT IN (SELECT id FROM classes)");
            cleaned.put("class_students", classStudents);

            int courseTeachers = stmt.executeUpdate(
                    "DELETE FROM course_teachers WHERE course_id NOT IN (SELECT id FROM courses)");
            cleaned.put("course_teachers", courseTeachers);

            result.put("cleaned", cleaned);
            result.put("totalCleaned", examSubmissions + homeworkSubmissions + classStudents + courseTeachers);
        } catch (SQLException e) {
            throw new RuntimeException("清理孤儿数据失败: " + e.getMessage(), e);
        }
        return result;
    }

    private void validateTableName(String tableName) {
        if (tableName == null || tableName.isEmpty()) {
            throw new IllegalArgumentException("表名不能为空");
        }
        if (!tableName.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("无效的表名: " + tableName);
        }
    }
}
