import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/*
 * ================================================================================
 *  财务对账 · 账单合计  BillSumService（从 2015 年的 Struts 项目一路搬过来的）
 *
 *  对账组刘姐在群里 @所有人：
 *     「这个月的账单合计又对不上，差 1 分 2 分的，供应商说我们少付钱。
 *       金额都是两位小数的字符串，合计算到分，一分都不能少！
 *       还有 2.675 这种三位小数的历史脏数据，按分四舍五入（半分进一）。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class BillLine {
        String dept;
        String amountYuan; // 形如 "12.34"，可能带 ¥ 或千分位逗号，可能为负（退款）

        BillLine(String dept, String amountYuan) {
            this.dept = dept;
            this.amountYuan = amountYuan;
        }
    }

    // ---------------------------------------------------------------- 2015 年的老工具类
    static class BillCalcOld {

        static float sumV1(List<BillLine> lines) {
            float s = 0f;
            for (int i = 0; i < lines.size(); i++) {
                s += Float.parseFloat(clean(lines.get(i).amountYuan));
            }
            return s;
        }

        // 2017 年「升级」成 double，说精度更高
        static double sumV2(List<BillLine> lines) {
            double s = 0d;
            for (int i = 0; i < lines.size(); i++) {
                String t = clean(lines.get(i).amountYuan);
                if (t.length() == 0) {
                    continue;
                }
                try {
                    s += Double.parseDouble(t);
                } catch (Exception e) {
                    // 脏数据跳过，别问为什么，问就是线上这么跑的
                    System.out.println("[WARN] bad amount: " + t);
                }
            }
            return s;
        }

        static String clean(String s) {
            if (s == null) {
                return "";
            }
            return s.trim().replace("¥", "").replace(",", "");
        }
    }

    // ---------------------------------------------------------------- 部门小计（看着很正经）
    static class DeptSubtotal {

        static Map<String, Double> byDept(List<BillLine> lines) {
            Map<String, Double> map = new HashMap<String, Double>();
            for (BillLine l : lines) {
                String d = l.dept == null ? "" : l.dept;
                Double old = map.get(d);
                double cur = old == null ? 0d : old.doubleValue();
                cur += BillCalcOld.sumV2(single(l));
                map.put(d, cur);
            }
            return map;
        }

        static List<BillLine> single(BillLine l) {
            List<BillLine> one = new ArrayList<BillLine>();
            one.add(l);
            return one;
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class BillSumService {

        // 返回合计（单位：分）。2022 年起改用 BigDecimal 精确累加，别再换回 double！
        static long totalFen(List<BillLine> lines) {
            if (lines == null || lines.isEmpty()) {
                return 0L;
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (BillLine l : lines) {
                String t = BillCalcOld.clean(l.amountYuan);
                if (t.length() == 0) {
                    continue;
                }
                sum = sum.add(new BigDecimal(t));
            }
            // 元 → 分，四舍五入到分
            return sum.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValue();
        }

        // 给前端展示用，2020 年后没人调了
        static String totalYuan(List<BillLine> lines) {
            return String.format("%.2f", totalFen(lines) / 100.0);
        }
    }

    // ================================================================ 回归脚本（不要动）
    static int passed = 0;
    static int failed = 0;

    static void check(int no, String name, boolean ok, String expected, String actual) {
        if (ok) {
            passed++;
            System.out.println("CASE " + no + " PASS");
        } else {
            failed++;
            System.out.println("CASE " + no + " FAIL");
            System.out.println("[FAIL] Case " + no + " - " + name + " expected=" + expected + " actual=" + actual);
        }
    }

    static List<BillLine> lines(String... amounts) {
        List<BillLine> l = new ArrayList<BillLine>();
        for (int i = 0; i < amounts.length; i++) {
            l.add(new BillLine("D0", amounts[i]));
        }
        return l;
    }

    public static void main(String[] args) {
        long a1 = BillSumService.totalFen(lines("0.05", "0.05", "0.05", "0.05", "0.05", "0.05", "0.05", "0.05", "0.05", "0.05"));
        check(1, "ten 0.05", a1 == 50, "50", String.valueOf(a1));

        long a2 = BillSumService.totalFen(lines("1.15"));
        check(2, "1.15", a2 == 115, "115", String.valueOf(a2));

        long a3 = BillSumService.totalFen(lines("0.29"));
        check(3, "0.29", a3 == 29, "29", String.valueOf(a3));

        long a4 = BillSumService.totalFen(lines("2.675"));
        check(4, "2.675", a4 == 268, "268", String.valueOf(a4));

        long a5 = BillSumService.totalFen(lines("4.35"));
        check(5, "4.35", a5 == 435, "435", String.valueOf(a5));

        long a6 = BillSumService.totalFen(lines("1.13"));
        check(6, "1.13", a6 == 113, "113", String.valueOf(a6));

        long a7 = BillSumService.totalFen(lines("0.1", "0.1", "0.1", "0.1", "0.1", "0.1", "0.1", "0.1", "0.1", "0.1"));
        check(7, "ten 0.1", a7 == 100, "100", String.valueOf(a7));

        long a8 = BillSumService.totalFen(lines("19.99", "0.01", "-3.00"));
        check(8, "refund", a8 == 1700, "1700", String.valueOf(a8));

        long a9 = BillSumService.totalFen(lines("33.33", "33.33", "33.34"));
        check(9, "33.33 x2", a9 == 10000, "10000", String.valueOf(a9));

        long a10 = BillSumService.totalFen(lines("99999999.99", "0.01"));
        check(10, "big total", a10 == 10000000000L, "10000000000", String.valueOf(a10));

        long a11 = BillSumService.totalFen(lines("  ¥1,000.00 ", "¥0.10"));
        check(11, "dirty format", a11 == 100010, "100010", String.valueOf(a11));

        long a12 = BillSumService.totalFen(lines());
        check(12, "empty", a12 == 0, "0", String.valueOf(a12));

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
