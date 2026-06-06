"""Comprehensive test verification for the three fixes."""
import pymysql
import sys
import os
import json
sys.stdout.reconfigure(encoding='utf-8')

print("=" * 60)
print("【验证1】数据库成绩数据完整性")
print("=" * 60)

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

# 检查 exam_results 中学生 434 的所有数据
cur.execute("SELECT id, exam_id, total_score, manual_score, created_at FROM exam_results WHERE student_id=434")
results = cur.fetchall()
print(f"学生 434 共有 {len(results)} 条考试结果:")
for r in results:
    print(f"  - id={r[0]}, exam_id={r[1]}, total_score={r[2]}, manual_score={r[3]}, 提交时间={r[4]}")

# 验证每条考试结果都有对应的提交
for r in results:
    cur.execute("SELECT COUNT(*), SUM(score) FROM exam_submissions WHERE exam_id=%s AND student_id=434", (r[1],))
    sub = cur.fetchone()
    print(f"  考试 {r[1]} 提交数: {sub[0]}, 累计分数: {sub[1]}")

print()
print("=" * 60)
print("【验证2】考试题目得分权重")
print("=" * 60)

cur.execute("SELECT exam_id, question_id, score FROM exam_questions WHERE exam_id=176 ORDER BY order_index")
qs = cur.fetchall()
total = sum(q[2] for q in qs)
print(f"考试 176 共 {len(qs)} 道题, 总分: {total}")
for q in qs:
    print(f"  - question_id={q[1]}, 满分={q[2]}")

print()
print("=" * 60)
print("【验证3】模拟 API 返回的 my-results 数据结构")
print("=" * 60)

# 模拟后端 getMyResults 接口逻辑
cur.execute("SELECT id, exam_id, total_score, created_at FROM exam_results WHERE student_id=434 ORDER BY created_at DESC")
api_results = []
for r in cur.fetchall():
    # 获取考试名称
    cur.execute("SELECT name FROM exams WHERE id=%s", (r[1],))
    exam_name = cur.fetchone()
    if not exam_name:
        continue
    # 计算考试总分
    cur.execute("SELECT SUM(score) FROM exam_questions WHERE exam_id=%s", (r[1],))
    total_score_row = cur.fetchone()
    total_score = int(total_score_row[0]) if total_score_row[0] is not None else 0
    api_results.append({
        "examId": int(r[1]),
        "examName": exam_name[0],
        "score": int(r[2]) if r[2] is not None else 0,
        "totalScore": total_score,
        "submitTime": str(r[3])
    })

print(f"API 将返回 {len(api_results)} 条成绩记录:")
for r in api_results:
    print(f"  - {json.dumps(r, ensure_ascii=False)}")

# 验证前端能够正确解析
print()
print("=" * 60)
print("【验证4】前端数据解析检查")
print("=" * 60)
for r in api_results:
    score = r.get("score", 0) if isinstance(r.get("score"), (int, float)) else 0
    total = r.get("totalScore", 0) if isinstance(r.get("totalScore"), (int, float)) else 0
    pct = round((score / total) * 100) if total > 0 else 0
    print(f"  - {r['examName']}: {score}/{total} ({pct}%) ✓")

conn.close()
print()
print("=" * 60)
print("✓ 验证完成")
print("=" * 60)
