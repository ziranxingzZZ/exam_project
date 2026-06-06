import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SELECT username, real_name, role FROM users WHERE role IN ('TEACHER','SUPER_ADMIN') LIMIT 5")
for r in cur.fetchall():
    print(r)
conn.close()
