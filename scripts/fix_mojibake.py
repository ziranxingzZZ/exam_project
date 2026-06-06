#!/usr/bin/env python3
"""自动批量修复双重UTF-8编码的乱码"""
import pymysql
import sys

DB_CONFIG = {
    'host': 'localhost',
    'port': 13307,
    'user': 'root',
    'password': 'root123456',
    'database': 'exam_platform',
    'charset': 'utf8mb4',
}

TABLES = {
    'user_messages': ['title', 'content'],
    'system_announcements': ['title', 'content'],
    'courses': ['name'],
    'course_notices': ['title', 'content'],
    'homeworks': ['name'],
    'exams': ['name'],
    'questions': ['title', 'description'],
    'classes': ['name'],
    'users': ['real_name'],
}


def try_decode(value: str):
    """尝试反编码 (utf-8 双重编码: utf8 -> latin1 -> utf8)
    返回 (recovered_str, success)"""
    if not value:
        return value, False
    # 简单双重编码：先把字符串当 latin1 bytes，再用 utf-8 解码
    try:
        raw = value.encode('latin-1', errors='strict')
        decoded = raw.decode('utf-8', errors='strict')
        # 验证：解码后必须包含中文
        has_chinese = any('\u4e00' <= ch <= '\u9fff' for ch in decoded)
        if has_chinese:
            return decoded, True
    except (UnicodeEncodeError, UnicodeDecodeError):
        pass
    # 二次双重编码 (utf8 -> latin1 -> utf8 -> latin1 -> utf8)
    try:
        s = value
        for _ in range(2):
            s = s.encode('latin-1').decode('utf-8')
        has_chinese = any('\u4e00' <= ch <= '\u9fff' for ch in s)
        if has_chinese:
            return s, True
    except Exception:
        pass
    return value, False


def main():
    conn = pymysql.connect(**DB_CONFIG)
    total_fixed = 0
    try:
        with conn.cursor() as cur:
            for table, columns in TABLES.items():
                try:
                    # 分批读取以避免内存问题
                    cur.execute(f"SELECT id, {', '.join(columns)} FROM {table}")
                    rows = cur.fetchall()
                except Exception as e:
                    print(f"[SKIP] {table}: {e}")
                    continue

                fixed_count = 0
                for row in rows:
                    row_id = row[0]
                    new_values = []
                    changed = False
                    for v in row[1:]:
                        if isinstance(v, str) and v:
                            fixed, ok = try_decode(v)
                            if ok and fixed != v:
                                changed = True
                            new_values.append(fixed)
                        else:
                            new_values.append(v)

                    if changed:
                        set_clause = ', '.join(f"`{col}` = %s" for col in columns)
                        sql = f"UPDATE {table} SET {set_clause} WHERE id = %s"
                        cur.execute(sql, (*new_values, row_id))
                        fixed_count += 1
                        if fixed_count % 100 == 0:
                            conn.commit()
                            print(f"  [{table}] {fixed_count} fixed...")

                conn.commit()
                if fixed_count > 0:
                    print(f"[{table}] {fixed_count} rows fixed")
                total_fixed += fixed_count
        print(f"\nTotal: {total_fixed} rows fixed")
    finally:
        conn.close()


if __name__ == '__main__':
    main()
