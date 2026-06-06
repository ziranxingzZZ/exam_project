"""解锁被锁账号"""
import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
print('All users unlocked')
cur.execute("SELECT username, login_fail_count, locked_until FROM users WHERE login_fail_count > 0 OR locked_until IS NOT NULL")
for r in cur.fetchall(): print('still locked:', r)
conn.close()
