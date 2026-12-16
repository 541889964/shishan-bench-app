import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
 * ================================================================================
 *  配置中心 · 自研 JSON 工具  JsonLite（2016 年写的，因为当时架构师说「不许引第三方包」）
 *
 *  这次不是工单，是事故通报（P0，凌晨 3 点，值班的人已经提桶跑路了）：
 *     「配置中心解析大促的 JSON 配置，一遇到深层嵌套就 StackOverflowError，整个集群挂了；
 *       配置里有 unicode 转义的中文和 emoji 代理对，全变成乱码；负数直接解析失败；
 *       带换行转义的文案变成字母 n；运营手滑多打一个逗号居然被当合法配置吃进去了！」
 *
 *  口径（测试限定的 JSON 子集，别自由发挥）：
 *     - 只支持：对象、数组、字符串、整数（可为负）、true / false / null；空白字符只有 空格 \t \n \r。
 *     - 字符串转义：反斜杠 + " \ / b f n r t，以及反斜杠 + u + 4 位十六进制（含代理对，两个拼成 emoji）。
 *     - 对象按插入顺序输出（LinkedHashMap）；序列化成紧凑无空格的一行；非 ASCII 直接输出，不要转成 unicode 转义。
 *     - 严格模式：尾逗号、缺逗号、缺引号、缺冒号、多余的尾巴一律抛 RuntimeException（JsonException）。
 *     - 嵌套 10 万层不能崩（不能靠递归，栈会爆）。
 *     - toJson(parse(x)) 的结果必须和期望字符串逐字符一致（字符串里的引号、反斜杠、控制字符要转义回去）。
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class JsonException extends RuntimeException {
        JsonException(String msg) {
            super(msg);
        }
    }

    static final String NULL_TEXT = "null";

    // ---------------------------------------------------------------- 2016 年写的递归解析（屎山本体）
    static class JsonOld {

        static String s;
        static int pos;

        static Object parse(String json) {
            s = json;
            pos = 0;
            skipWs();
            if (pos >= s.length()) {
                throw new JsonException("empty input");
            }
            Object v = parseValue();
            skipWs();
            if (pos != s.length()) {
                throw new JsonException("trailing garbage at " + pos);
            }
            return v;
        }

        static void skipWs() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        static Object parseValue() {
            skipWs();
            if (pos >= s.length()) {
                throw new JsonException("unexpected end");
            }
            char c = s.charAt(pos);
            if (c == '{') {
                return parseObject();
            }
            if (c == '[') {
                return parseArray();
            }
            if (c == '"') {
                return parseString();
            }
            if (c == 't') {
                expectWord("true");
                return Boolean.TRUE;
            }
            if (c == 'f') {
                expectWord("false");
                return Boolean.FALSE;
            }
            if (c == 'n') {
                expectWord(NULL_TEXT);
                return null;
            }
            if (c >= '0' && c <= '9') {
                return parseNumber();
            }
            throw new JsonException("unexpected char '" + c + "' at " + pos);
        }

        static void expectWord(String w) {
            if (!s.startsWith(w, pos)) {
                throw new JsonException("bad literal at " + pos);
            }
            pos += w.length();
        }

        static Map<String, Object> parseObject() {
            pos++; // {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            while (true) {
                skipWs();
                if (pos < s.length() && s.charAt(pos) == '}') {
                    // 2017 年为了兼容运营手写的配置，允许末尾多一个逗号，就一直留着了
                    pos++;
                    break;
                }
                if (pos >= s.length()) {
                    throw new JsonException("unexpected end in object");
                }
                Object key = parseString();
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != ':') {
                    throw new JsonException("missing ':' at " + pos);
                }
                pos++;
                Object v = parseValue();
                map.put(String.valueOf(key), v);
                skipWs();
                if (pos >= s.length()) {
                    throw new JsonException("unexpected end in object");
                }
                char c = s.charAt(pos++);
                if (c == '}') {
                    break;
                }
                if (c != ',') {
                    throw new JsonException("missing ',' at " + pos);
                }
            }
            return map;
        }

        static List<Object> parseArray() {
            pos++; // [
            List<Object> list = new ArrayList<Object>();
            while (true) {
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ']') {
                    pos++;
                    break;
                }
                if (pos >= s.length()) {
                    throw new JsonException("unexpected end in array");
                }
                list.add(parseValue());
                skipWs();
                if (pos >= s.length()) {
                    throw new JsonException("unexpected end in array");
                }
                char c = s.charAt(pos++);
                if (c == ']') {
                    break;
                }
                if (c != ',') {
                    throw new JsonException("missing ',' at " + pos);
                }
            }
            return list;
        }

        static String parseString() {
            if (s.charAt(pos) != '"') {
                throw new JsonException("missing quote at " + pos);
            }
            pos++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= s.length()) {
                    throw new JsonException("unterminated string");
                }
                char c = s.charAt(pos++);
                if (c == '"') {
                    break;
                }
                if (c == '\\') {
                    // 2016 年的写法：转义 = 把反斜杠后面的那个字符原样塞进去
                    if (pos >= s.length()) {
                        throw new JsonException("bad escape");
                    }
                    sb.append(s.charAt(pos++));
                    continue;
                }
                sb.append(c);
            }
            return sb.toString();
        }

        static Long parseNumber() {
            int start = pos;
            while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') {
                pos++;
            }
            if (start == pos) {
                throw new JsonException("bad number at " + pos);
            }
            return Long.valueOf(Long.parseLong(s.substring(start, pos)));
        }
    }

    // ---------------------------------------------------------------- 序列化（显式栈，和解析器一样不递归）
    static class JsonWriter {

        static class Tok {
            final String s;

            Tok(String s) {
                this.s = s;
            }
        }

        static String toJson(Object root) {
            StringBuilder sb = new StringBuilder();
            ArrayList<Object> st = new ArrayList<Object>();
            st.add(root);
            while (!st.isEmpty()) {
                Object cur = st.remove(st.size() - 1);
                if (cur instanceof Tok) {
                    sb.append(((Tok) cur).s);
                } else if (cur == null) {
                    sb.append(NULL_TEXT);
                } else if (cur instanceof String) {
                    writeString((String) cur, sb);
                } else if (cur instanceof Long || cur instanceof Integer) {
                    sb.append(cur.toString());
                } else if (cur instanceof Boolean) {
                    sb.append(cur.toString());
                } else if (cur instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) cur;
                    sb.append('{');
                    Object[] entries = m.entrySet().toArray();
                    st.add(new Tok("}"));
                    for (int i = entries.length - 1; i >= 0; i--) {
                        Map.Entry<?, ?> e = (Map.Entry<?, ?>) entries[i];
                        StringBuilder kb = new StringBuilder();
                        writeString(String.valueOf(e.getKey()), kb);
                        st.add(e.getValue());
                        st.add(new Tok(":"));
                        st.add(new Tok(kb.toString()));
                        if (i > 0) {
                            st.add(new Tok(","));
                        }
                    }
                } else if (cur instanceof List) {
                    List<?> l = (List<?>) cur;
                    sb.append('[');
                    st.add(new Tok("]"));
                    for (int i = l.size() - 1; i >= 0; i--) {
                        st.add(l.get(i));
                        if (i > 0) {
                            st.add(new Tok(","));
                        }
                    }
                } else {
                    throw new JsonException("unsupported type: " + cur.getClass());
                }
            }
            return sb.toString();
        }

        static void writeString(String str, StringBuilder sb) {
            sb.append('"');
            for (int i = 0; i < str.length(); i++) {
                char c = str.charAt(i);
                switch (c) {
                    case '"':
                        sb.append("\\\"");
                        break;
                    case '\\':
                        sb.append("\\\\");
                        break;
                    case '\b':
                        sb.append("\\b");
                        break;
                    case '\f':
                        sb.append("\\f");
                        break;
                    case '\n':
                        sb.append("\\n");
                        break;
                    case '\r':
                        sb.append("\\r");
                        break;
                    case '\t':
                        sb.append("\\t");
                        break;
                    default:
                        if (c < 0x20) {
                            String hex = Integer.toHexString(c);
                            sb.append("\\u");
                            for (int k = hex.length(); k < 4; k++) {
                                sb.append('0');
                            }
                            sb.append(hex);
                        } else {
                            sb.append(c);
                        }
                }
            }
            sb.append('"');
        }
    }

    // ---------------------------------------------------------------- 2023 迭代版解析器（显式栈，不怕深嵌套）
    static class JsonIter {

        static class Frame {
            Map<String, Object> map;
            List<Object> list;
            String key;
            int state; // 0 还没读到第一个元素/键；1 已读完一个元素；2 刚读完逗号

            Frame(Map<String, Object> map, List<Object> list) {
                this.map = map;
                this.list = list;
            }

            boolean isMap() {
                return map != null;
            }
        }

        static Object parse(String json) {
            if (json == null) {
                throw new JsonException("null input");
            }
            P p = new P(json);
            p.skipWs();
            if (p.pos >= p.n) {
                throw new JsonException("empty input");
            }
            Object root = p.run();
            p.skipWs();
            if (p.pos != p.n) {
                throw new JsonException("trailing garbage at " + p.pos);
            }
            return root;
        }

        static class P {
            final String s;
            final int n;
            int pos;

            P(String s) {
                this.s = s;
                this.n = s.length();
            }

            void skipWs() {
                while (pos < n) {
                    char c = s.charAt(pos);
                    if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                        pos++;
                    } else {
                        break;
                    }
                }
            }

            char peek() {
                if (pos >= n) {
                    throw new JsonException("unexpected end");
                }
                return s.charAt(pos);
            }

            Object run() {
                List<Frame> stack = new ArrayList<Frame>();
                Object val = null;
                boolean got = false;
                while (true) {
                    if (got) {
                        if (stack.isEmpty()) {
                            return val;
                        }
                        Frame f = stack.get(stack.size() - 1);
                        if (f.isMap()) {
                            f.map.put(f.key, val);
                        } else {
                            f.list.add(val);
                        }
                        f.key = null;
                        f.state = 1;
                        got = false;
                        continue;
                    }
                    skipWs();
                    if (stack.isEmpty()) {
                        char c = peek();
                        if (c == '{') {
                            pos++;
                            stack.add(new Frame(new LinkedHashMap<String, Object>(), null));
                            continue;
                        }
                        if (c == '[') {
                            pos++;
                            stack.add(new Frame(null, new ArrayList<Object>()));
                            continue;
                        }
                        val = scalar();
                        got = true;
                        continue;
                    }
                    Frame f = stack.get(stack.size() - 1);
                    char c = peek();
                    if (f.state == 1) {
                        if (c == ',') {
                            pos++;
                            f.state = 2;
                            continue;
                        }
                        if (f.isMap()) {
                            if (c == '}') {
                                pos++;
                                stack.remove(stack.size() - 1);
                                val = f.map;
                                got = true;
                                continue;
                            }
                        } else {
                            if (c == ']') {
                                pos++;
                                stack.remove(stack.size() - 1);
                                val = f.list;
                                got = true;
                                continue;
                            }
                        }
                        throw new JsonException("expected ',' or close at " + pos);
                    }
                    // state 0 / 2：期望键或元素（state=2 时不能直接遇到闭合括号，尾逗号非法）
                    if (f.isMap()) {
                        if (f.state == 0 && c == '}') {
                            pos++;
                            stack.remove(stack.size() - 1);
                            val = f.map;
                            got = true;
                            continue;
                        }
                        if (c != '"') {
                            throw new JsonException("expected key at " + pos);
                        }
                        f.key = parseString();
                        skipWs();
                        if (pos >= n || s.charAt(pos) != ':') {
                            throw new JsonException("expected ':' at " + pos);
                        }
                        pos++;
                        skipWs();
                        c = peek();
                        if (c == '{') {
                            pos++;
                            stack.add(new Frame(new LinkedHashMap<String, Object>(), null));
                            continue;
                        }
                        if (c == '[') {
                            pos++;
                            stack.add(new Frame(null, new ArrayList<Object>()));
                            continue;
                        }
                        val = scalar();
                        got = true;
                        continue;
                    } else {
                        if (f.state == 0 && c == ']') {
                            pos++;
                            stack.remove(stack.size() - 1);
                            val = f.list;
                            got = true;
                            continue;
                        }
                        if (c == '{') {
                            pos++;
                            stack.add(new Frame(new LinkedHashMap<String, Object>(), null));
                            continue;
                        }
                        if (c == '[') {
                            pos++;
                            stack.add(new Frame(null, new ArrayList<Object>()));
                            continue;
                        }
                        val = scalar();
                        got = true;
                        continue;
                    }
                }
            }

            Object scalar() {
                char c = peek();
                if (c == '"') {
                    return parseString();
                }
                if (c == 't') {
                    expectWord("true");
                    return Boolean.TRUE;
                }
                if (c == 'f') {
                    expectWord("false");
                    return Boolean.FALSE;
                }
                if (c == 'n') {
                    expectWord("null");
                    return null;
                }
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return parseNumber();
                }
                throw new JsonException("unexpected char '" + c + "' at " + pos);
            }

            void expectWord(String w) {
                if (!s.startsWith(w, pos)) {
                    throw new JsonException("bad literal at " + pos);
                }
                pos += w.length();
            }

            String parseString() {
                if (s.charAt(pos) != '"') {
                    throw new JsonException("missing quote at " + pos);
                }
                pos++;
                StringBuilder sb = new StringBuilder();
                while (true) {
                    if (pos >= n) {
                        throw new JsonException("unterminated string");
                    }
                    char c = s.charAt(pos++);
                    if (c == '"') {
                        return sb.toString();
                    }
                    if (c < 0x20) {
                        throw new JsonException("unescaped control char at " + pos);
                    }
                    if (c != '\\') {
                        sb.append(c);
                        continue;
                    }
                    if (pos >= n) {
                        throw new JsonException("bad escape");
                    }
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > n) {
                                throw new JsonException("bad unicode escape at " + pos);
                            }
                            int v = 0;
                            for (int k = 0; k < 4; k++) {
                                int d = Character.digit(s.charAt(pos + k), 16);
                                if (d < 0) {
                                    throw new JsonException("bad unicode escape at " + (pos + k));
                                }
                                v = (v << 4) | d;
                            }
                            pos += 4;
                            sb.append((char) v);
                            break;
                        default:
                            throw new JsonException("bad escape at " + pos);
                    }
                }
            }

            Long parseNumber() {
                int start = pos;
                if (pos < n && s.charAt(pos) == '-') {
                    pos++;
                }
                int z = pos;
                int digits = 0;
                while (pos < n && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') {
                    pos++;
                    digits++;
                }
                if (digits == 0) {
                    throw new JsonException("bad number at " + start);
                }
                if (digits > 1 && s.charAt(z) == '0') {
                    throw new JsonException("leading zero at " + start);
                }
                if (pos < n && (s.charAt(pos) == '.' || s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
                    throw new JsonException("only integers supported at " + pos);
                }
                try {
                    return Long.valueOf(Long.parseLong(s.substring(start, pos)));
                } catch (NumberFormatException ex) {
                    throw new JsonException("number out of range at " + start);
                }
            }
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class JsonLite {

        static Object parse(String json) {
            // 2023 统一走迭代版（显式栈），别再换回 JsonOld 的递归
            return JsonIter.parse(json);
        }

        static String toJson(Object v) {
            return JsonWriter.toJson(v);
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

    static String brief(String x) {
        if (x == null) {
            return "null";
        }
        if (x.length() <= 90) {
            return x;
        }
        return x.substring(0, 90) + "...(" + x.length() + ")";
    }

    static void caseOk(int no, String name, String input, String expected) {
        try {
            String got = JsonLite.toJson(JsonLite.parse(input));
            check(no, name, expected.equals(got), brief(expected), brief(got));
        } catch (Throwable t) {
            failed++;
            System.out.println("CASE " + no + " FAIL");
            System.out.println("[FAIL] Case " + no + " - " + name + " expected=" + brief(expected) + " threw=" + t.getClass().getSimpleName());
        }
    }

    static void caseBad(int no, String name, String[] inputs) {
        for (int i = 0; i < inputs.length; i++) {
            try {
                Object v = JsonLite.parse(inputs[i]);
                failed++;
                System.out.println("CASE " + no + " FAIL");
                System.out.println("[FAIL] Case " + no + " - " + name + " expected=throw actual=accepted:" + JsonLite.toJson(v));
                return;
            } catch (RuntimeException expected) {
                // ok, keep checking
            } catch (Throwable t) {
                failed++;
                System.out.println("CASE " + no + " FAIL");
                System.out.println("[FAIL] Case " + no + " - " + name + " expected=JsonException actual=" + t.getClass().getSimpleName());
                return;
            }
        }
        passed++;
        System.out.println("CASE " + no + " PASS");
    }

    static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(s);
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        caseOk(1, "simple", "{\"a\":1,\"b\":[2,3]}", "{\"a\":1,\"b\":[2,3]}");
        caseOk(2, "spaces negative bool null", " { \"a\" : -12 , \"b\" : true , \"c\" : null } ", "{\"a\":-12,\"b\":true,\"c\":null}");
        caseOk(3, "unicode escapes", "\"\\u4e2d\\u6587\"", "\"中文\"");
        caseOk(4, "surrogate emoji", "\"\\ud83d\\ude00\"", "\"😀\"");
        caseOk(5, "escape round trip", "\"a\\nb\\t\\\"q\\\"\\\\\"", "\"a\\nb\\t\\\"q\\\"\\\\\"");
        caseOk(6, "empty containers", "{\"a\":{},\"b\":[],\"c\":[[]]}", "{\"a\":{},\"b\":[],\"c\":[[]]}");
        caseOk(7, "raw chinese", "{\"name\":\"张三\",\"tags\":[\"红\",\"蓝\"]}", "{\"name\":\"张三\",\"tags\":[\"红\",\"蓝\"]}");
        caseOk(8, "deep array 50000", repeat("[", 50000) + "1" + repeat("]", 50000), repeat("[", 50000) + "1" + repeat("]", 50000));
        caseOk(9, "deep object 30000", repeat("{\"a\":", 30000) + "1" + repeat("}", 30000), repeat("{\"a\":", 30000) + "1" + repeat("}", 30000));
        caseOk(10, "big integers", "[0,-1,9223372036854775807]", "[0,-1,9223372036854775807]");
        caseOk(11, "mixed nested", "{\"a\":[{\"b\":[1,{\"c\":null}]},{\"d\":false}]}", "{\"a\":[{\"b\":[1,{\"c\":null}]},{\"d\":false}]}");
        caseOk(12, "unicode key", "{\"\\u59d3\\u540d\":\"\\u5f20\\u4e09\"}", "{\"姓名\":\"张三\"}");

        caseBad(13, "trailing commas", new String[]{"{\"a\":1,}", "[1,2,]", "{\"a\":1,\"b\":2,}"});
        caseBad(14, "malformed", new String[]{"{\"a\" 1}", "[1 2]", "\"abc", "{\"a\":1} x", "01", "{\"a\":}"});

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
