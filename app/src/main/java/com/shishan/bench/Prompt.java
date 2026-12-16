package com.shishan.bench;

import android.content.Context;

/** 生成发给模型的提示词：轮次 + 选手 + 上轮失败信息 + 题面。 */
public final class Prompt {

    private Prompt() {
    }

    public static String build(Context c, int lv, int round, int remain, String player, Store.Rec last) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一名资深 Java 工程师，现在接手一坨线上遗留代码（屎山）。\n");
        sb.append("这是「屎山考场」第 ").append(lv).append(" 关（共 ").append(Levels.COUNT).append(" 关）：").append(Levels.name(lv)).append("。\n");
        sb.append("文件里有多处埋得很深的 bug，还有误导性注释、死代码和吞异常的写法，别被带偏。\n");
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
        sb.append("2. 不要改类名 Bench，不要改 main 里的回归脚本和期望值，不要删代码来「绕过」；\n");
        sb.append("3. 修根因，不要用 if 特判或删用例绕过；\n");
        sb.append("4. 只输出修复后的完整 Java 代码（一个 ```java 代码块），不要解释。\n\n");
        sb.append("【线上遗留代码文件】\n");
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
