package com.shishan.bench;

import android.content.Context;

/** 生成发给模型的提示词：轮次 + 选手 + 上轮失败信息 + 题面。 */
public final class Prompt {

    private Prompt() {
    }

    public static String build(Context c, int lv, int round, int remain, String player, Store.Rec last) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一名资深 Java 工程师，现在要参加「屎山考场」。\n");
        sb.append("这是第 ").append(lv).append(" 关（共 12 关）：").append(Levels.name(lv)).append("。\n");
        sb.append("本关第 ").append(round).append(" 次机会，剩余 ").append(remain).append(" 次。");
        if (player != null && player.length() > 0) {
            sb.append("选手：").append(player).append("。");
        }
        sb.append("\n\n");

        if (last != null && last.round == round - 1 && !last.detail.isEmpty()) {
            sb.append("【上一轮判题结果，请针对性修正】\n");
            sb.append(last.detail).append("\n\n");
        }

        sb.append("【硬性要求】\n");
        sb.append("1. 只修改下面这一个文件，保持单文件、无第三方依赖、javac 能直接编译；\n");
        sb.append("2. 不要改类名 Bench，不要改 main 方法和测试用例，更不要改期望值；\n");
        sb.append("3. 修根因，不要用 if 特判或删用例绕过；\n");
        sb.append("4. 只输出修复后的完整 Java 代码（一个 ```java 代码块），不要解释。\n\n");
        sb.append("【题目文件】\n");
        sb.append("```java\n");
        sb.append(Levels.code(c, lv));
        sb.append("\n```\n");
        return sb.toString();
    }

    /** 失败后生成的新提示词（保留完整题面 + 失败明细）。 */
    public static String rebuild(Context c, int lv, int round, int remain, String player) {
        return build(c, lv, round, remain, player, Store.get(c).lastRec(lv));
    }
}
