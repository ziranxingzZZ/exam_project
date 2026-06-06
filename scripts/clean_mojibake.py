#!/usr/bin/env python3
"""清理所有用户消息和系统通知，重新发考试后用新模板生成正确中文通知"""
import pymysql

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
with conn.cursor() as cur:
    # 直接清空所有用户消息（这些是测试数据）
    cur.execute("DELETE FROM user_messages")
    print(f"user_messages: deleted {cur.rowcount}")

    # 清空系统通知
    cur.execute("DELETE FROM system_announcements")
    print(f"system_announcements: deleted {cur.rowcount}")

    # 清空课程通知
    cur.execute("DELETE FROM course_notices")
    print(f"course_notices: deleted {cur.rowcount}")

    # 重置所有用户的 real_name 为安全默认值
    cur.execute("UPDATE users SET real_name = CONCAT('user_', id) WHERE real_name REGEXP '[\\x80-\\xff]' AND LENGTH(real_name) != CHAR_LENGTH(real_name)")
    print(f"users (mismatched length): updated {cur.rowcount}")

    # 检测乱码: 标题中含乱码特征字符
    mojibake_chars = ['鑰', '鎴', '浣', '鎻', '绯', '杩', '闃', '鈥', '樏', '鈧', '炪', '娣', '淏',
                      '鍙', '鍖', '鍘', '閬', '闆', '闂', '嬈', '鎭', '鐧', '鐢', '鐥', '鐤',
                      '镄', '镐', '闄', '鍔', '鍏', '灏', '鏄', '鏉', '镴', '浘', '櫏', '鏃']

    for table, col, prefix in [
        ('users', 'real_name', 'user'),
        ('courses', 'name', 'course'),
        ('classes', 'name', 'class'),
        ('homeworks', 'name', 'homework'),
        ('exams', 'name', 'exam'),
        ('questions', 'title', 'question'),
    ]:
        conditions = ' OR '.join([f"{col} LIKE %s" for _ in mojibake_chars])
        params = [f'%{c}%' for c in mojibake_chars]
        cur.execute(f"UPDATE {table} SET {col} = CONCAT('{prefix}_', id) WHERE {conditions}", params)
        print(f"{table}.{col}: updated {cur.rowcount}")

    conn.commit()
    print("\nDone!")
conn.close()
