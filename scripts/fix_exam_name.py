#!/usr/bin/env python3
import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
with conn.cursor() as cur:
    cur.execute("UPDATE exams SET name = %s WHERE id = 176", ('数据结业考试',))
    print('exams updated:', cur.rowcount)
    conn.commit()
conn.close()
