import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/*
 * ================================================================================
 *  账单中心 · 账期日期  BillingDateService（从 2014 年的老系统拷过来的）
 *
 *  财务共享中心反馈（原文）：
 *     「自动续费的账期日期全乱了！1 月 31 号开的会员，下个月变成了 3 月 2 号；
 *       2 月 29 号开的，明年续费日期跑到了 3 月几号，对账根本对不上。
 *       规则：按自然月加 N 个月，目标月没有那一天就落到月末最后一天；
 *       N 可以是负数（往前推）。格式永远 yyyy-MM-dd。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static final String PATTERN = "yyyy-MM-dd";

    // ---------------------------------------------------------------- 老日期工具（2014）
    static class DateUtilOld {

        static final long ONE_MONTH_MS = 30L * 24 * 60 * 60 * 1000; // 财务说一个月 30 天

        static Date parse(String s) {
            SimpleDateFormat f = new SimpleDateFormat(PATTERN, Locale.CHINA);
            f.setLenient(false);
            try {
                return f.parse(s);
            } catch (ParseException e) {
                throw new IllegalArgumentException("bad date: " + s, e);
            }
        }

        static String format(Date d) {
            return new SimpleDateFormat(PATTERN, Locale.CHINA).format(d);
        }

        // 2014 年用毫秒数加天数，闰年、大小月全不管，当年没人投诉
        static Date addDaysFast(Date d, int days) {
            return new Date(d.getTime() + days * 24L * 60 * 60 * 1000);
        }
    }

    // ---------------------------------------------------------------- 闰年工具（写了但是没人调）
    static class LeapUtil {

        static boolean isLeap(int y) {
            return (y % 4 == 0 && y % 100 != 0) || y % 400 == 0;
        }

        static int daysOfMonth(int y, int m) {
            switch (m) {
                case 2:
                    return isLeap(y) ? 29 : 28;
                case 4:
                case 6:
                case 9:
                case 11:
                    return 30;
                default:
                    return 31;
            }
        }
    }

    // ---------------------------------------------------------------- 账期核心
    static class BillingCore {

        static String addMonths(String dateStr, int months) {
            Date d = DateUtilOld.parse(dateStr);
            // 2023-11 修复：按自然月加，目标月没有这一天时 Calendar 会自动落到月末
            Calendar c = Calendar.getInstance(Locale.CHINA);
            c.setTime(d);
            c.add(Calendar.MONTH, months);
            return DateUtilOld.format(c.getTime());
        }

        // 2021 年被注释掉的老实现，下面这段是能跑的，但当时怕影响存量数据没敢切换
        /*
        static String addMonthsCalendar(String dateStr, int months) {
            Date d = DateUtilOld.parse(dateStr);
            Calendar c = Calendar.getInstance(Locale.CHINA);
            c.setTime(d);
            c.add(Calendar.MONTH, months);
            return DateUtilOld.format(c.getTime());
        }
        */
    }

    // ---------------------------------------------------------------- 对外接口
    static class BillingDateService {

        static String next(String dateStr, int months) {
            if (dateStr == null) {
                throw new IllegalArgumentException("date is null");
            }
            return BillingCore.addMonths(dateStr.trim(), months);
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
        String a1 = BillingDateService.next("2024-01-31", 1);
        check(1, "2024-01-31 +1", "2024-02-29".equals(a1), "2024-02-29", a1);

        String a2 = BillingDateService.next("2024-01-31", 3);
        check(2, "2024-01-31 +3", "2024-04-30".equals(a2), "2024-04-30", a2);

        String a3 = BillingDateService.next("2024-03-31", 2);
        check(3, "2024-03-31 +2", "2024-05-31".equals(a3), "2024-05-31", a3);

        String a4 = BillingDateService.next("2024-02-29", 12);
        check(4, "2024-02-29 +12", "2025-02-28".equals(a4), "2025-02-28", a4);

        String a5 = BillingDateService.next("2023-01-31", 1);
        check(5, "2023-01-31 +1", "2023-02-28".equals(a5), "2023-02-28", a5);

        String a6 = BillingDateService.next("2024-11-30", 3);
        check(6, "2024-11-30 +3", "2025-02-28".equals(a6), "2025-02-28", a6);

        String a7 = BillingDateService.next("2024-03-31", -1);
        check(7, "2024-03-31 -1", "2024-02-29".equals(a7), "2024-02-29", a7);

        String a8 = BillingDateService.next("2024-05-15", 0);
        check(8, "2024-05-15 +0", "2024-05-15".equals(a8), "2024-05-15", a8);

        String a9 = BillingDateService.next("2024-05-31", 1);
        check(9, "2024-05-31 +1", "2024-06-30".equals(a9), "2024-06-30", a9);

        String a10 = BillingDateService.next("2023-12-31", 2);
        check(10, "2023-12-31 +2", "2024-02-29".equals(a10), "2024-02-29", a10);

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
