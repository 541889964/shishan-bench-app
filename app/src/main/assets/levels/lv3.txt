import java.math.BigDecimal;
import java.math.RoundingMode;

/*
 * ================================================================================
 *  会员中心 · 折扣算价  MemberPriceService（原「积分商城」模块，2016 年的代码）
 *
 *  财务邮件（2026-11-28，抄送老板）：
 *     「会员价长期少收/多收几分钱，月底对账总差几百块，审计已经点名了。
 *       钻石 95 折、黄金 98 折，普通会员不打折；算到分，四舍五入（半分进一）。
 *       注意是『几分钱』——四舍五入到分，不是抹零！」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    // 会员等级：1 普通 / 2 黄金 / 3 钻石
    static final int LV_NORMAL = 1;
    static final int LV_GOLD = 2;
    static final int LV_DIAMOND = 3;

    // 后台配的折扣表，运营说永远不要动
    static final String RATE_TABLE = "1:100,2:98,3:95";

    // ---------------------------------------------------------------- 折扣率
    static class RateTable {

        static int percentOf(int level) {
            String[] arr = RATE_TABLE.split(",");
            for (int i = 0; i < arr.length; i++) {
                String[] kv = arr[i].split(":");
                if (kv.length == 2 && Integer.parseInt(kv[0].trim()) == level) {
                    return Integer.parseInt(kv[1].trim());
                }
            }
            // 会员等级配错的兜底：按普通会员
            return 100;
        }

        // 2018 年的写法，留作对照
        static double rateOf(int level) {
            return percentOf(level) / 100.0;
        }
    }

    // ---------------------------------------------------------------- 金额工具（三个版本，谁也不敢删）
    static class MoneyUtil {

        // V1：2016 年外包写的
        static long mul(long fen, double rate) {
            return (long) (fen * rate);
        }

        // V2：2019 年实习生写的，说「四舍五入一下就行」
        static long mulRound(long fen, double rate) {
            return Math.round(fen * rate);
        }

        // V3：2021 年架构师留下的，说以后都用这个，但是没人敢换
        static long mulHalfUp(long fen, int percent) {
            // 原价 * percent / 100，四舍五入到分
            return new BigDecimal(fen).multiply(new BigDecimal(percent))
                    .divide(new BigDecimal(100), 0, RoundingMode.HALF_UP).longValue();
        }

        // 元转分，当年只会 Integer.parseInt
        static long yuan2fen(String yuan) {
            return Long.parseLong(yuan.replace(".", ""));
        }
    }

    // ---------------------------------------------------------------- 折扣中心
    static class DiscountCenter {

        static long discount(long priceFen, int level) {
            int percent = RateTable.percentOf(level);
            // 2021 年切换过一次，配置开关在 DB 里，现在默认走老逻辑
            // boolean useNew = false; 2021-09 尝试切过新的，灰度没过，回滚了
            double rate = percent / 100.0;
            return MoneyUtil.mul(priceFen, rate);
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class MemberPriceService {

        static long quote(long priceFen, int level) {
            if (priceFen < 0) {
                throw new IllegalArgumentException("price < 0");
            }
            if (priceFen == 0) {
                return 0;
            }
            // 曾经这里还有积分抵扣，2019 年下线了，注释留着
            // long pts = PointsDao.query(uid); ...
            return DiscountCenter.discount(priceFen, level);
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
        long a1 = MemberPriceService.quote(1250, LV_DIAMOND);
        check(1, "diamond 1250", a1 == 1188, "1188", String.valueOf(a1));

        long a2 = MemberPriceService.quote(1050, LV_DIAMOND);
        check(2, "diamond 1050", a2 == 998, "998", String.valueOf(a2));

        long a3 = MemberPriceService.quote(25, LV_GOLD);
        check(3, "gold 25", a3 == 25, "25", String.valueOf(a3));

        long a4 = MemberPriceService.quote(1250, LV_GOLD);
        check(4, "gold 1250", a4 == 1225, "1225", String.valueOf(a4));

        long a5 = MemberPriceService.quote(1250, LV_NORMAL);
        check(5, "normal 1250", a5 == 1250, "1250", String.valueOf(a5));

        long a6 = MemberPriceService.quote(1, LV_DIAMOND);
        check(6, "diamond 1", a6 == 1, "1", String.valueOf(a6));

        long a7 = MemberPriceService.quote(10, LV_DIAMOND);
        check(7, "diamond 10", a7 == 10, "10", String.valueOf(a7));

        long a8 = MemberPriceService.quote(1999, LV_DIAMOND);
        check(8, "diamond 1999", a8 == 1899, "1899", String.valueOf(a8));

        long a9 = MemberPriceService.quote(5, LV_GOLD);
        check(9, "gold 5", a9 == 5, "5", String.valueOf(a9));

        long a10 = MemberPriceService.quote(999999999L, LV_DIAMOND);
        check(10, "diamond big", a10 == 949999999L, "949999999", String.valueOf(a10));

        long a11 = MemberPriceService.quote(0, LV_DIAMOND);
        check(11, "zero", a11 == 0, "0", String.valueOf(a11));

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
