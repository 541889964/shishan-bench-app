# 屎山考场 · Shishan Bench

考 AI Debug 能力的 Android App：App 出题 → 发给模型 → 模型改完贴回 → GitHub Actions 云编译判题 → 失败自动生成带反馈的新提示词。

- 12 个关卡，难度递增；每关 5 次机会
- 多人/多轮：记录带选手名、轮次
- 判题在云端编译执行，手机端不需要 JDK

## 装什么

Releases 里下载最新的 `shishan-bench.apk`（debug 签名，可直接安装，Android 5.0+）。

## 第一次用

1. 打开「设置」
2. 填 GitHub 用户名、评测仓库名（不存在会自动建私有库）、classic PAT（勾 repo + workflow）
3. 点「保存并检查仓库」，出现 ✓ 即可判题

AI 代答可选：填 OpenAI 兼容的 base url / key / model，App 内直接让模型答题。

## 判题协议

单文件 `public class Bench`，自带 harness 输出：

```
CASE 1 PASS
SUMMARY PASS 7/7
```

全 PASS 通关；每次判题消耗 1 次机会，网络失败不扣。
