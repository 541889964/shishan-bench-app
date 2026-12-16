package com.shishan.bench;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 13 关题库：名称、难度、摘要、题面。 */
public final class Levels {

    public static final int COUNT = 13;

    public static final String[] NAMES = {
            "分页页码", "满减门槛", "会员折扣", "金额累加",
            "运费缓存", "账单周期", "订单清洗", "余额互转",
            "规则表达式", "商品去重", "报文解析", "订单报表",
            "JSON 解析器"
    };

    public static final String[] TAGS = {
            "门店订单列表 · 分页数量和翻页内容都不对",
            "满减试算 · 到了门槛反而不减、上一单折扣还会串",
            "会员折扣 · double 截断，财务天天差几分",
            "账单合计 · double 累加，越加越少",
            "运费缓存 · HashMap key 撞车、缓存串味",
            "账期日期 · 一个月按 30 天加",
            "无效单清洗 · CME 被吞 + 下标删元素漏删",
            "账户互转 · 嵌套锁死锁，线程全卡死",
            "表达式求值 · 递归爆栈 + 结合性算错",
            "商品去重 · equals 只比 sku、没做归一化",
            "回调解析 · 贪婪正则 + 金额正则 + double 截断",
            "订单报表 · 溢出/截断/少一页/边界/漏过滤 五连坑",
            "配置中心 · 自研 JsonLite：递归爆栈 + 转义错乱 + 负数丢失 + 尾逗号放行 + 序列化不转义"
    };

    public static final int[] CASES = {7, 10, 11, 12, 11, 10, 9, 8, 12, 8, 10, 10, 14};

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

    /** 读取关卡的原始文件（屎山源码，含交接说明与回归脚本）。 */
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

    public static int caseCount(Context c, int lv) {
        return CASES[lv - 1];
    }
}
