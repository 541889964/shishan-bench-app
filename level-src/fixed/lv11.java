import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * ================================================================================
 *  支付网关 · 回调报文解析  CallbackParser（从 2017 年的微信支付回调改出来的）
 *
 *  线上告警 + 客服工单 #11204（早上 9 点，一大批「金额不对」「备注丢失」）：
 *     「回调报文格式几十年没变：key=value 用分号分隔，key 有 user、amt、note，
 *       还可能有别的字段；字段顺序不固定；note 里允许有等号和空格，但不会有分号。
 *       amt 固定是 ¥ + 金额（两位小数）。结果：解析出来的 user 对了，但金额经常少几分钱，
 *       或者干脆是 0，note 也没了。现在用户投诉到支付渠道去了。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class OrderMsg {
        String user;
        String note;
        long amountFen; // 分

        @Override
        public String toString() {
            return user + "|" + note + "|" + amountFen;
        }
    }

    // ---------------------------------------------------------------- 老工具（2017，没人敢删）
    static class RegexUtil {

        static final Pattern PAIR = Pattern.compile("(\\w+)=(.*)");
        static final Pattern AMT = Pattern.compile("¥(\\d+\\.\\d)");

        static Map<String, String> toMap(String line) {
            Map<String, String> map = new HashMap<String, String>();
            Matcher m = PAIR.matcher(line);
            while (m.find()) {
                map.put(m.group(1).toLowerCase(), m.group(2));
            }
            return map;
        }
    }

    // ---------------------------------------------------------------- 解析核心
    static class CallbackCore {

        static OrderMsg parse(String line) {
            OrderMsg msg = new OrderMsg();
            if (line == null) {
                return msg;
            }
            // 2023 修复：按第一个 '=' 切 key/value、按 ';' 切字段；金额用 BigDecimal 精确转分
            String[] parts = line.split(";");
            for (int i = 0; i < parts.length; i++) {
                int p = parts[i].indexOf('=');
                if (p <= 0) {
                    continue;
                }
                String k = parts[i].substring(0, p).trim().toLowerCase();
                String v = parts[i].substring(p + 1);
                if (k.equals("user")) {
                    msg.user = v;
                } else if (k.equals("note")) {
                    msg.note = v;
                } else if (k.equals("amt")) {
                    String t = v.trim();
                    if (t.startsWith("¥")) {
                        t = t.substring(1);
                    }
                    msg.amountFen = new BigDecimal(t).movePointRight(2).longValueExact();
                }
            }
            return msg;
        }

        // 2020 年新同事写的按分号切的版本，说更稳，但当时灰度包没发出去
        /*
        static OrderMsg parseBySplit(String line) {
            OrderMsg msg = new OrderMsg();
            String[] parts = line.split(";");
            for (int i = 0; i < parts.length; i++) {
                int p = parts[i].indexOf('=');
                if (p <= 0) continue;
                String k = parts[i].substring(0, p).trim().toLowerCase();
                String v = parts[i].substring(p + 1);
                if (k.equals("user")) msg.user = v;
                else if (k.equals("note")) msg.note = v;
                else if (k.equals("amt")) {
                    String t = v.trim();
                    if (t.startsWith("¥")) t = t.substring(1);
                    msg.amountFen = new BigDecimal(t).movePointRight(2).longValueExact();
                }
            }
            return msg;
        }
        */
    }

    // ---------------------------------------------------------------- 对外接口
    static class CallbackParser {

        static OrderMsg parse(String line) {
            return CallbackCore.parse(line);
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

    static void caseParse(int no, String name, String line, String expected) {
        try {
            String got = String.valueOf(CallbackParser.parse(line));
            check(no, name, expected.equals(got), expected, got);
        } catch (Throwable t) {
            failed++;
            System.out.println("CASE " + no + " FAIL");
            System.out.println("[FAIL] Case " + no + " - " + name + " expected=" + expected + " threw=" + t.getClass().getSimpleName());
        }
    }

    public static void main(String[] args) {
        caseParse(1, "note has =", "user=张三;amt=¥12.50;note=a=b", "张三|a=b|1250");
        caseParse(2, "order shuffled", "amt=¥12.05;user=李四;note=加急", "李四|加急|1205");
        caseParse(3, "empty note", "note=;user=王五;amt=¥0.99", "王五||99");
        caseParse(4, "multi = note", "user=zhao;amt=¥1234.56;note=x=y=z;extra=1", "zhao|x=y=z|123456");
        caseParse(5, "text note", "user=钱七;amt=¥100.00;note=null", "钱七|null|10000");
        caseParse(6, "note space", "note=hello world;user=a;amt=¥3.07", "a|hello world|307");
        caseParse(7, "big amount", "user=周九;amt=¥99999999.99;note=大额", "周九|大额|9999999999");
        caseParse(8, "zero one", "user=吴十;amt=¥0.10;note=尾数", "吴十|尾数|10");
        caseParse(9, "note first", "note=空值测试;user=郑十一;amt=¥7.00", "郑十一|空值测试|700");
        caseParse(10, "cents 09", "user=冯十二;amt=¥5.09;note=零钱", "冯十二|零钱|509");

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
