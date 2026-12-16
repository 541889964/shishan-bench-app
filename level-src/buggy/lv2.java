import java.util.ArrayList;
import java.util.List;

/*
 * ================================================================================
 *  营销中心 · 满减试算  PromoCalc（外包 2017 年写的，改过 11 次）
 *
 *  工单 #7781（商家投诉，优先级 P1）：
 *     「满 199 减 20、满 300 减 50、满 500 减 100，页面上写得清清楚楚，
 *       客户下单 199.00 结果一分没减；300.00 的只减了 20；还有人说 198.99 反而减了 20。
 *       你们自己看去吧。」—— 客服转述，原话更冲，删了。
 *
 *  运营配置（后台写死的，别改字符串，改了就对不上账）：
 *      19900:2000,30000:5000,50000:10000     单位：分
 *      不叠加，取满足条件的最高一档；刚好等于门槛也算「满」。
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    // 运营后台的配置，别动
    static final String RULE_STR = "19900:2000,30000:5000,50000:10000";

    static class MjRule {
        long threshold;
        long reduce;

        MjRule(long threshold, long reduce) {
            this.threshold = threshold;
            this.reduce = reduce;
        }
    }

    // 规则仓库：每次现解析，运营说改完要立刻生效（虽然字符串是写死的）
    static class RuleRepo {

        static List<MjRule> load() {
            List<MjRule> list = new ArrayList<MjRule>();
            String[] arr = RULE_STR.split(",");
            for (int i = 0; i < arr.length; i++) {
                String[] kv = arr[i].split(":");
                if (kv.length == 2) {
                    list.add(new MjRule(Long.parseLong(kv[0].trim()), Long.parseLong(kv[1].trim())));
                }
            }
            return list;
        }
    }

    // ---------------------------------------------------------------- 2017 老引擎（已废弃，别再调）
    static class PromoEngineV1 {

        static long calc(long amountFen) {
            if (amountFen >= 50000) {
                return amountFen - 10000;
            }
            if (amountFen >= 30000) {
                return amountFen - 5000;
            }
            if (amountFen >= 19900) {
                return amountFen - 2000;
            }
            return amountFen;
        }
    }

    // ---------------------------------------------------------------- 2021 新引擎
    static class PromoEngineV2 {

        // 2021-08 性能优化：复用上一次的折扣，省得每单都 new 一个
        static long lastDec = 0;

        static long calc(long amountFen) {
            List<MjRule> rules = RuleRepo.load();
            for (int i = 0; i < rules.size(); i++) {
                MjRule r = rules.get(i);
                if (amountFen > r.threshold) {
                    lastDec = r.reduce;
                }
            }
            // 兜底：减多了不能倒贴
            long pay = amountFen - lastDec;
            if (pay < 0) {
                pay = 0;
            }
            return pay;
        }
    }

    // ---------------------------------------------------------------- 对外门面
    static class PromoFacade {

        static long pay(long amountFen) {
            if (amountFen < 0) {
                throw new IllegalArgumentException("amount < 0");
            }
            // 曾经这里还有个会员折扣，2022 年下线了，switch 留着方便回滚
            int mode = 2;
            switch (mode) {
                case 1:
                    return PromoEngineV1.calc(amountFen);
                default:
                    return PromoEngineV2.calc(amountFen);
            }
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

    public static void main(String[] args) {
        // Case 1 最高档正常
        long a1 = PromoFacade.pay(120000);
        check(1, "120000", a1 == 110000, "110000", String.valueOf(a1));

        // Case 2 刚好 19900
        long a2 = PromoFacade.pay(19900);
        check(2, "exact 19900", a2 == 17900, "17900", String.valueOf(a2));

        // Case 3 差一分 19899
        long a3 = PromoFacade.pay(19899);
        check(3, "19899", a3 == 19899, "19899", String.valueOf(a3));

        // Case 4 19901
        long a4 = PromoFacade.pay(19901);
        check(4, "19901", a4 == 17901, "17901", String.valueOf(a4));

        // Case 5 刚好 30000 应减 5000
        long a5 = PromoFacade.pay(30000);
        check(5, "exact 30000", a5 == 25000, "25000", String.valueOf(a5));

        // Case 6 29999 只减 2000
        long a6 = PromoFacade.pay(29999);
        check(6, "29999", a6 == 27999, "27999", String.valueOf(a6));

        // Case 7 刚好 50000 应减 10000
        long a7 = PromoFacade.pay(50000);
        check(7, "exact 50000", a7 == 40000, "40000", String.valueOf(a7));

        // Case 8 50001
        long a8 = PromoFacade.pay(50001);
        check(8, "50001", a8 == 40001, "40001", String.valueOf(a8));

        // Case 9 零元单不参与
        long a9 = PromoFacade.pay(0);
        check(9, "zero", a9 == 0, "0", String.valueOf(a9));

        // Case 10 再来一次刚好 19900（排除只对第一次生效的错觉）
        long a10 = PromoFacade.pay(19900);
        check(10, "exact 19900 again", a10 == 17900, "17900", String.valueOf(a10));

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
