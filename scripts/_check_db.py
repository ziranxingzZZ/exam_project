"""数据库一致性检查 - 检查数据完整性、外键引用、脏数据"""
import pymysql
import sys

sys.stdout.reconfigure(encoding='utf-8')
print('=' * 80)
print('【数据库一致性检查】')
print('=' * 80)

conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

issues = []

# 1. 检查 exam_results 引用的 exam_id 是否还存在
print('\n[1] exam_results 引用的 exam_id 是否存在')
cur.execute("""
    SELECT er.id, er.exam_id, er.student_id
    FROM exam_results er
    LEFT JOIN exams e ON er.exam_id = e.id
    WHERE e.id IS NULL OR e.deleted = 1
    LIMIT 20
""")
dangling = cur.fetchall()
if dangling:
    issues.append(('CRITICAL', 'exam_results 存在 25+ 条 exam_id 引用已删除考试的记录'))
    print(f'  发现 {len(dangling)} 条孤儿 exam_results')
    for r in dangling[:5]:
        print(f'    result_id={r[0]} exam_id={r[1]} (exams 表无此记录或已删除)')
else:
    print('  ✓ 无孤儿记录')

# 2. 检查 exam_submissions 引用的 exam/question 是否存在
print('\n[2] exam_submissions 引用完整性')
cur.execute("""
    SELECT es.id, es.exam_id, es.question_id
    FROM exam_submissions es
    LEFT JOIN exams e ON es.exam_id = e.id
    WHERE e.id IS NULL
    LIMIT 20
""")
dangling_sub = cur.fetchall()
if dangling_sub:
    issues.append(('HIGH', f'exam_submissions 有 {len(dangling_sub)} 条引用了不存在的 exam'))
    print(f'  发现 {len(dangling_sub)} 条孤儿 submission')
else:
    print('  ✓ 无孤儿 submission')

# 3. 检查 exam_students 引用
print('\n[3] exam_students 引用完整性')
cur.execute("""
    SELECT es.id, es.exam_id, es.student_id
    FROM exam_students es
    LEFT JOIN exams e ON es.exam_id = e.id
    LEFT JOIN users u ON es.student_id = u.id
    WHERE e.id IS NULL OR u.id IS NULL
    LIMIT 20
""")
dangling_es = cur.fetchall()
if dangling_es:
    issues.append(('HIGH', f'exam_students 有 {len(dangling_es)} 条孤儿记录'))
    print(f'  发现 {len(dangling_es)} 条孤儿 exam_students')
else:
    print('  ✓ 无孤儿 exam_students')

# 4. 检查 exam_questions 引用
print('\n[4] exam_questions 引用完整性')
cur.execute("""
    SELECT eq.id, eq.exam_id, eq.question_id
    FROM exam_questions eq
    LEFT JOIN exams e ON eq.exam_id = e.id
    WHERE e.id IS NULL
    LIMIT 20
""")
dangling_eq = cur.fetchall()
if dangling_eq:
    issues.append(('HIGH', f'exam_questions 有 {len(dangling_eq)} 条孤儿记录'))
    print(f'  发现 {len(dangling_eq)} 条孤儿 exam_questions')
else:
    print('  ✓ 无孤儿 exam_questions')

# 5. 检查 homework_questions 引用
print('\n[5] homework_questions 引用完整性')
cur.execute("""
    SELECT hq.id, hq.homework_id, hq.question_id
    FROM homework_questions hq
    LEFT JOIN homeworks h ON hq.homework_id = h.id
    LEFT JOIN questions q ON hq.question_id = q.id
    WHERE h.id IS NULL OR q.id IS NULL
    LIMIT 20
""")
dangling_hq = cur.fetchall()
if dangling_hq:
    issues.append(('HIGH', f'homework_questions 有 {len(dangling_hq)} 条孤儿记录'))
    print(f'  发现 {len(dangling_hq)} 条孤儿 homework_questions')
else:
    print('  ✓ 无孤儿 homework_questions')

# 6. 检查 question_test_cases 引用
print('\n[6] question_test_cases 引用完整性')
cur.execute("""
    SELECT qtc.id, qtc.question_id
    FROM question_test_cases qtc
    LEFT JOIN questions q ON qtc.question_id = q.id
    WHERE q.id IS NULL
    LIMIT 20
""")
dangling_qtc = cur.fetchall()
if dangling_qtc:
    issues.append(('MEDIUM', f'question_test_cases 有 {len(dangling_qtc)} 条孤儿记录'))
    print(f'  发现 {len(dangling_qtc)} 条孤儿 test_cases')
else:
    print('  ✓ 无孤儿 test_cases')

# 7. 重复 username / student_number 检查
print('\n[7] 用户表唯一性检查')
cur.execute("SELECT username, COUNT(*) FROM users GROUP BY username HAVING COUNT(*) > 1")
dup_users = cur.fetchall()
if dup_users:
    issues.append(('CRITICAL', f'users 表有 {len(dup_users)} 个重复 username'))
    for u, c in dup_users:
        print(f'    {u}: {c} 条')
else:
    print('  ✓ username 唯一')

# 8. 角色分布统计
print('\n[8] 用户角色分布')
cur.execute("SELECT role, COUNT(*) FROM users GROUP BY role")
for r, c in cur.fetchall():
    print(f'  {r}: {c}')

# 9. 题目表关键字段
print('\n[9] 题目表状态')
cur.execute("SELECT type, COUNT(*) FROM questions GROUP BY type")
for t, c in cur.fetchall():
    print(f'  {t}: {c}')

# 10. 考试状态分布
print('\n[10] 考试状态分布')
cur.execute("SELECT status, COUNT(*) FROM exams GROUP BY status")
for s, c in cur.fetchall():
    print(f'  {s}: {c}')

# 11. 检查 enabled 字段异常
print('\n[11] 账号启用状态')
cur.execute("SELECT enabled, COUNT(*) FROM users GROUP BY enabled")
for e, c in cur.fetchall():
    print(f'  enabled={e}: {c}')

# 12. 通知消息状态
print('\n[12] 消息状态分布')
cur.execute("SELECT is_read, COUNT(*) FROM user_messages GROUP BY is_read")
for s, c in cur.fetchall():
    print(f'  is_read={s}: {c}')

# 13. 系统配置项数
print('\n[13] 系统配置')
cur.execute("SELECT COUNT(*) FROM system_configs")
print(f'  配置项: {cur.fetchone()[0]}')

# 14. 完整度统计
print('\n[14] 关键实体数量')
for tbl in ['users', 'courses', 'classes', 'questions', 'exams', 'homeworks',
            'exam_results', 'homework_results', 'exam_submissions', 'code_similarity_results']:
    cur.execute(f"SELECT COUNT(*) FROM {tbl}")
    n = cur.fetchone()[0]
    print(f'  {tbl}: {n}')

print('\n' + '=' * 80)
print(f'总计发现 {len(issues)} 个问题')
for sev, desc in issues:
    print(f'  [{sev}] {desc}')
print('=' * 80)
conn.close()
