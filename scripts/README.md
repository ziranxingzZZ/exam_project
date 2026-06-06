# 临时验证脚本

> 排查 / 修复过程中临时写的 Python 脚本归档目录。
> 这里的脚本**不是项目源码的一部分**，仅是修复过程中用于：
> - 数据探测（`check_*`, `simulate_*`）
> - 修复验证（`verify_*`）
> - 端到端测试（`tmp_*`）
> - 字符编码修复（`fix_mojibake*`）
> - 测试数据种子（`seed_test_data.py`）
> - 项目清理（`_organize_scripts.py`）

## 命名约定

| 前缀 | 用途 |
| --- | --- |
| `verify_` | 验证某项修复是否生效 |
| `simulate_` | 在数据库层模拟新逻辑 |
| `check_` | 检查/探查当前数据状态 |
| `seed_` | 注入测试数据 |
| `tmp_` | 一次性临时脚本 |
| `fix_*` | 一次性数据修复 |
| `_organize_scripts.py` | 一次性归档脚本 |

## 公共配置

所有脚本都连同一份本地 MySQL：

- 主机：`localhost:13307`
- 账号：`root / root123456`
- 库名：`exam_platform`

修改配置直接编辑各脚本顶部的常量即可。

## 运行

```bash
cd c:/Users/zZZ/Desktop/exam-project
python scripts/verify_all.py
```
