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
import java.io.Serializable;

/**
 * 一个或多个变量共同维护一个初始为零的{@code long}类型的总和。
 * 当更新操作（方法{@link #add}）在线程间发生争用时，这组变量可以动态增长以减少争用。
 * 方法{@link #sum}（或者等效地，{@link #longValue}）返回维护总和的各变量的当前总计值。
 *
 * <p>当多个线程更新一个用于收集统计信息而非用于精细同步控制的共享总和时，此类通常比{@link AtomicLong}更可取。
 * 在低更新争用的情况下，这两个类具有相似的特性。
 * 但在高争用下，此类的预期吞吐量显著更高，代价是更高的空间消耗。
 *
 * <p>LongAdder可以与{@link java.util.concurrent.ConcurrentHashMap}一起使用，以维护可扩展的频率映射（一种直方图或多重集合形式）。
 * 例如，要向{@code ConcurrentHashMap<String,LongAdder> freqs}添加计数，
 * 如果不存在则初始化，你可以使用{@code freqs.computeIfAbsent(k -> new LongAdder()).increment();}
 *
 * <p>此类扩展了{@link Number}，但<em>不</em>定义诸如{@code equals}、{@code hashCode}和{@code compareTo}等方法，
 * 因为实例预期会被修改，所以作为集合键不实用。
 *
 * @since 1.8
 * @author Doug Lea
 */
public class LongAdder extends Striped64 implements Serializable {
    private static final long serialVersionUID = 7249069246863182397L;

    /**
     * 创建一个初始总和为零的新加法器。
     */
    public LongAdder() {
    }

    /**
     * 累加上给定值。TODO:这是一个关键的入口方法。
     *
     * @param x 要累加的值
     */
    public void add(long x) {
        /**
         * TODO:
         *      阅读源码可以发现，LongAdder很多地方都使用临时变量，而不直接使用共享变量，原因如下：
         *      1.减少对volatile变量的直接访问，提升性能
         *          LongAdder中的base字段和Cell[]数组中的元素均声明为volatile，以保证多线程环境下的可见性。但频繁读取volatile变量会导致缓存失效和内存屏障开销，影响性能。
         *      2.保证逻辑的原子性与一致性
         *          多线程环境下的快照：在高并发场景中，共享变量可能被其他线程修改。通过将共享变量（如cells数组）赋值给临时变量（如Striped64.Cell[] cs = cells），相当于获取了当前线程的“快照”，后续操作基于这个快照进行判断，避免因变量被其他线程修改导致逻辑不一致
         *      3.避免伪共享（False Sharing）
         *          缓存行问题：Cell数组中的每个元素通过@Contended注解填充缓存行，防止不同线程访问同一缓存行导致的性能下降。临时变量的使用进一步减少了直接操作Cell对象字段的次数，从而降低伪共享的概率。
         *      4.简化条件判断与代码结构
         *          代码可读性：通过临时变量（如m = cs.length - 1）存储中间计算结果，减少重复的表达式计算，同时使条件判断更清晰
         *      5.优化自旋与重试逻辑
         *          减少竞争时的开销：在longAccumulate()方法中，通过临时变量（如wasUncontended）记录线程的竞争状态，避免重复判断条件，从而优化自旋逻辑
         */

        /**
         * as: 累加单元数组 cells数组的快照
         *  b: 基础值 base字段的快照
         *  m: cells数组的长度减1
         *  a: 当前线程对应的Cell对象
         *  v: 当前线程对应的Cell对象的value字段的快照
         */
        Cell[] as; long b, v; int m; Cell a;
        /**
         * 进入 if 的两个条件:
         *   1. (as = cells) != null，表示 cells 数组已经被初始化，说明已经有线程创建了累加单元数组，发生了竞争
         *   2. !casBase(b = base, b + x)，表示 base 字段竞争失败，说明当前线程需要创建新的累加单元，或者更新已经存在的累加单元
         */
        if ((as = cells) != null || !casBase(b = base, b + x)) {
            /**
             * uncontended 表示线程间的累加操作没有发生竞争。
             * uncontended 默认为true，无竞争；false表示竞争激烈，多个线程hash到同一个Cell，可能要扩容。
             * TODO:总之，uncontended的含义是基于Cell单元格的，而不是基于base基础值的。
             */
            boolean uncontended = true;
            /**
             * 进入 if 的四个条件：
             *   1. as == null，表示 cells 数组未被初始化，说明当前线程是第一个线程，需要初始化cells数组
             *   2. (m = as.length - 1) < 0，表示 cells 数组长度小于0，说明 cells 数组长度未初始化或初始化失败
             *   3. (a = as[getProbe() & m]) == null，表示当前线程对应的 Cell 对象未被创建，需要创建新的 Cell 对象，TODO:getProbe() & m 操作大致可理解为一个hash操作，为了减少冲突，将线程hash到cells数组的不同位置，主要用于计算当前线程对应的Cell数组下标
             *   4. !(uncontended = a.cas(v = a.value, v + x))，表示当前线程对应的 Cell 对象的 value 字段竞争失败，需要调用 longAccumulate 方法进行重试
             */
            if (as == null || (m = as.length - 1) < 0 ||
                (a = as[getProbe() & m]) == null ||
                !(uncontended = a.cas(v = a.value, v + x)))
                longAccumulate(x, null, uncontended);
        }
    }

    /**
     * 等同于 {@code add(1)}。
     */
    public void increment() {
        add(1L);
    }

    /**
     * 等同于 {@code add(-1)}。
     */
    public void decrement() {
        add(-1L);
    }

    /**
     * 返回当前的累加和。返回值不是原子快照；
     * 如果在没有并发更新的情况下调用，则会返回准确的结果，但如果在计算总和的过程中有并发更新发生，这些更新可能不会被包含在结果中。
     *
     * @return 当前累加和
     */
    public long sum() {
        Cell[] as = cells; Cell a;
        long sum = base;
        if (as != null) {
            for (int i = 0; i < as.length; ++i) {
                if ((a = as[i]) != null)
                    sum += a.value;
            }
        }
        return sum;
    }

    /**
     * 将维护总和的变量重置为零。
     * 此方法可能是创建新加法器的有用替代方案，但只有在没有并发更新的情况下才有效。
     * 由于此方法本质上是有竞争的，因此应仅在已知没有线程正在并发更新时使用。
     */
    public void reset() {
        Cell[] as = cells; Cell a;
        base = 0L;
        if (as != null) {
            for (int i = 0; i < as.length; ++i) {
                if ((a = as[i]) != null)
                    a.value = 0L;
            }
        }
    }

    /**
     * 在效果上等同于 {@link #sum} 后跟 {@link #reset}。
     * 此方法可能适用于多线程计算之间的静默点。
     * 如果在执行此方法的同时有并发更新，返回的值<em>不</em>保证是重置前发生的最终值。
     *
     * @return 总和
     */
    public long sumThenReset() {
        Cell[] as = cells; Cell a;
        long sum = base;
        base = 0L;
        if (as != null) {
            for (int i = 0; i < as.length; ++i) {
                if ((a = as[i]) != null) {
                    sum += a.value;
                    a.value = 0L;
                }
            }
        }
        return sum;
    }

    /**
     * 返回 {@link #sum} 的字符串表示形式。
     * @return {@link #sum} 的字符串表示形式
     */
    public String toString() {
        return Long.toString(sum());
    }

    /**
     * 等同于 {@link #sum}。
     *
     * @return 总和
     */
    public long longValue() {
        return sum();
    }

    /**
     * 返回 {@link #sum} 作为 {@code int} 类型，经过窄化基本类型转换。
     */
    public int intValue() {
        return (int)sum();
    }

    /**
     * 返回 {@link #sum} 作为 {@code float} 类型，经过扩宽基本类型转换。
     */
    public float floatValue() {
        return (float)sum();
    }

    /**
     * 返回 {@link #sum} 作为 {@code double} 类型，经过扩宽基本类型转换。
     */
    public double doubleValue() {
        return (double)sum();
    }

    /**
     * 序列化代理，用于避免在序列化形式中引用非公开的 Striped64 父类。
     * @serial include
     */
    private static class SerializationProxy implements Serializable {
        private static final long serialVersionUID = 7249069246863182397L;

        /**
         * 通过sum()返回的当前值。
         * @serial
         */
        private final long value;

        SerializationProxy(LongAdder a) {
            value = a.sum();
        }

        /**
         * 返回一个具有此代理所持有初始状态的 {@code LongAdder} 对象。
         *
         * @return 一个具有此代理所持有初始状态的 {@code LongAdder} 对象。
         */
        private Object readResolve() {
            LongAdder a = new LongAdder();
            a.base = value;
            return a;
        }
    }

    /**
     * 返回一个
     * <a href="../../../../serialized-form.html#java.util.concurrent.atomic.LongAdder.SerializationProxy">
     * SerializationProxy</a>
     * 表示此实例的状态。
     *
     * @return 一个表示此实例状态的 {@link SerializationProxy}
     */
    private Object writeReplace() {
        return new SerializationProxy(this);
    }

    /**
     * @param s 输入流
     * @throws java.io.InvalidObjectException 总是抛出
     */
    private void readObject(java.io.ObjectInputStream s)
        throws java.io.InvalidObjectException {
        throw new java.io.InvalidObjectException("Proxy required");
    }

}
