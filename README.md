# 屎山考场 · Shishan Bench

考 AI Debug 能力的 Android App：App 丢给你一坨**线上遗留代码（屎山）** → 你发给模型 → 模型改完贴回 → GitHub Actions 云编译跑回归 → 失败自动生成带失败明细的新提示词。

- 13 个关卡，难度递增（第 13 关「JSON 解析器」是超纲变态题：手写 JsonLite 同时要修递归爆栈、转义、代理对、负数、严格模式、序列化不转义），每关都是一整个「遗留模块」：误导注释、死代码、吞异常、静态缓存、并发锁、递归爆栈……
- 每关 5 次机会；失败不扣次数只在判题成功时扣 1 次
- 多人 / 多轮：每条记录带选手名与轮次
- 判题在云端编译执行，手机端不需要 JDK

## 安装

Releases 里下载最新的 `shishan-bench.apk`（debug 签名，可直接安装，Android 5.0+）。

## 第一次用

1. 打开「设置」
2. 填 GitHub 用户名、评测仓库名（不存在会自动建私有库）、classic PAT（勾 repo + workflow）
3. 点「保存并检查仓库」，出现 ✓ 即可判题

AI 代答可选：填 OpenAI 兼容的 base url / key / model，App 内直接让模型答题。

## 关卡设计

每个关卡文件是一个完整的 `public class Bench`（单文件、无依赖），文件头是「交接备注 / 工单原文」式的提示，文件尾是 `main` 回归脚本：

```
CASE 1 PASS
SUMMARY PASS 7/7
```

全 PASS 通关；每次判题消耗 1 次机会，网络失败不扣。

题库源文件与参考答案在仓库 `level-src/`（fixed 为参考修复版，buggy 为 App 内题面）。
