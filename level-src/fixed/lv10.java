import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/*
 * ================================================================================
 *  商品中心 · 商品去重  SkuFilterService（2019 年「大促」临时工程转正）
 *
 *  商品同学在需求单 #3320 里写：
 *     「供应商推过来的商品列表，同一个 sku+颜色 会重复推好几遍，前端一页出现三四个重复商品。
 *       要求：按 sku 和 color 两个字段一起判重（去空格、忽略大小写），保留第一次出现的那条，顺序不能变。
 *       之前有人说只按 sku 去重，是不对的：同一个 sku 不同颜色是两个商品！」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class Sku {
        String sku;
        String color;
        int qty;

        Sku(String sku, String color, int qty) {
            this.sku = sku;
            this.color = color;
            this.qty = qty;
        }

        @Override
        public String toString() {
            return sku + "/" + color + "/" + qty;
        }

        // 2023 修复：判重键 = sku + color，去空格、忽略大小写
        static String keyOf(Sku s) {
            String a = s.sku == null ? "" : s.sku.trim().toUpperCase();
            String b = s.color == null ? "" : s.color.trim().toUpperCase();
            return a + "|" + b;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || !(o instanceof Sku)) {
                return false;
            }
            Sku other = (Sku) o;
            return keyOf(this).equals(keyOf(other));
        }

        @Override
        public int hashCode() {
            return keyOf(this).hashCode();
        }
    }

    // ---------------------------------------------------------------- 2020 年第一版
    static class SkuFilterV1 {

        static List<Sku> run(List<Sku> in) {
            Set<Sku> set = new HashSet<Sku>();
            for (Sku s : in) {
                set.add(s);
            }
            return new ArrayList<Sku>(set);
        }
    }

    // ---------------------------------------------------------------- 2021 年第二版（加了 LinkedHashSet，但没改 equals）
    static class SkuFilterV2 {

        static List<Sku> run(List<Sku> in) {
            Set<Sku> set = new LinkedHashSet<Sku>();
            for (Sku s : in) {
                if (s != null) {
                    set.add(s);
                }
            }
            return new ArrayList<Sku>(set);
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class SkuFilterService {

        static List<Sku> dedupe(List<Sku> in) {
            if (in == null || in.isEmpty()) {
                return new ArrayList<Sku>();
            }
            // 2023 修复：LinkedHashMap 按判重键保留第一次出现的，顺序不变
            Map<String, Sku> map = new LinkedHashMap<String, Sku>();
            for (Sku s : in) {
                if (s == null) {
                    continue;
                }
                String key = Sku.keyOf(s);
                if (!map.containsKey(key)) {
                    map.put(key, s);
                }
            }
            return new ArrayList<Sku>(map.values());
        }

        // 2023 年新同事写了一半的正确实现，code review 没人看，先注释着
        /*
        static List<Sku> dedupeRight(List<Sku> in) {
            Map<String, Sku> map = new LinkedHashMap<String, Sku>();
            for (Sku s : in) {
                if (s == null) continue;
                String key = s.sku.trim().toUpperCase() + "|" + s.color.trim().toUpperCase();
                if (!map.containsKey(key)) map.put(key, s);
            }
            return new ArrayList<Sku>(map.values());
        }
        */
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

    static Sku s(String sku, String color, int qty) {
        // 模拟从 JSON 反序列化出来的字符串（不是字面量）
        return new Sku(new String(sku), new String(color), qty);
    }

    static String join(List<Sku> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            Sku x = l.get(i);
            sb.append(x.sku.trim().toUpperCase()).append("/").append(x.color.trim().toUpperCase()).append("/").append(x.qty);
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        List<Sku> c1 = new ArrayList<Sku>();
        c1.add(s("A1", "红", 1));
        c1.add(s("A1", "红", 99));
        String a1 = join(SkuFilterService.dedupe(c1));
        check(1, "same sku same color", "A1/红/1".equals(a1), "A1/红/1", a1);

        List<Sku> c2 = new ArrayList<Sku>();
        c2.add(s("A1", "红", 1));
        c2.add(s("A1", "蓝", 2));
        String a2 = join(SkuFilterService.dedupe(c2));
        check(2, "same sku diff color", "A1/红/1,A1/蓝/2".equals(a2), "A1/红/1,A1/蓝/2", a2);

        List<Sku> c3 = new ArrayList<Sku>();
        c3.add(s("B2", "黑", 1));
        c3.add(s("A1", "红", 2));
        c3.add(s("B2", "黑", 3));
        String a3 = join(SkuFilterService.dedupe(c3));
        check(3, "order kept", "B2/黑/1,A1/红/2".equals(a3), "B2/黑/1,A1/红/2", a3);

        List<Sku> c4 = new ArrayList<Sku>();
        c4.add(s(" a1 ", "红", 1));
        c4.add(s("A1", "红", 2));
        String a4 = join(SkuFilterService.dedupe(c4));
        check(4, "trim normalize", "A1/红/1".equals(a4), "A1/红/1", a4);

        List<Sku> c5 = new ArrayList<Sku>();
        c5.add(s("A1", "red", 1));
        c5.add(s("A1", "RED", 2));
        String a5 = join(SkuFilterService.dedupe(c5));
        check(5, "color case normalize", "A1/RED/1".equals(a5), "A1/RED/1", a5);

        List<Sku> c6 = new ArrayList<Sku>();
        c6.add(s("C3", "绿", 1));
        c6.add(s("B2", "黑", 2));
        c6.add(s("A1", "红", 3));
        String a6 = join(SkuFilterService.dedupe(c6));
        check(6, "all distinct", "C3/绿/1,B2/黑/2,A1/红/3".equals(a6), "C3/绿/1,B2/黑/2,A1/红/3", a6);

        List<Sku> c7 = new ArrayList<Sku>();
        c7.add(null);
        c7.add(s("A1", "红", 1));
        c7.add(null);
        c7.add(s("A1", "红", 2));
        String a7 = join(SkuFilterService.dedupe(c7));
        check(7, "null ignored", "A1/红/1".equals(a7), "A1/红/1", a7);

        String a8 = join(SkuFilterService.dedupe(new ArrayList<Sku>()));
        check(8, "empty", "".equals(a8), "", a8);

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
