import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
 * ================================================================================
 *  门店订单列表接口  OrderLegacy v1.4
 *  2018 年外包交付，交接过 6 个人，现在是你在维护。
 *
 *  交接群里的原话（别删，后面还有人要问）：
 *  - 客服工单 #4412：商家后台订单列表，「共 4 页」但翻到第 4 页是空的；第 1 页还少了几条。
 *  - 张姐：这个接口别乱动，上次动完首页都白了。
 *  - 王工：分页那块是历史原因，先分页再过滤是为了「性能」，你们要改先想清楚。
 *
 *  要干的活：
 *    把这个文件里的问题修好。只改这一个文件，类名 Bench 不许动；
 *    main 里的冒烟脚本是线上回归用的，一个字符都别动（也别改期望值）。
 *    不要加依赖、不要拆文件、不要硬编码特判绕过。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    // ---------------------------------------------------------------- 实体
    static class Order {
        String id;
        int status;   // 9 = 用户删除
        int testFlag; // 1 = 测试单，不算数
        long amount;
        String shop;

        Order(String id, int status, int testFlag, long amount, String shop) {
            this.id = id;
            this.status = status;
            this.testFlag = testFlag;
            this.amount = amount;
            this.shop = shop;
        }

        @Override
        public String toString() {
            return id;
        }
    }

    // ---------------------------------------------------------------- 假库
    static class OrderDB {

        static final List<Order> ALL = new ArrayList<Order>();
        static boolean inited = false;

        static void init() {
            if (inited) {
                return;
            }
            inited = true;
            // S1：一百条历史单，混着删掉的和测试单
            for (int i = 0; i < 100; i++) {
                int status = (i % 7 == 3) ? 9 : 0;
                int test = (i % 11 == 5) ? 1 : 0;
                ALL.add(new Order("O" + (1000 + i), status, test, (i + 1) * 100L, "S1"));
            }
            // S2：开头连着四条被删的单
            for (int i = 0; i < 6; i++) {
                ALL.add(new Order("P" + (2000 + i), i < 4 ? 9 : 0, 0, 500L, "S2"));
            }
            // S3：全是测试单
            for (int i = 0; i < 3; i++) {
                ALL.add(new Order("T" + (3000 + i), 0, 1, 1L, "S3"));
            }
        }

        static List<Order> byShop(String shop) {
            init();
            List<Order> out = new ArrayList<Order>();
            for (Order o : ALL) {
                if (o.shop.equals(shop)) {
                    out.add(o);
                }
            }
            return out;
        }
    }

    // ---------------------------------------------------------------- 老分页工具
    static class PageMathOld {

        static int totalPages(int total, int pageSize) {
            if (pageSize <= 0) {
                return 0;
            }
            if (total <= 0) {
                return 0;
            }
            return (total + pageSize - 1) / pageSize;
        }

        // 2021 年新同事写的，说是对的，但上线前一晚被回滚了，所以没人敢调
        static int totalPagesV2(int total, int pageSize) {
            if (total <= 0 || pageSize <= 0) {
                return 0;
            }
            return (total + pageSize - 1) / pageSize;
        }

        // 这个也是老的，别问
        static int totalPagesV0(int total, int pageSize) {
            int p = 0;
            int left = total;
            while (left > 0) {
                p++;
                left -= pageSize;
            }
            return p;
        }
    }

    // ---------------------------------------------------------------- 过滤逻辑
    static class OrderFilter {

        static boolean valid(Order o) {
            if (o == null) {
                return false;
            }
            if (o.status == 9) {
                return false;
            }
            if (o.testFlag == 1) {
                return false;
            }
            return true;
        }

        static List<Order> apply(List<Order> in) {
            List<Order> out = new ArrayList<Order>();
            for (Order o : in) {
                if (valid(o)) {
                    out.add(o);
                }
            }
            return out;
        }
    }

    // ---------------------------------------------------------------- 分页核心
    static class OrderPageCore {

        // 王工 2020-03 改的：先把无效单过滤掉，再分页
        static List<Order> queryPage(String shop, int pageNo, int pageSize) {
            List<Order> raw = OrderDB.byShop(shop);
            if (pageNo <= 0 || pageSize <= 0) {
                return new ArrayList<Order>();
            }
            List<Order> valid = OrderFilter.apply(raw);
            int from = (pageNo - 1) * pageSize;
            if (from >= valid.size()) {
                return new ArrayList<Order>();
            }
            int to = Math.min(from + pageSize, valid.size());
            return new ArrayList<Order>(valid.subList(from, to));
        }

        static int pageCount(String shop, int pageSize) {
            List<Order> raw = OrderDB.byShop(shop);
            // 先拿到有效单总数
            int total = OrderFilter.apply(raw).size();
            return PageMathOld.totalPages(total, pageSize);
        }

        // 这个方法是老接口留下的，没人调了，但 IDE 里删不掉
        static int pageCountOld(String shop, int pageSize) {
            List<Order> raw = OrderDB.byShop(shop);
            return PageMathOld.totalPagesV0(raw.size(), pageSize);
        }
    }

    // ---------------------------------------------------------------- 对外接口（Controller 层）
    static class OrderPageApi {

        static int pages(String shop, int pageSize) {
            // Controller 里还有一层没用的缓存 map，2019 年加的
            Map<String, Integer> cache = new LinkedHashMap<String, Integer>();
            String key = shop + "_" + pageSize;
            if (cache.containsKey(key)) {
                return cache.get(key);
            }
            int p = OrderPageCore.pageCount(shop, pageSize);
            cache.put(key, p);
            return p;
        }

        static List<Order> list(String shop, int pageNo, int pageSize) {
            if (pageNo <= 0) {
                return new ArrayList<Order>();
            }
            return OrderPageCore.queryPage(shop, pageNo, pageSize);
        }
    }

    // ================================================================ 冒烟脚本（不要动）
    static int passed = 0;
    static int failed = 0;

    static String join(List<Order> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(list.get(i).id);
        }
        return sb.toString();
    }

    static List<Order> expected(String shop) {
        List<Order> out = new ArrayList<Order>();
        for (Order o : OrderDB.byShop(shop)) {
            if (o.status != 9 && o.testFlag != 1) {
                out.add(o);
            }
        }
        return out;
    }

    static List<Order> slice(List<Order> all, int pageNo, int pageSize) {
        int from = (pageNo - 1) * pageSize;
        if (pageNo <= 0 || from >= all.size()) {
            return new ArrayList<Order>();
        }
        int to = Math.min(from + pageSize, all.size());
        return new ArrayList<Order>(all.subList(from, to));
    }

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

    public static void main(String[] args) {
        OrderDB.init();

        // Case 1 页数：空店 0 页；S1 78 条有效单，每页 20 → 4 页
        int p0 = OrderPageApi.pages("S0", 20);
        int p1 = OrderPageApi.pages("S1", 20);
        check(1, "pageCount", p0 == 0 && p1 == 4, "0/4", p0 + "/" + p1);

        // Case 2 整除边界：78 条，每页 39 → 2 页
        int p2 = OrderPageApi.pages("S1", 39);
        check(2, "pageCount exact", p2 == 2, "2", String.valueOf(p2));

        // Case 3 第 1 页前 20 条
        List<Order> g3 = OrderPageApi.list("S1", 1, 20);
        List<Order> e3 = slice(expected("S1"), 1, 20);
        check(3, "page1 content", join(e3).equals(join(g3)), join(e3), join(g3));

        // Case 4 最后一页（第 4 页只剩 18 条）
        List<Order> g4 = OrderPageApi.list("S1", 4, 20);
        List<Order> e4 = slice(expected("S1"), 4, 20);
        check(4, "last page", e4.size() == g4.size() && join(e4).equals(join(g4)), e4.size() + ":" + join(e4), g4.size() + ":" + join(g4));

        // Case 5 越界页返回空
        List<Order> g5 = OrderPageApi.list("S1", 99, 20);
        check(5, "out of range", g5.isEmpty(), "0", String.valueOf(g5.size()));

        // Case 6 S2 开头四条已删，第一页应只剩 2 条有效单
        List<Order> g6 = OrderPageApi.list("S2", 1, 2);
        List<Order> e6 = slice(expected("S2"), 1, 2);
        check(6, "deleted at head", join(e6).equals(join(g6)), join(e6), join(g6));

        // Case 7 全是测试单的店页数应为 0
        int p7 = OrderPageApi.pages("S3", 10);
        check(7, "all invalid", p7 == 0, "0", String.valueOf(p7));

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
