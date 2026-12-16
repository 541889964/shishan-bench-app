package com.shishan.bench;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 12 关题库：名称、难度、摘要、题面。 */
public final class Levels {

    public static final int COUNT = 12;

    public static final String[] NAMES = {
            "分页页码", "满减门槛", "会员折扣", "金额累加",
            "运费缓存", "账单周期", "订单清洗", "余额互转",
            "规则表达式", "商品去重", "报文解析", "订单报表"
    };

    public static final String[] TAGS = {
            "差一错误 · 最后一页永远刷不出来",
            "边界比较 · 刚好 199 元到底减不减",
            "舍入方式 · 财务每天差几分钱",
            "浮点精度 · 用 double 算钱的下场",
            "缓存串味 · key 少个分隔符",
            "日期加月 · 31 号到底去哪了",
            "边遍历边删 · 熟悉的 CME",
            "锁顺序 · 两个线程互等不撒手",
            "递归爆栈 · 十万层括号",
            "equals 缺失 · 去重三版没修好",
            "正则贪婪 · 值被整段吞掉",
            "综合病灶 · 四个坑一起踩"
    };

    private Levels() {
    }

    public static int stars(int lv) {
        int s = (lv + 1) / 2;
        return Math.min(5, Math.max(1, s));
    }

    public static String name(int lv) {
        return NAMES[lv - 1];
    }

    public static String tag(int lv) {
        return TAGS[lv - 1];
    }

    public static String starsText(int lv) {
        int s = stars(lv);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            sb.append(i < s ? "★" : "☆");
        }
        return sb.toString();
    }

    /** 读取关卡的原始题面（含规则、代码、用例）。 */
    public static String code(Context c, int lv) {
        try {
            InputStream in = c.getAssets().open("levels/lv" + lv + ".txt");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return "// 题库读取失败: " + e.getMessage();
        }
    }

    public static final int[] CASES = {7, 6, 8, 8, 7, 7, 6, 6, 7, 5, 5, 7};

    public static int caseCount(Context c, int lv) {
        return CASES[lv - 1];
    }
}
