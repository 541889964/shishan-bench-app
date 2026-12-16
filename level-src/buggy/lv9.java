import java.util.ArrayList;
import java.util.List;

/*
 * ================================================================================
 *  规则中心 · 表达式求值  ExprService（2015 年「计算器」项目原样搬过来的）
 *
 *  风控那边发来的事故单：
 *     「配置的规则表达式一长就 StackOverflowError，整个规则引擎挂了；
 *       还有，10-3-2 居然算成 9、100/5/2 算成 50，财务的规则全错。
 *       支持：整数加减乘除取余、括号、一元正负号、空格。除法就是 Java 的整数除法。
 *       要求：几十万层括号也不能崩。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    // ---------------------------------------------------------------- 2015 年抄教科书的递归下降
    // 已经没人直接 new 它了，但 ExprService 里还在兜底调用
    static class ExprEvalOld {

        static String src;
        static int pos;

        static long eval(String expr) {
            src = expr;
            pos = 0;
            long v = parseExpr();
            skipSpace();
            if (pos != src.length()) {
                throw new IllegalArgumentException("unexpected char at " + pos);
            }
            return v;
        }

        static void skipSpace() {
            while (pos < src.length() && src.charAt(pos) == ' ') {
                pos++;
            }
        }

        static long parseExpr() {
            long left = parseTerm();
            skipSpace();
            if (pos < src.length() && src.charAt(pos) == '+') {
                pos++;
                return left + parseExpr();
            }
            if (pos < src.length() && src.charAt(pos) == '-') {
                pos++;
                return left - parseExpr();
            }
            return left;
        }

        static long parseTerm() {
            long left = parseFactor();
            skipSpace();
            if (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == '*') {
                    pos++;
                    return left * parseTerm();
                }
                if (c == '/') {
                    pos++;
                    return left / parseTerm();
                }
                if (c == '%') {
                    pos++;
                    return left % parseTerm();
                }
            }
            return left;
        }

        static long parseFactor() {
            skipSpace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("unexpected end");
            }
            char c = src.charAt(pos);
            if (c == '(') {
                pos++;
                long v = parseExpr();
                skipSpace();
                if (pos >= src.length() || src.charAt(pos) != ')') {
                    throw new IllegalArgumentException("missing ) at " + pos);
                }
                pos++;
                return v;
            }
            if (c == '-') {
                pos++;
                return -parseFactor();
            }
            if (c == '+') {
                pos++;
                return parseFactor();
            }
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("bad char " + c + " at " + pos);
            }
            long num = 0;
            while (pos < src.length() && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                num = num * 10 + (src.charAt(pos) - '0');
                pos++;
            }
            return num;
        }
    }

    // ---------------------------------------------------------------- 2022 年重写的迭代版（双栈）
    static class ExprEvalNew {

        static long eval(String expr) {
            if (expr == null) {
                throw new IllegalArgumentException("expr is null");
            }
            List<Character> ops = new ArrayList<Character>();
            List<Long> vals = new ArrayList<Long>();
            int i = 0;
            int n = expr.length();
            boolean expectOperand = true;
            while (i < n) {
                char c = expr.charAt(i);
                if (c == ' ') {
                    i++;
                    continue;
                }
                if (c >= '0' && c <= '9') {
                    long num = 0;
                    while (i < n && expr.charAt(i) >= '0' && expr.charAt(i) <= '9') {
                        num = num * 10 + (expr.charAt(i) - '0');
                        i++;
                    }
                    vals.add(Long.valueOf(num));
                    expectOperand = false;
                    continue;
                }
                if (expectOperand) {
                    if (c == '(') {
                        ops.add(Character.valueOf('('));
                        i++;
                        continue;
                    }
                    if (c == '-') {
                        ops.add(Character.valueOf('n')); // 一元负号
                        i++;
                        continue;
                    }
                    if (c == '+') {
                        i++;
                        continue;
                    }
                    throw new IllegalArgumentException("bad char " + c + " at " + i);
                }
                if (c == ')') {
                    while (!ops.isEmpty() && ops.get(ops.size() - 1).charValue() != '(') {
                        applyTop(ops, vals);
                    }
                    if (ops.isEmpty()) {
                        throw new IllegalArgumentException("unmatched ) at " + i);
                    }
                    ops.remove(ops.size() - 1);
                    i++;
                    continue;
                }
                if (c == '+' || c == '-' || c == '*' || c == '/' || c == '%') {
                    while (!ops.isEmpty() && prec(ops.get(ops.size() - 1).charValue()) >= prec(c)) {
                        applyTop(ops, vals);
                    }
                    ops.add(Character.valueOf(c));
                    i++;
                    expectOperand = true;
                    continue;
                }
                throw new IllegalArgumentException("bad char " + c + " at " + i);
            }
            while (!ops.isEmpty()) {
                if (ops.get(ops.size() - 1).charValue() == '(') {
                    throw new IllegalArgumentException("missing )");
                }
                applyTop(ops, vals);
            }
            if (vals.size() != 1) {
                throw new IllegalArgumentException("bad expr");
            }
            return vals.get(0).longValue();
        }

        static int prec(char op) {
            if (op == 'n') {
                return 3;
            }
            if (op == '*' || op == '/' || op == '%') {
                return 2;
            }
            if (op == '+' || op == '-') {
                return 1;
            }
            return 0;
        }

        static void applyTop(List<Character> ops, List<Long> vals) {
            char op = ops.remove(ops.size() - 1).charValue();
            if (op == 'n') {
                long a = vals.remove(vals.size() - 1).longValue();
                vals.add(Long.valueOf(-a));
                return;
            }
            long b = vals.remove(vals.size() - 1).longValue();
            long a = vals.remove(vals.size() - 1).longValue();
            long r;
            switch (op) {
                case '+':
                    r = a + b;
                    break;
                case '-':
                    r = a - b;
                    break;
                case '*':
                    r = a * b;
                    break;
                case '/':
                    r = a / b;
                    break;
                case '%':
                    r = a % b;
                    break;
                default:
                    throw new IllegalArgumentException("bad op " + op);
            }
            vals.add(Long.valueOf(r));
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class ExprService {

        static long calc(String expr) {
            // 2022 年灰度切了新引擎，配置开关找不到了，就一直走老引擎
            return ExprEvalOld.eval(expr);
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

    static void caseExpr(int no, String name, String expr, long expected) {
        try {
            long got = ExprService.calc(expr);
            check(no, name, got == expected, String.valueOf(expected), String.valueOf(got));
        } catch (Throwable t) {
            failed++;
            System.out.println("CASE " + no + " FAIL");
            System.out.println("[FAIL] Case " + no + " - " + name + " expected=" + expected + " threw=" + t.getClass().getSimpleName());
        }
    }

    static String deep(int layers, String core) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < layers; i++) {
            sb.append('(');
        }
        sb.append(core);
        for (int i = 0; i < layers; i++) {
            sb.append(')');
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        caseExpr(1, "precedence", "1+2*3", 7);
        caseExpr(2, "paren", "(1+2)*3", 9);
        caseExpr(3, "left assoc minus", "10-3-2", 5);
        caseExpr(4, "left assoc div", "100/5/2", 10);
        caseExpr(5, "mod mul", "17%5*2", 4);
        caseExpr(6, "nested", "2*(3+4*(5-1))-6/2", 35);
        caseExpr(7, "unary minus", "-3+5", 2);
        caseExpr(8, "unary paren", "-(2+3)*2", -10);
        caseExpr(9, "spaces", "1 + 2 * ( 3 + 4 )", 15);
        caseExpr(10, "deep 50000", deep(50000, "1+1"), 2);
        caseExpr(11, "deep 30000 expr", deep(30000, "(7-2)*3+1"), 16);
        caseExpr(12, "big mul", "1000000000*1000", 1000000000000L);

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
