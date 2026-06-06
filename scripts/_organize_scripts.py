"""把项目根目录的临时验证脚本统一归档到 scripts/"""
import os
import shutil
import sys

ROOT = r'c:\Users\zZZ\Desktop\exam-project'
SCRIPTS_DIR = os.path.join(ROOT, 'scripts')

# 列出要归档的文件
# 本次会话产生的：seed_test_data, verify_all, verify_question_scope, check_student_data,
#                 simulate_fix, verify_score_list_fix, verify_homework_fix, tmp_query, tmp_e2e
# 历史会话可能产生的：verify_score_api, fix_exam_name, clean_mojibake, test_fix, fix_mojibake
TARGETS = [
    'seed_test_data.py',
    'verify_all.py',
    'verify_question_scope.py',
    'check_student_data.py',
    'simulate_fix.py',
    'verify_score_list_fix.py',
    'verify_score_api.py',
    'verify_homework_fix.py',
    'fix_exam_name.py',
    'clean_mojibake.py',
    'test_fix.py',
    'fix_mojibake.py',
    'tmp_query.py',
    'tmp_e2e.py',
]

os.makedirs(SCRIPTS_DIR, exist_ok=True)
moved = []
skipped = []
for name in TARGETS:
    src = os.path.join(ROOT, name)
    dst = os.path.join(SCRIPTS_DIR, name)
    if not os.path.exists(src):
        skipped.append((name, '不存在'))
        continue
    if os.path.exists(dst):
        skipped.append((name, '目标已存在，跳过'))
        continue
    shutil.move(src, dst)
    moved.append(name)

print(f"创建目录: {SCRIPTS_DIR}")
print(f"已移动 {len(moved)} 个文件:")
for m in moved:
    print(f"  ✓ {m}")
if skipped:
    print(f"跳过 {len(skipped)} 个:")
    for n, reason in skipped:
        print(f"  - {n}: {reason}")

# 写一个 README 说明这个目录的用途
readme_path = os.path.join(SCRIPTS_DIR, 'README.md')
readme_content = """# 临时验证脚本

> 排查 / 修复过程中临时写的 Python 脚本归档目录。
> 这里的脚本**不是项目源码的一部分**，是修复过程中用于：
> - 数据探测（`check_*`, `simulate_*`）
> - 修复验证（`verify_*`）
> - 端到端测试（`tmp_*`）
> - 字符编码修复（`fix_mojibake*`）
> - 测试数据种子（`seed_test_data.py`）

## 命名约定

| 前缀 | 用途 |
| --- | --- |
| `verify_` | 验证某项修复是否生效 |
| `simulate_` | 在数据库层模拟新逻辑 |
| `check_` | 检查/探查当前数据状态 |
| `seed_` | 注入测试数据 |
| `tmp_` | 一次性临时脚本 |
| `fix_*` | 一次性数据修复 |

## 公共配置

所有脚本都连同一份本地 MySQL：

- 主机：localhost:13307
- 账号：root / root123456
- 库名：exam_platform

修改配置直接编辑各脚本顶部的常量即可。
"""
if not os.path.exists(readme_path):
    with open(readme_path, 'w', encoding='utf-8') as f:
        f.write(readme_content)
    print(f"创建说明: {readme_path}")
print("\n✓ 归档完成")
