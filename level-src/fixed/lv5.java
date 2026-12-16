import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/*
 * ================================================================================
 *  物流中心 · 运费试算  FreightService（2018 年「小促」项目遗留）
 *
 *  物流组老周在工单 #9032 里写了三行字：
 *     「有商家反馈：同一个人，在 A 店和 B 店买东西，运费居然一样？！
 *       还有人 3 斤的包裹按 1 斤收钱。偏远地区有时候也不加钱。
 *       规则没变：首重 1 公斤（1000 克），超出的部分每 500 克加 200 分，不足 500 克按 500 克算；
 *       偏远省份（XJ/XZ/NM/QH/NX）加 600 分；店铺首重 800 分，shopId 除以 3 的余数每 1 档多 100 分。
 *       重量 <= 0 直接返回 0。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class FeeConfig {
        static final long FIRST_FEE = 800L;
        static final int FIRST_WEIGHT = 1000;
        static final int STEP_WEIGHT = 500;
        static final long STEP_FEE = 200L;
        static final long REMOTE_EXTRA = 600L;
        static final String REMOTE_AREAS = "XJ,XZ,NM,QH,NX";
    }

    // ---------------------------------------------------------------- 工具
    static class AreaUtil {

        static boolean isRemote(String region) {
            if (region == null) {
                return false;
            }
            List<String> remote = Arrays.asList(FeeConfig.REMOTE_AREAS.split(","));
            // 2019 年这里写过 region.startsWith("X")，把 XJ 和 XZ 算对了，但把内部测试区 XA 也算成偏远，被投诉后改了
            return remote.contains(region.trim().toUpperCase());
        }
    }

    // ---------------------------------------------------------------- 运费核心
    static class FreightCore {

        // 2023-02 修复：缓存 key 必须带上所有影响运费的维度，并用 '|' 分隔防止串号
        static final Map<String, Long> FEE_CACHE = new HashMap<String, Long>();

        // 统计用，别删，监控大盘在读
        static int hit = 0;
        static int miss = 0;

        static long calc(long uid, long shopId, String region, int weightGram) {
            if (weightGram <= 0) {
                return 0L;
            }
            String key = uid + "|" + shopId + "|" + region + "|" + weightGram;
            Long cached = FEE_CACHE.get(key);
            if (cached != null) {
                hit++;
                return cached.longValue();
            }
            miss++;

            long fee = FeeConfig.FIRST_FEE + (shopId % 3) * 100L;
            if (weightGram > FeeConfig.FIRST_WEIGHT) {
                int extraGram = weightGram - FeeConfig.FIRST_WEIGHT;
                int steps = (extraGram + FeeConfig.STEP_WEIGHT - 1) / FeeConfig.STEP_WEIGHT;
                fee += steps * FeeConfig.STEP_FEE;
            }
            if (AreaUtil.isRemote(region)) {
                fee += FeeConfig.REMOTE_EXTRA;
            }
            FEE_CACHE.put(key, Long.valueOf(fee));
            return fee;
        }

        // 2020 年压测用的清缓存接口，没上线
        static void clearCache() {
            FEE_CACHE.clear();
            hit = 0;
            miss = 0;
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class FreightService {

        static long freight(long uid, long shopId, String region, int weightGram) {
            // 参数校验：uid 为负数说明是游客，按 0 处理
            if (uid < 0) {
                uid = 0;
            }
            return FreightCore.calc(uid, shopId, region, weightGram);
        }

        static String show(long uid, long shopId, String region, int weightGram) {
            return String.format("%.2f", freight(uid, shopId, region, weightGram) / 100.0);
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
        long a1 = FreightService.freight(1, 23, "SH", 500);
        check(1, "uid1 shop23", a1 == 1000, "1000", String.valueOf(a1));

        long a2 = FreightService.freight(12, 3, "SH", 500);
        check(2, "uid12 shop3 collision", a2 == 800, "800", String.valueOf(a2));

        long a3 = FreightService.freight(5, 4, "SH", 500);
        check(3, "uid5 shop4 base", a3 == 900, "900", String.valueOf(a3));

        long a4 = FreightService.freight(5, 4, "SH", 2500);
        check(4, "same user shop heavier", a4 == 1500, "1500", String.valueOf(a4));

        long a5 = FreightService.freight(5, 4, "XJ", 500);
        check(5, "same user shop remote", a5 == 1500, "1500", String.valueOf(a5));

        long a6 = FreightService.freight(7, 4, "XJ", 1200);
        check(6, "remote 1200g", a6 == 1700, "1700", String.valueOf(a6));

        long a7 = FreightService.freight(1, 23, "SH", 1600);
        check(7, "uid1 shop23 heavier", a7 == 1400, "1400", String.valueOf(a7));

        long a8 = FreightService.freight(8, 2, "BJ", 1001);
        check(8, "1001g", a8 == 1200, "1200", String.valueOf(a8));

        long a9 = FreightService.freight(9, 9, "SH", 0);
        check(9, "zero weight", a9 == 0, "0", String.valueOf(a9));

        long a10 = FreightService.freight(10, 10, "NX", 1000);
        check(10, "NX remote", a10 == 1500, "1500", String.valueOf(a10));

        long a11 = FreightService.freight(1, 23, "SH", 500);
        check(11, "repeat same query", a11 == 1000, "1000", String.valueOf(a11));

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
