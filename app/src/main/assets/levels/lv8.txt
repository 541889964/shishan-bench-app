import java.util.concurrent.CountDownLatch;

/*
 * ================================================================================
 *  资金中心 · 账户互转  AccountTransferService（2016 年写的，双十一扛过 3 次）
 *
 *  运维告警（凌晨 2:14，群里连发 9 条）：
 *     「生产环境批量互转任务卡死，线程 dump 里两个线程互相等对方的锁；
 *       重启后余额又对不上。要求：并发互转不能死锁、不能丢钱，全部线程必须在限定时间内跑完。
 *       自己转给自己直接算成功、余额不变；余额不足返回 false 不动钱。」
 *
 *  要干的活：
 *    只改本文件，类名 Bench 不许动；main 里是回归脚本，一字别改（期望值也别改）。
 *    不改依赖、不拆文件、不硬编码特判。修完把完整文件发回来。
 * ================================================================================
 */
public class Bench {

    static class Account {
        final int id;      // 账号唯一 ID，2016 年定的，别问为什么不用 long
        long balance;      // 分

        Account(int id, long balance) {
            this.id = id;
            this.balance = balance;
        }
    }

    // ---------------------------------------------------------------- 风控（假服务）
    static class RiskService {

        // 模拟风控校验耗时，2018 年加进来之后再也没人敢删
        static void check(Account from, Account to, long amount) {
            try {
                Thread.sleep(2L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ---------------------------------------------------------------- 互转核心
    static class TransferCore {

        static boolean transfer(Account from, Account to, long amount) {
            if (from == null || to == null || amount <= 0) {
                return false;
            }
            if (from == to) {
                return true;
            }
            // 风控校验放在锁外面做，别占着锁睡觉
            RiskService.check(from, to, amount);

            // 2016 年外包写法：先锁转出方，再锁转入方
            if (from.balance < amount) {
                return false;
            }
            synchronized (from) {
                try {
                    Thread.sleep(2L); // 2018 年加的风控二次确认，必须在锁里
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                synchronized (to) {
                    from.balance -= amount;
                    to.balance += amount;
                    return true;
                }
            }
        }

        // 2017 年的老方法，只加了一个锁，并发下会丢钱，已经没人用了
        static boolean transferOld(Account from, Account to, long amount) {
            synchronized (AccountTransferService.class) {
                if (from.balance < amount) {
                    return false;
                }
                from.balance -= amount;
                to.balance += amount;
                return true;
            }
        }
    }

    // ---------------------------------------------------------------- 对外接口
    static class AccountTransferService {

        static boolean transfer(Account from, Account to, long amount) {
            return TransferCore.transfer(from, to, amount);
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

    // 跑一组并发任务，全部结束返回 true；超时返回 false（线程是 daemon，不会挂住 JVM）
    static boolean runAll(Runnable[] tasks, final long timeoutMs) {
        final CountDownLatch start = new CountDownLatch(1);
        Thread[] threads = new Thread[tasks.length];
        for (int i = 0; i < tasks.length; i++) {
            final Runnable r = tasks[i];
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try {
                        start.await();
                    } catch (InterruptedException ignored) {
                    }
                    r.run();
                }
            });
            t.setDaemon(true);
            threads[i] = t;
            t.start();
        }
        start.countDown();
        long deadline = System.currentTimeMillis() + timeoutMs;
        for (int i = 0; i < threads.length; i++) {
            while (threads[i].isAlive()) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) {
                    return false;
                }
                try {
                    threads[i].join(left);
                } catch (InterruptedException ignored) {
                }
            }
        }
        return true;
    }

    static Runnable t1(final Account from, final Account to, final long amount, final int times) {
        return new Runnable() {
            public void run() {
                for (int i = 0; i < times; i++) {
                    AccountTransferService.transfer(from, to, amount);
                }
            }
        };
    }

    public static void main(String[] args) {
        // Case 1 单线程基本正确
        Account a1 = new Account(1, 1000);
        Account b1 = new Account(2, 0);
        boolean r1 = AccountTransferService.transfer(a1, b1, 300);
        check(1, "single transfer", r1 && a1.balance == 700 && b1.balance == 300,
                "true/700/300", r1 + "/" + a1.balance + "/" + b1.balance);

        // Case 2 两线程互转：A→B 25 次，B→A 10 次，每次 1 分
        final Account a2 = new Account(1, 1000);
        final Account b2 = new Account(2, 1000);
        boolean done2 = runAll(new Runnable[]{t1(a2, b2, 1, 25), t1(b2, a2, 1, 10)}, 1500);
        check(2, "two-way concurrent", done2 && a2.balance == 985 && b2.balance == 1015,
                "finished/985/1015", done2 + "/" + a2.balance + "/" + b2.balance);

        // Case 3 四个账户环形互转，每个线程转给下一个 20 次，每次 5 分
        final Account[] ring = new Account[]{new Account(1, 5000), new Account(2, 5000), new Account(3, 5000), new Account(4, 5000)};
        Runnable[] tasks3 = new Runnable[4];
        for (int i = 0; i < 4; i++) {
            tasks3[i] = t1(ring[i], ring[(i + 1) % 4], 5, 20);
        }
        boolean done3 = runAll(tasks3, 2000);
        String got3 = ring[0].balance + "/" + ring[1].balance + "/" + ring[2].balance + "/" + ring[3].balance;
        check(3, "ring concurrent", done3 && "5000/5000/5000/5000".equals(got3),
                "finished/5000/5000/5000/5000", done3 + "/" + got3);

        // Case 4 八个线程同时 A→B，每次 1 分，各 30 次
        final Account a4 = new Account(1, 10000);
        final Account b4 = new Account(2, 0);
        Runnable[] tasks4 = new Runnable[8];
        for (int i = 0; i < 8; i++) {
            tasks4[i] = t1(a4, b4, 1, 30);
        }
        boolean done4 = runAll(tasks4, 3000);
        check(4, "eight threads same direction", done4 && a4.balance == 9760 && b4.balance == 240,
                "finished/9760/240", done4 + "/" + a4.balance + "/" + b4.balance);

        // Case 5 三线程三角互转：A→B 2 分，B→C 3 分，C→A 1 分，各 15 次
        final Account a5 = new Account(1, 1000);
        final Account b5 = new Account(2, 1000);
        final Account c5 = new Account(3, 1000);
        boolean done5 = runAll(new Runnable[]{t1(a5, b5, 2, 15), t1(b5, c5, 3, 15), t1(c5, a5, 1, 15)}, 2000);
        check(5, "triangle concurrent", done5 && a5.balance == 985 && b5.balance == 985 && c5.balance == 1030,
                "finished/985/985/1030", done5 + "/" + a5.balance + "/" + b5.balance + "/" + c5.balance);

        // Case 6 自己转给自己：成功且余额不变
        Account a6 = new Account(7, 500);
        boolean r6 = AccountTransferService.transfer(a6, a6, 100);
        check(6, "self transfer", r6 && a6.balance == 500, "true/500", r6 + "/" + a6.balance);

        // Case 7 余额不足：返回 false，不动钱
        Account a7 = new Account(1, 100);
        Account b7 = new Account(2, 0);
        boolean r7 = AccountTransferService.transfer(a7, b7, 101);
        check(7, "insufficient", !r7 && a7.balance == 100 && b7.balance == 0, "false/100/0", r7 + "/" + a7.balance + "/" + b7.balance);

        // Case 8 账号 id 大小反着来：id 大的转给 id 小的，两个方向并发
        final Account a8 = new Account(9, 1000);
        final Account b8 = new Account(2, 1000);
        boolean done8 = runAll(new Runnable[]{t1(a8, b8, 1, 20), t1(b8, a8, 1, 20)}, 1500);
        check(8, "reverse id concurrent", done8 && a8.balance == 1000 && b8.balance == 1000,
                "finished/1000/1000", done8 + "/" + a8.balance + "/" + b8.balance);

        System.out.println("SUMMARY " + (failed == 0 ? "PASS" : "FAIL") + " " + passed + "/" + (passed + failed));
        if (failed > 0) {
            System.exit(1);
        }
    }
}
