"""
清理数据库孤儿记录 - BUG-2026-003, BUG-2026-004
"""
import sys
sys.stdout.reconfigure(encoding='utf-8')

import pymysql

conn = pymysql.connect(
    host='localhost', port=13307,
    user='root', password='root123456',
    database='exam_platform', charset='utf8mb4'
)
cur = conn.cursor()

# 检查清理前的孤儿记录
print("=" * 80)
print("清理前孤儿记录统计")
print("=" * 80)

cur.execute("""
    SELECT COUNT(*) FROM exam_results er
    LEFT JOIN exams e ON er.exam_id = e.id
    WHERE e.id IS NULL OR e.deleted = 1
""")
results_orphan = cur.fetchone()[0]
print(f"exam_results 孤儿记录: {results_orphan}")

cur.execute("""
    SELECT COUNT(*) FROM exam_students es
    LEFT JOIN exams e ON es.exam_id = e.id
    LEFT JOIN users u ON es.student_id = u.id
    WHERE e.id IS NULL OR u.id IS NULL
""")
students_orphan = cur.fetchone()[0]
print(f"exam_students 孤儿记录: {students_orphan}")

# 打印一些样本（仅 ID 范围）
cur.execute("""
    SELECT er.id, er.exam_id FROM exam_results er
    LEFT JOIN exams e ON er.exam_id = e.id
    WHERE e.id IS NULL OR e.deleted = 1 LIMIT 5
""")
print("exam_results 样本:")
for r in cur.fetchall():
    print(f"  id={r[0]} exam_id={r[1]}")

cur.execute("""
    SELECT es.id, es.exam_id, es.student_id FROM exam_students es
    LEFT JOIN exams e ON es.exam_id = e.id
    LEFT JOIN users u ON es.student_id = u.id
    WHERE e.id IS NULL OR u.id IS NULL LIMIT 5
""")
print("exam_students 样本:")
for r in cur.fetchall():
    print(f"  id={r[0]} exam_id={r[1]} student_id={r[2]}")

# 开始事务并执行清理
print()
print("=" * 80)
print("执行清理")
print("=" * 80)

try:
    # 检查外键约束
    cur.execute("""
        SELECT CONSTRAINT_NAME, TABLE_NAME, REFERENCED_TABLE_NAME
        FROM information_schema.KEY_COLUMN_USAGE
        WHERE TABLE_SCHEMA='exam_platform'
          AND REFERENCED_TABLE_NAME IS NOT NULL
          AND TABLE_NAME IN ('exam_results', 'exam_students')
    """)
    fks = cur.fetchall()
    print(f"涉及的外键约束: {len(fks)} 个")
    for fk in fks:
        print(f"  {fk[1]}.{fk[0]} -> {fk[2]}")

    # 1. 清理 exam_results 中 exam_id 不存在或已删除的
    cur.execute("""
        DELETE FROM exam_results
        WHERE exam_id NOT IN (
            SELECT id FROM exams WHERE deleted = 0 AND id IS NOT NULL
        )
    """)
    deleted_results = cur.rowcount
    print(f"清理 exam_results: {deleted_results} 条")

    # 2. 清理 exam_students 中 exam_id 或 student_id 不存在的
    cur.execute("""
        DELETE FROM exam_students
        WHERE exam_id NOT IN (SELECT id FROM exams WHERE id IS NOT NULL)
           OR student_id NOT IN (SELECT id FROM users WHERE id IS NOT NULL)
    """)
    deleted_students = cur.rowcount
    print(f"清理 exam_students: {deleted_students} 条")

    conn.commit()
    print()
    print("[OK] 清理完成，已提交事务")
except Exception as e:
    conn.rollback()
    print(f"[FAIL] 清理失败，已回滚: {e}")
    raise

# 清理后再次校验
print()
print("=" * 80)
print("清理后孤儿记录校验")
print("=" * 80)

cur.execute("""
    SELECT COUNT(*) FROM exam_results er
    LEFT JOIN exams e ON er.exam_id = e.id
    WHERE e.id IS NULL OR e.deleted = 1
""")
after_results = cur.fetchone()[0]
print(f"exam_results 剩余孤儿: {after_results}")

cur.execute("""
    SELECT COUNT(*) FROM exam_students es
    LEFT JOIN exams e ON es.exam_id = e.id
    LEFT JOIN users u ON es.student_id = u.id
    WHERE e.id IS NULL OR u.id IS NULL
""")
after_students = cur.fetchone()[0]
print(f"exam_students 剩余孤儿: {after_students}")

print()
print("=" * 80)
print("清理总结")
print("=" * 80)
print(f"exam_results: 清理前 {results_orphan} -> 清理后 {after_results} (删除 {results_orphan - after_results})")
print(f"exam_students: 清理前 {students_orphan} -> 清理后 {after_students} (删除 {students_orphan - after_students})")

conn.close()
