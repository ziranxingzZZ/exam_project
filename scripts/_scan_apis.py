"""API 接口可访问性扫描 - 测试每个端点是否能正常响应"""
import urllib.request
import urllib.error
import json
import re
import os
import sys
import glob
from collections import defaultdict

# 配置
BACKEND = 'http://localhost:18081'
BACKEND_SRC = r'c:\Users\zZZ\Desktop\exam-project\backend\src\main\java'

# 解析所有 @xxxMapping
def extract_endpoints():
    endpoints = defaultdict(list)
    for f in glob.glob(os.path.join(BACKEND_SRC, '**/controller/*.java'), recursive=True):
        with open(f, encoding='utf-8') as fp:
            text = fp.read()
        # 类级别 @RequestMapping
        class_path = ''
        m = re.search(r'@RequestMapping\(["\']([^"\']+)', text)
        if m:
            class_path = m.group(1)
        # 方法级别
        for m in re.finditer(r'@(Get|Post|Put|Delete|Patch|Request)Mapping\(\s*["\']([^"\']*)', text):
            method, path = m.group(1).upper(), m.group(2)
            full_path = class_path + path
            endpoints[full_path].append(method)
    return dict(endpoints)


def test_endpoint(path, methods, with_token=True):
    url = f'{BACKEND}/api{path}'
    results = []
    # 路径参数替换
    url_safe = re.sub(r'\{[^}]+\}', '1', url)
    for method in methods:
        try:
            req = urllib.request.Request(url_safe, method=method)
            req.add_header('Accept', 'application/json')
            r = urllib.request.urlopen(req, timeout=3)
            code = r.status
            body = r.read().decode('utf-8', errors='replace')[:100]
            results.append((method, code, body))
        except urllib.error.HTTPError as e:
            results.append((method, e.code, e.read().decode('utf-8', errors='replace')[:80]))
        except Exception as e:
            results.append((method, 'ERR', str(e)[:80]))
    return results


def main():
    endpoints = extract_endpoints()
    print(f'共发现 {len(endpoints)} 个端点\n')
    print(f'{"路径":<60} {"方法":<8} {"响应码":<8} {"是否合理"}')
    print('-' * 110)
    # 统计
    counts = defaultdict(int)
    suspicious = []
    for path, methods in sorted(endpoints.items()):
        results = test_endpoint(path, methods)
        for m, code, body in results:
            counts[code] += 1
            is_ok = ''
            if code in (200, 201, 204):
                is_ok = '✓'
            elif code in (400, 401, 403):
                is_ok = '✓ 需鉴权/参数'  # 业务上的"正确"返回
            elif code in (404, 405):
                is_ok = '⚠ 路由问题'
            elif code in (500, 502, 503):
                is_ok = '✗ 服务端错误'
                suspicious.append((path, m, code, body))
            else:
                is_ok = '?'
            if is_ok.startswith('⚠') or is_ok.startswith('✗'):
                print(f'{path:<60} {m:<8} {str(code):<8} {is_ok}  {body[:40]}')
    print('-' * 110)
    print(f'\n汇总：')
    for code, cnt in sorted(counts.items(), key=lambda x: -x[1]):
        print(f'  HTTP {code}: {cnt} 个')
    if suspicious:
        print(f'\n需关注的端点 ({len(suspicious)}):')
        for p, m, c, b in suspicious[:30]:
            print(f'  {m} {p} -> {c}: {b[:80]}')


if __name__ == '__main__':
    main()
