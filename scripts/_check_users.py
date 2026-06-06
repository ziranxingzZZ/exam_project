import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("DESCRIBE users")
for r in cur.fetchall(): print(r)
print('---')
# 找几个非锁定的学生
cur.execute("SELECT id, username, role, enabled FROM users WHERE role='STUDENT' AND enabled=1 LIMIT 10")
for r in cur.fetchall(): print(r)
conn.close()
