#!/usr/bin/env python3
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
with conn.cursor() as cur:
    cur.execute('SELECT id, title FROM user_messages WHERE id=990')
    row = cur.fetchone()
    val = row[1]
    print(f"original: {val}")

    raw_bytes = val.encode('utf-8')
    print(f"hex: {raw_bytes.hex()}")

    # 解析 utf-8 双重编码
    # 模式1: c3XX -> 单字节 0xC0+xx (latin1 0xC0-0xFF)
    # 模式2: c2XX -> 单字节 0x80+xx (latin1 0x80-0xBF)
    # 模式3: e2 80 9X -> 单字节 0x80-0x9F (cp1252 控制字符区)
    # 模式4: cb 8X -> 单字节 0x80+xx 的另一种
    # 模式5: c5 XX -> ???
    out = bytearray()
    i = 0
    while i < len(raw_bytes):
        b = raw_bytes[i]
        if b == 0xc3 and i + 1 < len(raw_bytes):
            out.append(0xc0 | (raw_bytes[i+1] & 0x3f))
            i += 2
        elif b == 0xc2 and i + 1 < len(raw_bytes):
            out.append(raw_bytes[i+1] & 0x3f | 0x80)
            i += 2
        elif b == 0xcb and i + 1 < len(raw_bytes):
            out.append(0x80 | raw_bytes[i+1])
            i += 2
        elif b == 0xe2 and i + 2 < len(raw_bytes) and raw_bytes[i+1] == 0x80 and (raw_bytes[i+2] & 0xf0) == 0x90:
            out.append(0x80 | (raw_bytes[i+2] & 0x0f))
            i += 3
        elif b == 0xc5 and i + 1 < len(raw_bytes):
            out.append(0xc0 | (raw_bytes[i+1] & 0x3f))
            i += 2
        else:
            out.append(b)
            i += 1
    print(f"recovered hex: {out.hex()}")
    try:
        decoded = out.decode('utf-8')
        print(f"recovered: {decoded}")
    except UnicodeDecodeError as e:
        print(f"err: {e}")
conn.close()
