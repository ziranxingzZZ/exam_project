"""检查学生 434 的考试相关数据"""
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

print('=== exam_results for student 434 ===')
cur.execute('SELECT id, exam_id, total_score, manual_score, created_at FROM exam_results WHERE student_id=434')
for r in cur.fetchall():
    print(f'  result id={r[0]}, exam_id={r[1]}, total_score={r[2]}, manual_score={r[3]}, created_at={r[4]}')

print()
print('=== exam 176 existence ===')
cur.execute('SELECT id, name, published, deleted, status FROM exams WHERE id=176')
row = cur.fetchone()
print(f'  exam 176: {row}')

print()
print('=== exam_participants for student 434 ===')
cur.execute('SELECT exam_id, started_at, finished_at FROM exam_participants WHERE student_id=434')
for r in cur.fetchall():
    print(f'  exam_id={r[0]}, started_at={r[1]}, finished_at={r[2]}')

print()
print('=== All student role users ===')
cur.execute("SELECT id, username, real_name, role FROM exam_users WHERE role='STUDENT' ORDER BY id LIMIT 10")
for r in cur.fetchall():
    print(f'  id={r[0]}, username={r[1]}, real_name={r[2]}')

print()
print('=== exam_students for student 434 ===')
cur.execute('SELECT exam_id, started_at, finished_at FROM exam_students WHERE student_id=434')
for r in cur.fetchall():
    print(f'  exam_id={r[0]}, started_at={r[1]}, finished_at={r[2]}')

print()
print('=== exam_classes for student 434 ===')
cur.execute('''SELECT ec.exam_id FROM exam_classes ec
               JOIN class_students cs ON ec.class_id = cs.class_id
               WHERE cs.student_id = 434''')
for r in cur.fetchall():
    print(f'  exam_id via class: {r[0]}')

conn.close()
