"""Find /me endpoint in backend"""
import re, glob, os
me_paths = []
for f in glob.glob(r'c:\Users\zZZ\Desktop\exam-project\backend\src\main\java\**\controller\*.java', recursive=True):
    with open(f, encoding='utf-8') as fp:
        text = fp.read()
    # 类 @RequestMapping
    m1 = re.search(r'@RequestMapping\(["\']([^"\']+)', text)
    class_path = m1.group(1) if m1 else ''
    for m in re.finditer(r'@(Get|Post|Put|Delete|Patch)Mapping\([^)]*["\']([^"\']+)', text):
        if 'me' in m.group(2).lower() or 'me' in class_path.lower():
            print(f'{os.path.basename(f)}: {class_path}{m.group(2)} ({m.group(1)})')
            me_paths.append((f, class_path + m.group(2)))
print(f'Found {len(me_paths)} me-related endpoints')
