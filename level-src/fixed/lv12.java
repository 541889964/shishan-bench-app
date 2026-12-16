import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/*
 * ================================================================================
 *  运营报表 · 订单汇总  OrderReportService
 *  （2013 年 Excel VBA → 2015 年 Java → 2018 年换过一拨人 → 2021 年又换过一拨人）
 *
 *  老板在周会上把报表摔了，运营总监连夜发来一封邮件（节选）：
 *     「订单报表每个数字都是错的：总金额能变成负数（周二那次），客单价永远少几分，
 *       页数总比实际少一页，满 500 元的大额单永远少算一单，已取消的单子还混在大额单里！
 *       口径：已取消（status=9）的订单不参与任何统计；
 *             总金额 = 剩余订单金额之和（分，long）；
 *             客单价 = 总金额 / 订单数，四舍五入到分（半分进一），没有订单记 0；
 *             页数 = ceil(订单数 / pageSize)，没有订单记 0；
 *             大额单 = 金额 >= 50000 分的有效订单数量。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class Order {
        String id;
        long amountFen;
        int status; // 1 已支付 / 2 已退款 / 9 已取消

        Order(String id, long amountFen, int status) {
            this.id = id;
            this.amountFen = amountFen;
            this.status = status;
        }
    }

    // ---------------------------------------------------------------- 2015 年老报表（还留着，方便回滚）
    static class ReportLegacy {

        static String build(List<Order> orders, int pageSize) {
            int total = 0;
            int cnt = 0;
            for (int i = 0; i < orders.size(); i++) {
                Order o = orders.get(i);
                if (o.status == 9) {
                    continue;
                }
                total += o.amountFen;
                cnt++;
            }
            int avg = cnt == 0 ? 0 : total / cnt;
            int pages = cnt / pageSize;
            int big = 0;
            for (int i = 0; i < orders.size(); i++) {
                if (orders.get(i).amountFen > 50000) {
                    big++;
                }
            }
            return "total=" + total + ";avg=" + avg + ";pages=" + pages + ";big=" + big + ";cnt=" + cnt;
        }
    }

    // ---------------------------------------------------------------- 2021 年「重构」后的核心（和上面一模一样，别问）
    static class ReportCore {

        static String build(List<Order> orders, int pageSize) {
            if (orders == null) {
                orders = new ArrayList<Order>();
            }
            if (pageSize <= 0) {
                pageSize = 10;
            }
            // 第一遍：算总金额、订单数（2023 修复：total 必须是 long，取消单一律跳过）
            long total = 0L;
            int cnt = 0;
            for (Order o : orders) {
                if (o.status == 9) {
                    continue;
                }
                total += o.amountFen;
                cnt++;
            }

            // 第二遍：客单价（分），四舍五入到分
            long avg = 0L;
            if (cnt > 0) {
                avg = new BigDecimal(total).divide(new BigDecimal(cnt), 0, RoundingMode.HALF_UP).longValue();
            }

            // 第三遍：页数，向上取整（2023 修复：之前 cnt / pageSize 会少一页）
            long pages = 0L;
            if (cnt > 0) {
                pages = (cnt + pageSize - 1L) / pageSize;
            }

            // 第四遍：大额单（2023 修复：必须跳过已取消订单，且「满 50000」含等于）
            int big = 0;
            for (Order o : orders) {
                if (o.status == 9) {
                    continue;
                }
                if (o.amountFen >= 50000) {
                    big++;
                }
            }

            // 第五遍：拼字符串（2013 年 VBA 的 & 拼法翻译过来的）
            String s = "total=" + total + ";avg=" + avg + ";pages=" + pages + ";big=" + big + ";cnt=" + cnt;
            return s;
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class OrderReportService {

        static String gen(List<Order> orders, int pageSize) {
            // 2022 年做过一版新报表，没上线，留着 Feature Flag
            boolean useNew = false;
            if (useNew) {
                return ReportLegacy.build(orders, pageSize);
            }
            return ReportCore.build(orders, pageSize);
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

    static Order o(long amount, int status) {
        return new Order("x", amount, status);
    }

    static List<Order> list(Order... arr) {
        List<Order> out = new ArrayList<Order>();
        for (int i = 0; i < arr.length; i++) {
            out.add(arr[i]);
        }
        return out;
    }

    static void caseReport(int no, String name, List<Order> orders, int pageSize, String expected) {
        try {
            String got = OrderReportService.gen(orders, pageSize);
            check(no, name, expected.equals(got), expected, got);
        } catch (Throwable t) {
            failed++;
            System.out.println("CASE " + no + " FAIL");
            System.out.println("[FAIL] Case " + no + " - " + name + " expected=" + expected + " threw=" + t.getClass().getSimpleName());
        }
    }

    public static void main(String[] args) {
        caseReport(1, "small", list(o(10000, 1), o(60000, 1), o(49999, 1)), 2,
                "total=119999;avg=40000;pages=2;big=1;cnt=3");

        caseReport(2, "exact 50000", list(o(50000, 1)), 10,
                "total=50000;avg=50000;pages=1;big=1;cnt=1");

        caseReport(3, "cancelled excluded", list(o(60000, 9), o(10000, 1), o(70000, 1)), 5,
                "total=80000;avg=40000;pages=1;big=1;cnt=2");

        List<Order> five = new ArrayList<Order>();
        for (int i = 0; i < 5; i++) {
            five.add(o(1000, 1));
        }
        caseReport(4, "exact pages", five, 2,
                "total=5000;avg=1000;pages=3;big=0;cnt=5");

        caseReport(5, "avg half up", list(o(1, 1), o(2, 1)), 5,
                "total=3;avg=2;pages=1;big=0;cnt=2");

        caseReport(6, "avg round down", list(o(1, 1), o(1, 1), o(2, 1)), 2,
                "total=4;avg=1;pages=2;big=0;cnt=3");

        List<Order> huge = new ArrayList<Order>();
        for (int i = 0; i < 30; i++) {
            huge.add(o(99999999L, 1));
        }
        caseReport(7, "int overflow", huge, 7,
                "total=2999999970;avg=99999999;pages=5;big=30;cnt=30");

        caseReport(8, "empty", list(), 10,
                "total=0;avg=0;pages=0;big=0;cnt=0");

        List<Order> mixed = new ArrayList<Order>();
        for (int i = 0; i < 10; i++) {
            mixed.add(o(40000, 1));
        }
        mixed.add(o(50000, 1));
        caseReport(9, "mixed", mixed, 4,
                "total=450000;avg=40909;pages=3;big=1;cnt=11");

        caseReport(10, "avg half exactly", list(o(100000001L, 1), o(0, 1)), 5,
                "total=100000001;avg=50000001;pages=1;big=1;cnt=2");

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
