import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
 * ================================================================================
 *  订单中心 · 无效单清洗  OrderCleanPipeline（2017 年写的，改过无数次）
 *
 *  数据组小陈的钉钉留言（截图贴在工单 #5510）：
 *     「每天凌晨跑清洗，跑完库里还一堆已删除/测试单，日志里一堆
 *       ConcurrentModificationException 被 catch 吞了。另外同一 orderNo 重复推过来的单子
 *       有时候能去掉，有时候留下两条三条。规则：已删除(status=9)和测试单(testFlag=1)去掉；
 *       剩下的同一个 orderNo 只保留第一条，顺序不变。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class Order {
        String id;
        String orderNo;
        int status;   // 9 = 已删除
        int testFlag; // 1 = 测试单

        Order(String id, String orderNo, int status, int testFlag) {
            this.id = id;
            this.orderNo = orderNo;
            this.status = status;
            this.testFlag = testFlag;
        }

        @Override
        public String toString() {
            return id;
        }
    }

    // ---------------------------------------------------------------- 清洗步骤 1：去无效单（2017）
    static class RemoveInvalidStep {

        static void run(List<Order> list) {
            // 2017 年就这么写的，一直跑着
            for (Order o : list) {
                if (o.status == 9 || o.testFlag == 1) {
                    list.remove(o);
                }
            }
        }

        // 2019 年新来的同事写的，说是用 iterator 安全，code review 时被说「没必要」没合进去
        static void runSafe(List<Order> list) {
            Iterator<Order> it = list.iterator();
            while (it.hasNext()) {
                Order o = it.next();
                if (o.status == 9 || o.testFlag == 1) {
                    it.remove();
                }
            }
        }
    }

    // ---------------------------------------------------------------- 清洗步骤 2：按 orderNo 去重（2018）
    static class DupStep {

        static void run(List<Order> list) {
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    if (list.get(i).orderNo.equals(list.get(j).orderNo)) {
                        list.remove(j);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- 管线
    static class OrderCleanPipeline {

        static List<Order> clean(List<Order> input) {
            if (input == null) {
                return new ArrayList<Order>();
            }
            List<Order> list = new ArrayList<Order>(input);
            try {
                RemoveInvalidStep.run(list);
            } catch (Exception e) {
                // 2017 年上线时为了「不让定时任务挂掉」加的，别删 —— 前任
                System.out.println("[WARN] RemoveInvalidStep error: " + e);
            }
            try {
                DupStep.run(list);
            } catch (Exception e) {
                System.out.println("[WARN] DupStep error: " + e);
            }
            return list;
        }

        // 老入口，定时任务现在还在调这个
        static List<Order> cleanOld(List<Order> input) {
            List<Order> list = new ArrayList<Order>(input);
            RemoveInvalidStep.run(list);
            return list;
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

    static Order o(String id, String no, int status, int test) {
        return new Order(id, no, status, test);
    }

    static String join(List<Order> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(l.get(i).id);
        }
        return sb.toString();
    }

    // 回归脚本自己的期望：先去无效，再按 orderNo 保留第一次出现
    static String expect(List<Order> in) {
        Map<String, Order> m = new LinkedHashMap<String, Order>();
        for (Order x : in) {
            if (x.status == 9 || x.testFlag == 1) {
                continue;
            }
            if (!m.containsKey(x.orderNo)) {
                m.put(x.orderNo, x);
            }
        }
        return join(new ArrayList<Order>(m.values()));
    }

    static List<Order> l(Order... arr) {
        List<Order> out = new ArrayList<Order>();
        for (Order x : arr) {
            out.add(x);
        }
        return out;
    }

    public static void main(String[] args) {
        String a1 = join(OrderCleanPipeline.clean(l()));
        check(1, "empty", "".equals(a1), "", a1);

        String a2 = join(OrderCleanPipeline.clean(l(o("1", "A", 0, 0), o("2", "B", 0, 0), o("3", "C", 0, 0))));
        check(2, "clean input", "1,2,3".equals(a2), "1,2,3", a2);

        List<Order> c3 = l(o("1", "A", 0, 0), o("2", "B", 9, 0), o("3", "C", 0, 0), o("4", "D", 9, 0), o("5", "E", 0, 0));
        String a3 = join(OrderCleanPipeline.clean(c3));
        check(3, "two deleted", expect(c3).equals(a3), expect(c3), a3);

        List<Order> c4 = l(o("1", "A", 9, 0), o("2", "B", 9, 0), o("3", "C", 0, 0), o("4", "D", 0, 1));
        String a4 = join(OrderCleanPipeline.clean(c4));
        check(4, "deleted head and test", expect(c4).equals(a4), expect(c4), a4);

        List<Order> c5 = l(o("1", "A", 0, 0), o("2", "B", 0, 0), o("3", "B", 0, 0), o("4", "B", 0, 0), o("5", "C", 0, 0));
        String a5 = join(OrderCleanPipeline.clean(c5));
        check(5, "consecutive dups", expect(c5).equals(a5), expect(c5), a5);

        List<Order> c6 = l(o("1", "A", 0, 0), o("2", "B", 0, 0), o("3", "A", 0, 0), o("4", "C", 0, 0), o("5", "B", 0, 0));
        String a6 = join(OrderCleanPipeline.clean(c6));
        check(6, "non-adjacent dups", expect(c6).equals(a6), expect(c6), a6);

        List<Order> c7 = l(o("1", "A", 9, 0), o("2", "A", 0, 0), o("3", "B", 0, 0));
        String a7 = join(OrderCleanPipeline.clean(c7));
        check(7, "deleted first same orderNo", expect(c7).equals(a7), expect(c7), a7);

        List<Order> c8 = l(o("1", "A", 0, 0), o("2", "A", 9, 0), o("3", "B", 0, 0));
        String a8 = join(OrderCleanPipeline.clean(c8));
        check(8, "deleted dup second", expect(c8).equals(a8), expect(c8), a8);

        List<Order> c9 = l(o("1", "A", 0, 1), o("2", "B", 0, 0), o("3", "A", 0, 0));
        String a9 = join(OrderCleanPipeline.clean(c9));
        check(9, "test order dup", expect(c9).equals(a9), expect(c9), a9);

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
