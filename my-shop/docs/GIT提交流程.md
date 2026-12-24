# my-shop Git 提交流程

> 前端仓库上传 / 合并规范。后端是独立仓库（主分支 `910websock`），本文件只针对本仓库。

## 一、团队核心约定

1. **合并顺序**：先拉主分支 → 合自己分支 → 再合并主分支。
2. **禁止在主分支回滚**：`master` 上绝对不做 `git reset --hard`、`git push --force`/`-f`、大批量 `git revert`。真要撤销，先在功能分支处理，再正常合并回去。
3. **前端主分支**：`master`。
4. 提交统一走**功能分支 + MR**，主分支只收干净可审阅的合并。

## 二、Git 身份（仓库级，仅本仓库生效）

```bash
git config --local user.name "你的Git用户名"
git config --local user.email "你的真实邮箱"
```

> 只在当前仓库生效，不污染全局。换机器 / 换账号需重新配置。
> ⚠️ **安全警告：git 提交作者信息是公开元数据，每次提交都会带进远端历史。严禁把账号密码当邮箱配进 git 身份。**

## 三、完整提交流程（功能分支模式）

```bash
# ── ① 主分支先拉最新 ─────────────────────────────
git checkout master
git pull origin master

# ── ② 从最新主分支拉自己的功能分支 ───────────────
git checkout -b feature/本次功能名        # 例：feature/home-dynamic-list-perf

# ── ③ 改代码 → 提交（先配好身份，见上）──────────
git add -A
git commit -m "fix(模块): 一句话描述" -m "- 改动点1
- 改动点2"

# ── ④ 推送自己的分支到远端 ───────────────────────
git push origin feature/本次功能名

# ── ⑤ 开发期间，把主分支新改动合进自己分支（核心）─
git checkout master && git pull origin master
git checkout feature/本次功能名 && git merge master
# 有冲突就在功能分支上就地解决，主分支始终保持干净

# ── ⑥ 合回主分支（推荐走 MR，见第四节）──────────
git checkout master
git pull origin master
git merge feature/本次功能名
git push origin master

# ── ⑦ 合并后清理分支 ─────────────────────────────
git branch -d feature/本次功能名            # 本地删
git push origin --delete feature/本次功能名  # 远端删（或 Gitee 合并页点删除）
```

## 四、MR（Pull Request）合并

### 创建 MR
推送功能分支后，Gitee 会给出直达链接，形如：
