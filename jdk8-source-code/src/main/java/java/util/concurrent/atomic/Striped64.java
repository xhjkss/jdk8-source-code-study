/*
 * ORACLE PROPRIETARY/CONFIDENTIAL. Use is subject to license terms.
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 *
 */

/*
 *
 *
 *
 *
 *
 * Written by Doug Lea with assistance from members of JCP JSR-166
 * Expert Group and released to the public domain, as explained at
 * http://creativecommons.org/publicdomain/zero/1.0/
 */

package java.util.concurrent.atomic;
import java.util.function.LongBinaryOperator;
import java.util.function.DoubleBinaryOperator;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 一个包级私有类，用于保存支持64位值动态分段的类的通用表示和机制。
 * 该类继承自Number，因此具体子类必须公开继承Number类。
 */
@SuppressWarnings("serial")
abstract class Striped64 extends Number {
    /*
     * 该类维护一个延迟初始化的原子更新变量表，外加一个额外的"base"字段。
     * 表的大小是2的幂。索引使用掩码处理的线程特定哈希码。
     * 此类中几乎所有的声明都是包级私有的，由子类直接访问。
     *
     * 表项是Cell类的实例；它是AtomicLong的一个变体，通过@sun.misc.Contended注解进行填充以减少缓存争用。
     * 对于大多数Atomic对象来说，填充是过度的，因为它们通常在内存中不规则分散，因此彼此之间干扰不多。
     * 但数组中的Atomic对象往往彼此相邻，因此如果没有这种预防措施，它们通常会共享缓存行（这会极大地影响性能）。
     *
     * 部分原因是Cell相对较大，我们避免在不需要时创建它们。
     * 当没有争用时，所有更新都在base字段上进行。
     * 一旦首次发生争用（对base更新的CAS失败），表就会初始化为大小2。
     * 随着进一步的争用，表大小会翻倍，直到达到大于或等于CPU数量的最接近的2的幂。
     * 表槽位在需要之前保持空（null）。
     *
     * 单个自旋锁（"cellsBusy"）用于初始化和调整表的大小，以及用新的Cell填充槽位。
     * 不需要阻塞锁；当锁不可用时，线程尝试其他槽位（或base）。
     * 在这些重试过程中，会增加争用并减少局部性，但这仍然比其他替代方案更好。
     *
     * 通过ThreadLocalRandom维护的Thread probe字段用作线程特定的哈希码。
     * 我们让它们保持未初始化状态为零（如果它们以这种方式进来），直到它们在槽位0处发生争用。
     * 然后将它们初始化为通常不会与其他线程冲突的值。争用和/或表冲突通过执行更新操作时的CAS失败来指示。
     * 发生冲突后，如果表大小小于容量，则将其大小翻倍，除非其他线程持有锁。
     * 如果哈希的槽位为空，且锁可用，则创建新的Cell。否则，如果槽位存在，则尝试CAS。
     * 重试通过"双重哈希"进行，使用二级哈希（Marsaglia XorShift）尝试找到一个空闲槽位。
     *
     * 表大小有上限，因为当线程数多于CPU数时，假设每个线程都绑定到一个CPU，将存在一个完美的哈希函数，将线程映射到槽位，从而消除冲突。
     * 当我们达到容量时，我们通过随机改变冲突线程的哈希码来搜索这种映射。
     * 由于搜索是随机的，且冲突仅通过CAS失败才能知晓，收敛可能会很慢，且因为线程通常不会永远绑定到CPU，可能根本不会发生。
     * 然而，尽管有这些限制，在这些情况下观察到的争用率通常很低。
     *
     * 当曾经哈希到Cell的线程终止时，或者在表大小翻倍导致没有线程在扩展掩码下哈希到它的情况下，Cell可能会变得未使用。
     * 我们不尝试检测或移除这些单元，基于以下假设：
     * 对于长时间运行的实例，观察到的争用水平将会重现，所以这些单元最终会再次需要；
     * 而对于短暂存活的实例，这无关紧要。
     */

    /**
     * AtomicLong 的填充变体仅支持原始访问和 CAS。
     *
     * JVM 内部函数注释：如果提供了 CAS，则可以在此处使用仅发布形式的 CAS。
     */
    @sun.misc.Contended // TODO:@sun.misc.Contended 是 Java 8 新增的一个注解，对某字段加上该注解则表示该字段会单独占用一个缓存行（Cache Line），用于防止该对象数据被多个 CPU 核心伪共享，即防止被多个线程伪共享。这里的缓存行是指 CPU 缓存（L1、L2、L3）的存储单元，常见的缓存行大小为 64 字节。
    static final class Cell {
        volatile long value;
        Cell(long x) { value = x; }
        final boolean cas(long cmp, long val) {
            return UNSAFE.compareAndSwapLong(this, valueOffset, cmp, val);
        }

        // Unsafe mechanics
        private static final sun.misc.Unsafe UNSAFE;
        private static final long valueOffset;
        static {
            try {
                UNSAFE = sun.misc.Unsafe.getUnsafe();
                Class<?> ak = Cell.class;
                valueOffset = UNSAFE.objectFieldOffset
                    (ak.getDeclaredField("value"));
            } catch (Exception e) {
                throw new Error(e);
            }
        }
    }

    /** 要根据表大小设置限制的 CPU 数量 */
    static final int NCPU = Runtime.getRuntime().availableProcessors();

    /**
     * 累加单元数组。当非 null 时，size 是 2 的幂
     * table 中的每个 Cell 都是一个独立的计数器，懒惰初始化
     */
    transient volatile Cell[] cells;

    /**
     * Base 值，主要在没有争用时使用，但也作为 table 初始化争用期间的后备，通过 CAS 更新。
     * 基础值, 如果没有竞争, 则用 cas 累加这个域
     */
    transient volatile long base;

    /**
     * 调整 table 大小或创建 Cell 时使用的自旋锁 Spinlock（通过 CAS 锁定）。
     * 在 cells 创建或扩容时, 置为 1, 表示加锁
     */
    transient volatile int cellsBusy;

    /**
     * 包级私有的默认构造函数
     */
    Striped64() {
    }

    /**
     * 对 base 字段进行 CAS 运算
     */
    final boolean casBase(long cmp, long val) {
        return UNSAFE.compareAndSwapLong(this, BASE, cmp, val);
    }

    /**
     * 将 cellsBusy 字段从 0 到 1 进行 CAS 以获取锁。
     */
    final boolean casCellsBusy() {
        return UNSAFE.compareAndSwapInt(this, CELLSBUSY, 0, 1);
    }

    /**
     * 返回当前线程的探测值。
     * 由于打包限制，此代码从 ThreadLocalRandom 类中复制而来。
     */
    static final int getProbe() {
        return UNSAFE.getInt(Thread.currentThread(), PROBE);
    }

    /**
     * 伪随机地推进并记录给定线程的探针值。
     * 由于包限制，该方法从 ThreadLocalRandom 类中复制而来。
     */
    static final int advanceProbe(int probe) {
        probe ^= probe << 13;   // xorshift
        probe ^= probe >>> 17;
        probe ^= probe << 5;
        UNSAFE.putInt(Thread.currentThread(), PROBE, probe);
        return probe;
    }

    /**
     * 处理涉及初始化、扩容、新建 Cell 和/或竞争的更新情况。详见上文解释。
     * 该方法存在乐观重试代码常见的非模块化问题，依赖于重新检查的一组读取操作
     *
     * @param x 累加的值
     * @param fn 更新函数，为 null 时表示加法（此约定避免在 LongAdder 中需要额外的字段或函数）。
     * @param wasUncontended 之前的 CAS 操作是否成功，false 表示发生了冲突
     */
    final void longAccumulate(long x, LongBinaryOperator fn,
                              boolean wasUncontended) {
        int h;
        /**
         * 进入 if 语句块的条件: (h = getProbe()) == 0，表示当前线程还没有对应的 cell，需要随机生成一个 h 值用来将当前线程绑定到 cell。TODO: h 值是一个随机数，猜测是 hash 的缩写。
         */
        if ((h = getProbe()) == 0) {
            ThreadLocalRandom.current(); // 强制初始化 ThreadLocalRandom
            h = getProbe();
            wasUncontended = true; // wasUncontended 默认值为 true，表示在其对应的 cell 中没有竞争
        }
        boolean collide = false; // 如果上一次尝试的槽位非空，则为 true，说明线程间存在都想操作同一槽位的现象，发生了碰撞，也代表了扩容意向。
        for (;;) {
            /**
             * 变量说明：
             * as: 累加单元数组 cells 数组的快照
             *  a: 当前线程对应的 Cell 对象
             *  n: cells 数组的长度
             *  v: 当前线程对应的 Cell 对象的 value 字段的快照
             */
            Cell[] as; Cell a; int n; long v;
            // 进入 if 的条件：(as = cells) != null && (n = as.length) > 0，表示 cells 数组已经被初始化
            if ((as = cells) != null && (n = as.length) > 0) {
                /**
                 * 进入 if 的条件：(a = as[(n - 1) & h]) == null，表示当前线程对应的 Cell 对象未被创建，需要创建新的 Cell 对象
                 *
                 * TODO:1.这是一个关键分支，表示当前线程需要创建新的 Cell 对象，进行累加操作，如果成功则跳出循环，否则继续循环
                 */
                if ((a = as[(n - 1) & h]) == null) {
                    if (cellsBusy == 0) {       // 尝试附加新的 Cell
                        Cell r = new Cell(x);   // 乐观创建 Cell 对象
                        // 进入 if 的条件：cellsBusy == 0 && casCellsBusy()，表示当前线程可以获取锁。TODO:这采用了犹豫模式对应的双检锁方法进行锁的获取，主要用于获取锁对象 cellsBusy
                        if (cellsBusy == 0 && casCellsBusy()) {
                            boolean created = false;
                            try {               // 在持有锁的情况下重新检查
                                /**
                                 * 变量说明：
                                 * rs: cells 数组的快照
                                 *  m: cells 数组的长度
                                 *  j: 当前线程对应的 Cell 对象在 cells 数组中的下标
                                 */
                                Cell[] rs; int m, j;
                                /**
                                 * 进入 if 的条件：
                                 * rs = cells != null && (m = rs.length) > 0 表示 cells 数组已经被初始化
                                 * rs[j = (m - 1) & h] == null 表示当前线程对应的 Cell 对象在 cells 数组中不存在，说明可以直接使用此前乐观创建的 Cell 对象，并将其放入 cells 数组中
                                 */
                                if ((rs = cells) != null &&
                                    (m = rs.length) > 0 &&
                                    rs[j = (m - 1) & h] == null) {
                                    rs[j] = r;// 将当前线程对应的 Cell 对象放入 cells 数组中，进入下一分支
                                    created = true;
                                }
                            } finally {
                                // 释放锁
                                cellsBusy = 0;
                            }
                            if (created)
                                break;
                            continue;           // TODO:当前线程计算的cells对应槽位已非空，说明有其他线程在此槽位创建了cell，则当前线程需要返回循环入口for (;;)进入该分支继续重试，
                        }
                    }
                    // 如果 cellsBusy == 0 && casCellsBusy() 失败，则说明当前线程无法获取锁，说明有其他线程正在创建 Cell 对象，需要将 collide 置为 false，表示当前线程可以继续尝试创建 Cell 对象，
                    collide = false;
                }
                /**
                 * 前提条件：(a = as[(n - 1) & h]) != null，表示当前线程对应的 Cell 对象已经被创建
                 * 进入 if 的条件：!wasUncontended，表示之前的 CAS 操作已经失败，之前的 CAS 操作是在 add(long x) 方法中进行的，说明有多个线程在竞争同一个 Cell 对象
                 *               需要将 wasUncontended 置为 true，改变当前线程对应的 Cell 来重试 cas，重新寻找当前线程对应的 Cell 对象的位置后续代码在h = advanceProbe(h);
                 *               wasUncontended 重新赋值为 true，表示当前线程期望重新寻找的 Cell 对象时不会发生竞争
                 *
                 * TODO:2.这是一个关键分支，表示当前线程需要改变当前线程对应的 Cell 来重试 cas 操作
                 */
                else if (!wasUncontended)
                    wasUncontended = true;      // 需要将 wasUncontended 置为 true，改变当前线程对应的 Cell 来重试 cas，首先该分支最后会执行h = advanceProbe(h)然后可能进入上一分支，或进入下一分支进行操作
                /**
                 * 前提条件：
                 *  1.(a = as[(n - 1) & h]) != null，表示当前线程对应的 Cell 对象已经被创建
                 *  2.wasUncontended = true，表示当前线程对应的 Cell 对象已经被创建
                 * 进入 if 的条件：a.cas(v = a.value, ((fn == null) ? v + x : fn.applyAsLong(v, x)))，表示当前线程对应的 Cell 对象的 value 字段竞争成功，直接跳出循环
                 *
                 * TODO:3.这是一个关键分支，表示当前线程对应的 Cell 对象的 value 字段竞争成功，直接跳出循环。
                 *        本方法中的 CAS 重试操作实际就发生在此分支中。
                 */
                else if (a.cas(v = a.value, ((fn == null) ? v + x :
                                             fn.applyAsLong(v, x))))
                    break;
                /**
                 * 前提条件：
                 * 1.(a = as[(n - 1) & h]) != null，表示当前线程对应的 Cell 对象已经被创建
                 * 2.wasUncontended = true，表示当前线程对应的 Cell 对象已经被创建
                 * 3.a.cas(v = a.value, ((fn == null) ? v + x : fn.applyAsLong(v, x))))失败，说明当前线程对应的 Cell 对象的 value 字段竞争失败
                 * 进入 if 的两个条件：
                 *  1. n >= NCPU 表示 cells 数组的长度大于等于 NCPU，说明 cells 数组已经达到最大值，置 collide = false，期望进入 else if (!collide)分支，而不是进入 else if (cellsBusy == 0 && casCellsBusy())分支，防止扩容
                 *  2. cells != as，表示当前线程的 cells 快照已经过期，说明 cells 进行过一次扩容，需要将 collide 置为 false，期望进入 else if (!collide)分支，而不是进入 else if (cellsBusy == 0 && casCellsBusy())分支，防止扩容
                 *
                 *  TODO:4.这是一个关键分支，表示当前线程对应的 Cell 对象的 value 字段竞争失败，需要将 collide 置为 false，防止再次扩容，这样就会使当前线程再次重试 CAS 操作
                 */
                else if (n >= NCPU || cells != as)
                    collide = false;            // 已达最大容量或 cells 快照已过期
                /**
                 * 前提条件：
                 * 1.(a = as[(n - 1) & h]) != null，表示当前线程对应的 Cell 对象已经被创建
                 * 2.wasUncontended = true，表示当前线程对应的 Cell 对象已经被创建
                 * 3.a.cas(v = a.value, ((fn == null) ? v + x : fn.applyAsLong(v, x))))失败，说明当前线程对应的 Cell 对象的 value 字段竞争失败
                 * 4.未执行上一分支
                 *
                 * 进入 if 的条件：!collide，说明 CAS 重试失败，需要进行扩容
                 *
                 * TODO:5.这是一个关键分支，表示当前线程需要将 collide 置为 true，需要进行扩容操作
                 */
                else if (!collide)
                    collide = true;
                /**
                 * 前提条件：
                 * 1.(a = as[(n - 1) & h]) != null，表示当前线程对应的 Cell 对象已经被创建
                 * 2.wasUncontended = true，表示当前线程对应的 Cell 对象已经被创建
                 * 3.a.cas(v = a.value, ((fn == null) ? v + x : fn.applyAsLong(v, x))))失败，说明当前线程对应的 Cell 对象的 value 字段竞争失败
                 * 4.未执行前两个分支
                 * 5.collide = true，说明 CAS 重试失败，需要进行扩容
                 *
                 * 进入 if 的条件：cellsBusy == 0 && casCellsBusy()，表示当前线程可以获取锁
                 */
                else if (cellsBusy == 0 && casCellsBusy()) {
                    try {
                        /**
                         * TODO:
                         *  全局细节:
                         *      某个线程在扩容cells时会对cells加锁，而不会对其中的Cell对象加锁，而且扩容时会复用原来的Cell对象
                         *      在扩容时，可能会有其他线程也在使用原来的Cell对象进行CAS操作
                         *      在这种复用Cell对象的情况下，其他线程的CAS操作完全复合操作逻辑，没有任何问题
                         *      这种在各个线程中使用快照的方式来进行操作的方法，感觉很牛
                         */
                        // TODO:判断当前线程的 cells 快照是否过期，如果过期了，说明其他线程已经扩容了 cells 数组，当前线程就不需要再次扩容了
                        if (cells == as) {
                            Cell[] rs = new Cell[n << 1];
                            for (int i = 0; i < n; ++i)
                                rs[i] = as[i];
                            cells = rs;
                        }
                    } finally {
                        cellsBusy = 0;
                    }
                    collide = false;// 重新置 collide = false，表示当前线程不用再进行扩容操作
                    continue;                   // 使用扩容后的表重试
                }
                // TODO:在上述代码分支中，如果线程没有对应cell对象，就不会执行到这里，如果线程有对应cell对象，就会执行到这里，重新改变当前线程对应的 Cell 来重试 cas 操作
                h = advanceProbe(h);
            }
            // TODO:初始化 cells 数组的逻辑
            else if (cellsBusy == 0 && cells == as && casCellsBusy()) {
                boolean init = false;
                try {                           // 初始化 cells 数组
                    // 进入 if 的条件：cells == as，说明当前线程的 cells 快照没有过期，说明当前线程可以进行初始化操作
                    if (cells == as) {
                        Cell[] rs = new Cell[2];
                        rs[h & 1] = new Cell(x);
                        cells = rs;
                        init = true;
                    }
                } finally {
                    cellsBusy = 0;
                }
                if (init)
                    break;
            }
            // TODO:走到该分支，说明 cells 数组已经被初始化，且当前线程的 cells 快照已经过期，当前线程可以尝试使用 base 进行累加操作
            else if (casBase(v = base, ((fn == null) ? v + x :
                                        fn.applyAsLong(v, x))))
                break;                          // 回退到使用 base 字段
        }
    }

    /**
     * 与 longAccumulate 相同，但由于该类的低开销要求，
     * 在太多地方注入 long/double 转换会使得与 long 版本合理合并变得不切实际。
     * 因此必须通过复制/粘贴/调整方式进行维护。
     */
    final void doubleAccumulate(double x, DoubleBinaryOperator fn,
                                boolean wasUncontended) {
        int h;
        if ((h = getProbe()) == 0) {
            ThreadLocalRandom.current(); // force initialization
            h = getProbe();
            wasUncontended = true;
        }
        boolean collide = false;                // True if last slot nonempty
        for (;;) {
            Cell[] as; Cell a; int n; long v;
            if ((as = cells) != null && (n = as.length) > 0) {
                if ((a = as[(n - 1) & h]) == null) {
                    if (cellsBusy == 0) {       // Try to attach new Cell
                        Cell r = new Cell(Double.doubleToRawLongBits(x));
                        if (cellsBusy == 0 && casCellsBusy()) {
                            boolean created = false;
                            try {               // Recheck under lock
                                Cell[] rs; int m, j;
                                if ((rs = cells) != null &&
                                    (m = rs.length) > 0 &&
                                    rs[j = (m - 1) & h] == null) {
                                    rs[j] = r;
                                    created = true;
                                }
                            } finally {
                                cellsBusy = 0;
                            }
                            if (created)
                                break;
                            continue;           // Slot is now non-empty
                        }
                    }
                    collide = false;
                }
                else if (!wasUncontended)       // CAS already known to fail
                    wasUncontended = true;      // Continue after rehash
                else if (a.cas(v = a.value,
                               ((fn == null) ?
                                Double.doubleToRawLongBits
                                (Double.longBitsToDouble(v) + x) :
                                Double.doubleToRawLongBits
                                (fn.applyAsDouble
                                 (Double.longBitsToDouble(v), x)))))
                    break;
                else if (n >= NCPU || cells != as)
                    collide = false;            // At max size or stale
                else if (!collide)
                    collide = true;
                else if (cellsBusy == 0 && casCellsBusy()) {
                    try {
                        if (cells == as) {      // Expand table unless stale
                            Cell[] rs = new Cell[n << 1];
                            for (int i = 0; i < n; ++i)
                                rs[i] = as[i];
                            cells = rs;
                        }
                    } finally {
                        cellsBusy = 0;
                    }
                    collide = false;
                    continue;                   // Retry with expanded table
                }
                h = advanceProbe(h);
            }
            else if (cellsBusy == 0 && cells == as && casCellsBusy()) {
                boolean init = false;
                try {                           // Initialize table
                    if (cells == as) {
                        Cell[] rs = new Cell[2];
                        rs[h & 1] = new Cell(Double.doubleToRawLongBits(x));
                        cells = rs;
                        init = true;
                    }
                } finally {
                    cellsBusy = 0;
                }
                if (init)
                    break;
            }
            else if (casBase(v = base,
                             ((fn == null) ?
                              Double.doubleToRawLongBits
                              (Double.longBitsToDouble(v) + x) :
                              Double.doubleToRawLongBits
                              (fn.applyAsDouble
                               (Double.longBitsToDouble(v), x)))))
                break;                          // Fall back on using base
        }
    }

    // Unsafe mechanics
    private static final sun.misc.Unsafe UNSAFE;
    private static final long BASE;
    private static final long CELLSBUSY;
    private static final long PROBE;
    static {
        try {
            UNSAFE = sun.misc.Unsafe.getUnsafe();
            Class<?> sk = Striped64.class;
            BASE = UNSAFE.objectFieldOffset
                (sk.getDeclaredField("base"));
            CELLSBUSY = UNSAFE.objectFieldOffset
                (sk.getDeclaredField("cellsBusy"));
            Class<?> tk = Thread.class;
            PROBE = UNSAFE.objectFieldOffset
                (tk.getDeclaredField("threadLocalRandomProbe"));
        } catch (Exception e) {
            throw new Error(e);
        }
    }

}
