#!/usr/bin/env python3
"""为teststu创建真实的考试提交记录"""
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
with conn.cursor() as cur:
    exam_id = 176
    # 查找考试的题目
    cur.execute("SELECT question_id, score FROM exam_questions WHERE exam_id=%s ORDER BY order_index", (exam_id,))
    questions = cur.fetchall()
    if not questions:
        print(f'No questions for exam {exam_id}')
        exit(1)
    print(f'Exam {exam_id} has {len(questions)} questions')

    # 清理已有数据
    cur.execute("DELETE FROM exam_submissions WHERE exam_id=%s AND student_id=434", (exam_id,))
    cur.execute("DELETE FROM exam_results WHERE exam_id=%s AND student_id=434", (exam_id,))
    cur.execute("DELETE FROM exam_participants WHERE exam_id=%s AND student_id=434", (exam_id,))
    conn.commit()

    # 为每道题创建一条 CORRECT 提交
    total_score = 0
    for q_id, q_score in questions:
        cur.execute("""
            INSERT INTO exam_submissions (exam_id, student_id, question_id, language_id, source_code, selected_option, status, score, created_at)
            VALUES (%s, 434, %s, 1, 'class Solution { }', 'A', 'AC', %s, NOW())
        """, (exam_id, q_id, q_score))
        total_score += (q_score or 0)
    conn.commit()
    print(f'Inserted {len(questions)} submissions, total score = {total_score}')

    # 插入 exam_result
    cur.execute("""
        INSERT INTO exam_results (exam_id, student_id, total_score, manual_score, created_at, updated_at)
        VALUES (%s, 434, %s, %s, NOW(), NOW())
    """, (exam_id, total_score, total_score))
    conn.commit()
    print(f'Inserted exam_result, total_score = {total_score}')
conn.close()
print('Done!')
