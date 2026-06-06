"""Simulate the new question list scope for a teacher."""
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

# 模拟一个教师 id=6（拥有 66 道题）和一个普通教师 id=132（拥有 2 道题）
for teacher_id in [6, 132, 134]:
    print(f"\n========== 教师 user_id = {teacher_id} ==========")
    # 1. 旧的逻辑：只返回自己创建的
    cur.execute("""
        SELECT id, title, created_by, published
        FROM questions
        WHERE deleted=0 AND created_by=%s
        ORDER BY id DESC
    """, (teacher_id,))
    old = cur.fetchall()
    print(f"[旧逻辑] 自己创建: {len(old)} 道")

    # 2. 新的逻辑：自己创建 + 已发布的公共题 + 共享给自己的题
    cur.execute("""
        SELECT q.id, q.title, q.created_by, q.published
        FROM questions q
        WHERE q.deleted=0
          AND (
            q.created_by = %s
            OR q.published = 1
            OR q.id IN (
              SELECT resource_id FROM resource_permissions
              WHERE user_id = %s AND resource_type='QUESTION'
            )
          )
        ORDER BY q.id DESC
    """, (teacher_id, teacher_id))
    new = cur.fetchall()
    print(f"[新逻辑] 自己+公共+共享: {len(new)} 道")

    # 统计归自己所有的数量
    owned = sum(1 for r in new if r[2] == teacher_id)
    print(f"  其中我的: {owned}, 公共/共享(只读): {len(new) - owned}")

conn.close()
print("\n✓ 模拟完成")
