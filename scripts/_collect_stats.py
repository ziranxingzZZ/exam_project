"""统计项目代码量"""
import os
import pymysql

# 后端 Java 文件
java_dir = r'c:\Users\zZZ\Desktop\exam-project\backend\src\main\java'
java_count = 0
java_loc = 0
for root, _, files in os.walk(java_dir):
    for f in files:
        if f.endswith('.java'):
            java_count += 1
            with open(os.path.join(root, f), encoding='utf-8') as fp:
                java_loc += sum(1 for _ in fp)

# 后端测试文件
test_dir = r'c:\Users\zZZ\Desktop\exam-project\backend\src\test\java'
test_count = 0
for root, _, files in os.walk(test_dir):
    for f in files:
        if f.endswith('.java'):
            test_count += 1

# 前端文件
fe_dir = r'c:\Users\zZZ\Desktop\exam-project\exam-frontend\src'
vue_count = 0
js_count = 0
vue_loc = 0
js_loc = 0
for root, _, files in os.walk(fe_dir):
    for f in files:
        path = os.path.join(root, f)
        if f.endswith('.vue'):
            vue_count += 1
            with open(path, encoding='utf-8') as fp:
                vue_loc += sum(1 for _ in fp)
        elif f.endswith('.js'):
            js_count += 1
            with open(path, encoding='utf-8') as fp:
                js_loc += sum(1 for _ in fp)

# 数据库表
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute('SHOW TABLES')
all_tables = cur.fetchall()
conn.close()

print('=== 代码规模统计 ===')
print(f'后端 Java 源文件: {java_count} (代码行 {java_loc})')
print(f'后端 Java 测试文件: {test_count}')
print(f'前端 Vue 文件: {vue_count} (代码行 {vue_loc})')
print(f'前端 JS 文件: {js_count} (代码行 {js_loc})')
print(f'数据库表: {len(all_tables)}')
print(f'后端 + 前端 总文件: {java_count + test_count + vue_count + js_count}')
print(f'总代码行: {java_loc + vue_loc + js_loc}')

# 其它统计
print()
print('=== 其他统计 ===')
import os.path
project_root = r'c:\Users\zZZ\Desktop\exam-project'
sql_count = 0
for root, _, files in os.walk(project_root):
    for f in files:
        if f.endswith('.sql'):
            sql_count += 1
print(f'SQL 文件: {sql_count}')

script_count = len(os.listdir(os.path.join(project_root, 'scripts')))
print(f'验证脚本: {script_count} (位于 scripts/)')
