"""模拟修复后的 getMyResults 行为"""
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

def simulate_my_results(student_id, label):
    print(f"\n========== 模拟 student_id={student_id} ({label}) ==========")
    cur.execute("""
        SELECT er.id, er.exam_id, er.total_score, er.created_at, e.name, e.deleted
        FROM exam_results er
        LEFT JOIN exams e ON er.exam_id = e.id
        WHERE er.student_id=%s
        ORDER BY er.created_at DESC
    """, (student_id,))
    raw = cur.fetchall()
    print(f"数据库总记录: {len(raw)}")
    results = []
    for r in raw:
        # 模拟新逻辑: getByIdOrNull
        if r[5] == 1 or r[4] is None:
            print(f"  [跳过脏数据] result_id={r[0]}, exam_id={r[1]} (deleted={r[5]}, name={r[4]})")
            continue
        results.append({
            "examId": r[1],
            "examName": r[4],
            "score": r[2],
            "submitTime": str(r[3])
        })
    print(f"修复后实际返回: {len(results)}")
    for r in results:
        print(f"  ✓ examId={r['examId']}, name={r['examName']}, score={r['score']}")
    return results

# 测试学生 7 (有 8 条结果，其中 2 条对应已删除考试)
simulate_my_results(7, "yangchanglin - 包含脏数据")

# 测试学生 434 (teststu)
simulate_my_results(434, "teststu")

# 测试学生 271 (e2e_stu 对应考试已删除)
simulate_my_results(271, "e2e_stu_1779461473969")

# 测试学生 427 (有 2 条结果，2 条考试都删除)
simulate_my_results(427, "e2e_stu with 2 deleted exam results")

# 测试没有结果的学生
simulate_my_results(999, "no results student")

conn.close()
print("\n✓ 模拟完成")
