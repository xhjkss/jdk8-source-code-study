/*
 * Copyright (c) 1997, 2021, Oracle and/or its affiliates. All rights reserved.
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

package java.util;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import sun.misc.SharedSecrets;

/**
 * 基于哈希表的Map接口实现。这个实现提供了所有可选的映射操作，并且允许
 * <tt>null</tt>值和<tt>null</tt>键。（<tt>HashMap</tt>类大致等同于
 * <tt>Hashtable</tt>，不同之处在于它是非同步的并且允许null值。）这个类
 * 不保证映射的顺序；特别是，它不保证该顺序随时间保持不变。
 *
 * <p>该实现为基本操作（<tt>get</tt>和<tt>put</tt>）提供了常量时间的性能，
 * 假设哈希函数将元素正确地分散在桶中。对集合视图的迭代需要的时间与<tt>HashMap</tt>
 * 实例的"容量"（桶的数量）加上其大小（键值映射的数量）成正比。因此，如果迭代性能
 * 很重要，则不要将初始容量设置得过高（或负载因子设置得过低）。
 *
 * <p><tt>HashMap</tt>实例有两个参数影响其性能：<i>初始容量</i>和<i>负载因子</i>。
 * <i>容量</i>是哈希表中桶的数量，初始容量只是哈希表创建时的容量。<i>负载因子</i>
 * 是哈希表在其容量自动增加之前允许达到的满度的度量。当哈希表中的条目数超过负载因子
 * 和当前容量的乘积时，哈希表会<i>重新哈希</i>（即，内部数据结构会重建），使得哈希表
 * 具有大约两倍的桶数。
 *
 * <p>作为一般规则，默认负载因子（0.75）在时间和空间成本之间提供了很好的平衡。
 * 较高的值会减少空间开销但增加查找成本（体现在<tt>HashMap</tt>类的大多数操作中，
 * 包括<tt>get</tt>和<tt>put</tt>）。在设置其初始容量时，应考虑映射中的预期条目数
 * 及其负载因子，以最小化重新哈希操作的次数。如果初始容量大于最大条目数除以负载因子，
 * 则永远不会发生重新哈希操作。
 *
 * <p>如果要在<tt>HashMap</tt>实例中存储许多映射，则以足够大的容量创建它将
 * 比让它根据需要执行自动重新哈希以增长表更有效地存储映射。请注意，使用具有
 * 相同{@code hashCode()}的多个键是降低任何哈希表性能的可靠方法。为了改善
 * 影响，当键是{@link Comparable}时，此类可能使用键之间的比较顺序来帮助
 * 打破平局。
 *
 * <p><strong>注意，此实现不是同步的。</strong>如果多个线程同时访问一个哈希映射，
 * 并且至少有一个线程在结构上修改该映射，则<i>必须</i>在外部进行同步。（结构修改
 * 是指添加或删除一个或多个映射的任何操作；仅改变实例已包含的键所关联的值不是
 * 结构修改。）这通常是通过同步封装映射的某个对象来实现的。
 *
 * 如果不存在这样的对象，则应使用
 * {@link Collections#synchronizedMap Collections.synchronizedMap}
 * 方法"包装"该映射。这最好在创建时完成，以防止对映射的意外非同步访问：<pre>
 *   Map m = Collections.synchronizedMap(new HashMap(...));</pre>
 *
 * <p>此类的所有"集合视图方法"返回的迭代器是<i>快速失败</i>的：如果在创建迭代器后
 * 的任何时间对映射进行结构修改，除非通过迭代器自己的<tt>remove</tt>方法，否则
 * 迭代器将抛出{@link ConcurrentModificationException}。因此，面对并发修改，
 * 迭代器快速干净地失败，而不是在未来不确定的时间冒任意、不确定行为的风险。
 *
 * <p>请注意，迭代器的快速失败行为不能得到保证，因为一般来说，在存在
 * 非同步并发修改的情况下不可能做出任何硬性保证。快速失败的迭代器尽最大
 * 努力抛出<tt>ConcurrentModificationException</tt>。因此，编写
 * 依赖于此异常来实现正确性的程序将是错误的：<i>迭代器的快速失败行为
 * 应该仅用于检测bug。</i>
 *
 * <p>此类是<a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 *
 * @author  Doug Lea
 * @author  Josh Bloch
 * @author  Arthur van Hoff
 * @author  Neal Gafter
 * @see     Object#hashCode()
 * @see     Collection
 * @see     Map
 * @see     TreeMap
 * @see     Hashtable
 * @since   1.2
 */
public class HashMap<K,V> extends AbstractMap<K,V>
    implements Map<K,V>, Cloneable, Serializable {

    private static final long serialVersionUID = 362498820763181265L;

    /**
     * 实现说明。
     *
     * 这个映射通常作为一个分桶的哈希表，但当桶变得过大时，它们会转换成TreeNode的桶，结构类似于java.util.TreeMap中的结构。
     * 大多数方法尝试使用普通桶，但在适用时会转发到TreeNode方法（只需检查节点的instanceof）。
     * TreeNode桶可以像其他桶一样被遍历和使用，但在过度填充时还支持更快的查找。
     * 但是，由于在正常使用中绝大多数桶不会过度填充，所以在表方法的过程中可能会延迟检查树桶的存在。
     *
     * 树桶（即所有元素都是TreeNode的桶）主要按hashCode排序，但在出现哈希冲突时，
     * 如果两个元素是相同的"class C implements Comparable<C>" 类型，则使用它们的compareTo方法进行排序。
     * （我们通过反射保守地检查泛型类型来验证这一点——参见comparableClassFor方法）。
     * 树桶的额外复杂性在于提供了最坏情况O(log n)的操作，当键要么有不同的哈希值，要么可排序时。
     * 因此，在hashCode()方法返回分布不佳的值的情况下，以及在许多键共享一个hashCode但它们也是Comparable的情况下，性能会优雅地降级。
     * （如果两者都不适用，与不采取任何预防措施相比，我们可能在时间和空间上浪费大约两倍的因素。
     * 但唯一已知的情况源于糟糕的用户编程实践，这些实践本身就已经非常缓慢，以至于这几乎没有什么区别。）
     *
     * 因为TreeNode大约是普通节点大小的两倍，所以我们仅在桶包含足够多的节点以保证使用时才使用它们（参见TREEIFY_THRESHOLD）。
     * 当它们变得太小（由于移除或调整大小）时，它们会被转换回普通桶。
     * 在具有良好分布的用户hashCode的使用情况下，树桶很少被使用。
     * 理想情况下，在随机hashCode下，桶中节点的频率遵循泊松分布（http://en.wikipedia.org/wiki/Poisson_distribution），
     * 参数平均约为0.5（针对默认的0.75的调整阈值），尽管由于调整粒度而有很大的方差。
     * 忽略方差，列表大小k的预期出现次数是(exp(-0.5) * pow(0.5, k) / factorial(k))。
     * 第一个值是：
     *
     * 0:    0.60653066
     * 1:    0.30326533
     * 2:    0.07581633
     * 3:    0.01263606
     * 4:    0.00157952
     * 5:    0.00015795
     * 6:    0.00001316
     * 7:    0.00000094
     * 8:    0.00000006
     * 更多: 少于千万分之一
     *
     * 树桶的根通常是它的第一个节点。
     * 但有时（目前只有在Iterator.remove时），根可能在别处，但可以通过父链接找回（方法TreeNode.root()）。
     *
     * 所有适用的内部方法都接受一个哈希码作为参数（通常由公共方法提供），使它们能够相互调用而无需重新计算用户hashCode。
     * 大多数内部方法还接受一个"tab"参数，通常是当前表，但在调整大小或转换时可能是一个新表或旧表。
     *
     * 当桶列表被树化、分割或去树化时，我们保持它们相同的相对访问/遍历顺序（即字段Node.next），
     * 以更好地保留局部性，并稍微简化处理拆分和调用iterator.remove的遍历。
     * 当在插入时使用比较器时，为了在重新平衡中保持总排序（或这里所需的尽可能接近），我们比较类和identityHashCodes作为决胜依据。
     *
     * 普通模式与树模式之间的使用和转换因子类LinkedHashMap的存在而变得复杂。
     * 请参见下面定义的钩子方法，它们在插入、移除和访问时被调用，允许LinkedHashMap内部保持独立于这些机制。
     * （这也要求将映射实例传递给一些可能创建新节点的实用方法。）
     *
     * 类似并发编程的SSA风格编码有助于在所有这些扭曲的指针操作中避免别名错误。
     */

    /**
     * 默认初始容量 - 必须是2的幂。
     * TODO:一句话总结，缺省table长度为16。
     */
    static final int DEFAULT_INITIAL_CAPACITY = 1 << 4; // aka 16

    /**
     * 最大容量，当在有参数的构造函数中隐式指定了更高的值时使用。
     * 必须是2的幂且小于等于1 <= 30。
     *
     * TODO:一句话总结，table最大长度为2的30次方。
     */
    static final int MAXIMUM_CAPACITY = 1 << 30;

    /**
     * 当构造函数中未指定时使用的负载因子。
     *
     * TODO:一句话总结，缺省负载因子为0.75。
     */
    static final float DEFAULT_LOAD_FACTOR = 0.75f;

    /**
     * 使用树而不是链表作为桶的节点数阈值。
     * 当向一个至少有这么多节点的桶中添加元素时，桶会被转换成树。
     * 该值必须大于2，并且应该至少为8，以符合在树移除操作中关于缩小时转换回普通桶的假设。
     *
     * TODO:一句话总结，缺省树化阈值，当桶中节点数超过8时，使用树化。
     */
    static final int TREEIFY_THRESHOLD = 8;

    /**
     * 在调整大小操作期间取消树化（拆分）桶的桶计数阈值。
     * 应小于TREEIFY_THRESHOLD，并且最多为6，以便与移除时的收缩检测相匹配。
     *
     * TODO:一句话总结，树降级变为链表的阀值，当桶中节点数小于等于6时，使用链表。
     */
    static final int UNTREEIFY_THRESHOLD = 6;

    /**
     * 桶可能被树化的最小表容量。
     * （否则，如果一个桶中有太多节点，表将被调整大小。）
     * 应该至少是TREEIFY_THRESHOLD的4倍，以避免调整大小和树化阈值之间的冲突。
     *
     * TODO:一句话总结，树化的另一个参数，当哈希表中的所有元素个数超过64时，才会允许树化。
     */
    static final int MIN_TREEIFY_CAPACITY = 64;

    /**
     * 基本哈希桶节点，用于大多数条目。
     * （参见下面的TreeNode子类，以及LinkedHashMap中的Entry子类。）
     */
    static class Node<K,V> implements Map.Entry<K,V> {
        final int hash;
        final K key;
        V value;
        Node<K,V> next;

        Node(int hash, K key, V value, Node<K,V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }

        public final K getKey()        { return key; }
        public final V getValue()      { return value; }
        public final String toString() { return key + "=" + value; }

        public final int hashCode() {
            return Objects.hashCode(key) ^ Objects.hashCode(value);
        }

        public final V setValue(V newValue) {
            V oldValue = value;
            value = newValue;
            return oldValue;
        }

        public final boolean equals(Object o) {
            if (o == this)
                return true;
            if (o instanceof Map.Entry) {
                Map.Entry<?,?> e = (Map.Entry<?,?>)o;
                if (Objects.equals(key, e.getKey()) &&
                    Objects.equals(value, e.getValue()))
                    return true;
            }
            return false;
        }
    }

    /* ---------------- Static utilities -------------- */

    /**
     * 计算key.hashCode()并通过异或（XOR）运算将哈希值的高位比特扩散到低位。
     * 由于哈希表使用2的幂掩码，仅在当前掩码之上的位不同的哈希集合将始终发生冲突。
     * （已知的例子包括在小型表中保存连续整数的Float键。）
     * 因此，我们应用一种变换，将高位比特的影响向下扩散。
     * 这里存在速度、实用性和位扩散质量之间的权衡。
     * 由于许多常见的哈希集合本身已经分布得相当合理（因此不需要扩散），
     * 并且我们使用树来处理桶中的大量冲突，我们只是以最简单的方式异或一些移位后的位，
     * 以减少系统性损失，同时也将那些由于表边界限制而原本永远不会用于索引计算的最高位的影响纳入考虑。
     */
    static final int hash(Object key) {
        int h;
        // TODO:(h = key.hashCode()) ^ (h >>> 16)使得key原本hash值的高16位和低16位进行异或运算，计算后的结果包含高16位和低16位的特征，减小碰撞。
        return (key == null) ? 0 : (h = key.hashCode()) ^ (h >>> 16);
    }

    /**
     * 如果x是形如"class C implements Comparable<c>"的类，则返回x的Class，</c>否则返回null。
     */
    static Class<?> comparableClassFor(Object x) {
        if (x instanceof Comparable) {
            Class<?> c; Type[] ts, as; Type t; ParameterizedType p;
            if ((c = x.getClass()) == String.class) // bypass checks
                return c;
            if ((ts = c.getGenericInterfaces()) != null) {
                for (int i = 0; i < ts.length; ++i) {
                    if (((t = ts[i]) instanceof ParameterizedType) &&
                        ((p = (ParameterizedType)t).getRawType() ==
                         Comparable.class) &&
                        (as = p.getActualTypeArguments()) != null &&
                        as.length == 1 && as[0] == c) // type arg is c
                        return c;
                }
            }
        }
        return null;
    }

    /**
     * 如果x与kc（k的可比较类）匹配，则返回k.compareTo(x)，否则返回0。
     */
    @SuppressWarnings({"rawtypes","unchecked"}) // for cast to Comparable
    static int compareComparables(Class<?> kc, Object k, Object x) {
        return (x == null || x.getClass() != kc ? 0 :
                ((Comparable)k).compareTo(x));
    }

    /**
     * 返回给定目标容量的2的幂大小。
     *
     * TODO:一句话总结，返回一个大于等于当前值cap的一个数字，并且这个数字一定是2的幂。
     */
    static final int tableSizeFor(int cap) {
        // TODO:如下代码的作用是将cap对应的二进制数变为只有一位是1，其他位都是0的形式。
        int n = cap - 1;
        n |= n >>> 1;
        n |= n >>> 2;
        n |= n >>> 4;
        n |= n >>> 8;
        n |= n >>> 16;
        /**
         * 返回值语句的等价形式如下:
         * if (n < 0) {
         *     return 1;
         * } else if (n >= MAXIMUM_CAPACITY) {
         *     return MAXIMUM_CAPACITY;
         * } else {
         *     return n + 1;
         * }
         */
        return (n < 0) ? 1 : (n >= MAXIMUM_CAPACITY) ? MAXIMUM_CAPACITY : n + 1;
    }

    /* ---------------- Fields -------------- */

    /**
     * 表，在首次使用时初始化，并根据需要调整大小。
     * 分配时，长度始终是2的幂。
     * （我们在某些操作中也允许长度为零，以支持当前不需要的引导机制。）
     */
    transient Node<K,V>[] table;

    /**
     * 保存缓存的entrySet()。注意使用AbstractMap字段来实现keySet()和values()。
     */
    transient Set<Map.Entry<K,V>> entrySet;

    /**
     * 此映射中包含的键值映射的数量。
     *
     * TODO:一句话总结，当前哈希表中的元素个数。
     */
    transient int size;

    /**
     * 此HashMap被结构性修改的次数结构性修改是指那些改变HashMap中映射数量或者以其他方式修改其内部结构的操作（例如，重新哈希）。
     * 此字段用于使Collection视图上的迭代器实现快速失败机制。（参见ConcurrentModificationException）。
     *
     * TODO:一句话总结，当前哈希表被结构性修改的次数。(例如，插入新元素、删除元素等操作会造成结构性修改，更新元素操作不会造成结构性修改。)
     */
    transient int modCount;

    /**
     * 下一个调整大小的阈值（容量 * 负载因子）。
     *
     * TODO:一句话总结，扩容阀值，当哈希表中的元素超过阀值时，触发扩容。threshold = capacity * loadFactor
     * @serial
     */
    // (序列化时上述javadoc描述是正确的。
    // 此外，如果表数组尚未分配，该字段保存初始数组容量，或者零表示使用DEFAULT_INITIAL_CAPACITY。)
    int threshold;

    /**
     * 哈希表的负载因子。
     *
     * @serial
     */
    final float loadFactor;

    /* ---------------- Public operations -------------- */

    /**
     * 构造一个具有指定初始容量和负载因子的空 <tt>HashMap</tt>。
     *
     * @param  initialCapacity 初始容量
     * @param  loadFactor      负载因子
     * @throws IllegalArgumentException 如果初始容量为负数或者负载因子不是正数
     */
    public HashMap(int initialCapacity, float loadFactor) {
        if (initialCapacity < 0)
            throw new IllegalArgumentException("Illegal initial capacity: " +
                                               initialCapacity);
        if (initialCapacity > MAXIMUM_CAPACITY)
            initialCapacity = MAXIMUM_CAPACITY;
        if (loadFactor <= 0 || Float.isNaN(loadFactor))
            throw new IllegalArgumentException("Illegal load factor: " +
                                               loadFactor);
        this.loadFactor = loadFactor;
        this.threshold = tableSizeFor(initialCapacity);
    }

    /**
     * 构造一个具有指定初始容量和默认负载因子(0.75)的空 <tt>HashMap</tt>。
     *
     * @param  initialCapacity 初始容量
     * @throws IllegalArgumentException 如果初始容量为负数
     */
    public HashMap(int initialCapacity) {
        this(initialCapacity, DEFAULT_LOAD_FACTOR);
    }

    /**
     * 构造一个空的 <tt>HashMap</tt>，具有默认初始容量(16)和默认负载因子(0.75)。
     */
    public HashMap() {
        this.loadFactor = DEFAULT_LOAD_FACTOR; // all other fields defaulted
    }

    /**
     * 构造一个新的 <tt>HashMap</tt>，包含与指定 <tt>Map</tt> 相同的映射。
     * 该 <tt>HashMap</tt> 使用默认负载因子(0.75)创建，并且初始容量足以容纳指定 <tt>Map</tt> 中的映射。
     *
     * @param   m 要放入此映射中的映射的映射
     * @throws  NullPointerException 如果指定的映射为null
     */
    public HashMap(Map<? extends K, ? extends V> m) {
        this.loadFactor = DEFAULT_LOAD_FACTOR;
        putMapEntries(m, false);
    }

    /**
     * 实现Map.putAll和Map构造函数。
     *
     * @param m 要放入的映射
     * @param evict 当初始构造此映射时为false，否则为true（传递给afterNodeInsertion方法）。
     */
    final void putMapEntries(Map<? extends K, ? extends V> m, boolean evict) {
        int s = m.size();
        if (s > 0) {
            if (table == null) { // pre-size
                float ft = ((float)s / loadFactor) + 1.0F;
                int t = ((ft < (float)MAXIMUM_CAPACITY) ?
                         (int)ft : MAXIMUM_CAPACITY);
                if (t > threshold)
                    threshold = tableSizeFor(t);
            }
            else if (s > threshold)
                resize();
            for (Map.Entry<? extends K, ? extends V> e : m.entrySet()) {
                K key = e.getKey();
                V value = e.getValue();
                putVal(hash(key), key, value, false, evict);
            }
        }
    }

    /**
     * 返回此映射中的键值映射数。
     *
     * @return 此映射中的键值映射数
     */
    public int size() {
        return size;
    }

    /**
     * 如果此映射不包含键值映射，则返回 <tt>true</tt>。
     *
     * @return 如果此映射不包含键值映射，则返回 <tt>true</tt>
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * 返回指定键所映射到的值，如果此映射不包含该键的映射关系，则返回{@code null}。
     *
     * <p>更正式地说，如果此映射包含从键{@code k}到值{@code v}的映射，
     * 使得{@code (key==null ? k==null : key.equals(k))}，则此方法返回{@code v}；
     * 否则返回{@code null}。（最多只能有一个这样的映射。）
     *
     * <p>返回值为{@code null}并不<i>一定</i>表示映射不包含该键的映射；也可能是映射将该键明确映射到了{@code null}。
     * 可以使用{@link #containsKey containsKey}操作来区分这两种情况。
     *
     * @see #put(Object, Object)
     */
    public V get(Object key) {
        Node<K,V> e;
        return (e = getNode(hash(key), key)) == null ? null : e.value;
    }

    /**
     * 实现 Map.get 和相关方法。
     *
     * @param hash 键的哈希值
     * @param key 键
     * @return 节点，如果没有则返回 null
     */
    final Node<K,V> getNode(int hash, Object key) {
        /**
         * TODO:
         *  变量说明:
         *    1.tab: 当前HashMap散列表的临时快照
         *    2.first: 关键字key对应桶的第一个节点
         *    3.e: 临时变量
         *    4.n: 当前HashMap散列表的长度
         */
        Node<K,V>[] tab; Node<K,V> first, e; int n; K k;
        /**
         * TODO:
         *  条件分析:
         *  1.(tab = table) != null && (n = tab.length) > 0，是为了确保散列表已经初始化并且长度大于0。
         *  2.(first = tab[(n - 1) & hash]) != null，首先计算出当前哈希值在散列表中的索引位置，然后获取该位置的第一个节点，并判断第一个节点是否为null。
         */
        if ((tab = table) != null && (n = tab.length) > 0 &&
            (first = tab[(n - 1) & hash]) != null) {
            // TODO:第一种情况，对应桶的第一个节点first存储的元素，是当前要查找的元素。
            if (first.hash == hash && // always check first node
                ((k = first.key) == key || (key != null && key.equals(k))))
                return first;
            // TODO:执行到这里时，说明第一个节点first不是当前要查找的元素节点，对应桶可能是正常链表结构，或者是树结构。
            if ((e = first.next) != null) {
                // TODO:第二种情况，对应桶是树结构，需要调用getTreeNode方法。
                if (first instanceof TreeNode)
                    return ((TreeNode<K,V>)first).getTreeNode(hash, key);
                // TODO:第三种情况，对应桶是正常链表结构。
                do {
                    if (e.hash == hash &&
                        ((k = e.key) == key || (key != null && key.equals(k))))
                        return e;
                } while ((e = e.next) != null);
            }
        }
        // TODO:执行到这里时，说明散列表可能没有初始化，或散列表对应桶是空的，直接返回null。
        return null;
    }

    /**
     * 如果此映射包含指定键的映射关系，则返回 <tt>true</tt>。
     *
     * @param   key   要在此映射中测试其存在的键
     * @return <tt>true</tt> 如果此映射包含指定键的映射关系
     */
    public boolean containsKey(Object key) {
        return getNode(hash(key), key) != null;
    }

    /**
     * 将指定的值与此映射中的指定键关联。
     * 如果映射先前包含此键的映射关系，则旧值将被替换。
     *
     * @param key 要与指定值关联的键
     * @param value 要与指定键关联的值
     * @return 先前与<tt>key</tt>关联的值，如果没有针对<tt>key</tt>的映射关系，则返回<tt>null</tt>。
     *         （<tt>null</tt>返回值也可能表示该映射先前将<tt>null</tt>与<tt>key</tt>关联。）
     */
    public V put(K key, V value) {
        return putVal(hash(key), key, value, false, true);
    }

    /**
     * 实现 Map.put 和相关方法。
     *
     * @param hash 键的哈希值
     * @param key 键
     * @param value 要放入的值
     * @param onlyIfAbsent 如果为true，则不更改现有值
     * @param evict 如果为false，则表处于创建模式
     * @return 先前的值，如果没有则返回null
     */
    final V putVal(int hash, K key, V value, boolean onlyIfAbsent,
                   boolean evict) {
        /**
         * TODO:
         *  变量说明：
         *      1.tab: 当前HashMap散列表的临时快照
         *      2.p: 当前散列表中的某个元素
         *      3.n: 当前散列表的长度
         *      4.i: 路由寻址结果，即当前哈希值在散列表中的索引位置
         */
        Node<K,V>[] tab; Node<K,V> p; int n, i;
        // TODO:延迟初始化逻辑，实际初始化操作是在resize()方法中完成的。第一次调用putVal时会初始化HashMap对象中的最耗费内存的散列表。
        if ((tab = table) == null || (n = tab.length) == 0)
            n = (tab = resize()).length;
        /**
         * TODO:
         *  对(p = tab[i = (n - 1) & hash]) == null进行条件分析:
         *      1.i = (n - 1) & hash操作是计算当前哈希值在散列表中的索引位置。
         *      2.如果当前散列表中索引位置i处的元素p为null，说明该位置没有元素，则直接插入对应的键值对。
         *      3.如果p不为null，说明该位置已经有元素存在，则需要进行冲突处理，进入else分支。
         *  注意!!!这里的i是通过(n - 1) & hash计算出来的。
         *  疑问:为什么使用n - 1呢？
         *  回答:
         *      因为n是2的幂次方，对应二进制只有一个高位1，其余位都是0。则n-1的二进制表示就是将n的高位1变为0，其后的低位全是1。
         *      这使得(n - 1) & hash的结果范围为0到n-1之间的整数，保证了索引i在散列表的有效范围内。
         */
        if ((p = tab[i = (n - 1) & hash]) == null)
            tab[i] = newNode(hash, key, value, null);
        else {
            /**
             * TODO:
             *  变量说明:
             *      e: 临时变量，表示散列表对应桶中存在与当前key相等的元素。
             *      k: 临时变量，用于引用节点的键。
             */
            Node<K,V> e; K k;
            // TODO:该if条件结果为ture时，表示当前散列表对应桶中的第一个元素p与当前key相等，则将该元素p赋值给e。
            if (p.hash == hash &&
                ((k = p.key) == key || (key != null && key.equals(k))))
                e = p;
            // TODO:该else if分支结果为true时，表示当前散列表对应桶已经树化，需要调用TreeNode的putTreeVal方法来处理。
            else if (p instanceof TreeNode)
                e = ((TreeNode<K,V>)p).putTreeVal(this, tab, hash, key, value);
            else {
                // TODO:进入该else分支时，表示当前散列表对应桶是一个正常的链表结构，且第一个元素p与当前key不相等。
                for (int binCount = 0; ; ++binCount) {
                    /**
                     * TODO:
                     *  对(e = p.next) == null进行条件分析:
                     *      1.如果结果为true，说明当前桶中没有更多的元素了，则将新节点插入到当前桶的末尾，然后退出循环。
                     *      2.如果结果为false，说明当前桶中还有更多的元素存在，则需要继续遍历链表进行处理。
                     */
                    if ((e = p.next) == null) {
                        // 实际插入操作:将新节点到当前桶的末尾
                        p.next = newNode(hash, key, value, null);
                        // TODO:如果当前桶中的元素个数超过了TREEIFY_THRESHOLD - 1，则将当前桶树化。
                        if (binCount >= TREEIFY_THRESHOLD - 1) // -1 for 1st
                            treeifyBin(tab, hash);
                        break;
                    }
                    // TODO:如果该if条件结果为true，表示当前桶中存在元素e与当前key相等，直接退出循环。
                    if (e.hash == hash &&
                        ((k = e.key) == key || (key != null && key.equals(k))))
                        break;
                    p = e;
                }
            }
            // TODO:如果e不为null，表示当前桶中存在与当前key相等的元素，需要进行更新操作。
            if (e != null) { // existing mapping for key
                V oldValue = e.value;
                if (!onlyIfAbsent || oldValue == null)
                    e.value = value;
                afterNodeAccess(e);
                return oldValue;
            }
        }
        /**
         * TODO:
         *  执行到这里时，说明当前putVal方法执行的是插入操作，需要进行一些后续处理。
         *  1.因为插入操作会改变HashMap的结构，所以需要增加modCount计数器。
         *  2.更新当前HashMap的size计数器。如果当前HashMap的size超过了阈值，则需要进行扩容操作。
         */
        ++modCount;
        if (++size > threshold)
            resize();
        afterNodeInsertion(evict);
        return null;
    }

    /**
     * 初始化或将表大小扩大一倍。如果表为null，则根据字段threshold中保存的初始容量目标进行分配。
     * 否则，因为我们使用2的幂扩展，来自每个桶的元素必须要么保持在相同的索引位置，要么在新表中以2的幂次方的偏移量进行移动。
     *
     * @return 返回表
     */
    final Node<K,V>[] resize() {
        /**
         * TODO:
         *  变量说明:
         *    1.oldTab: 扩容前散列表的引用。
         *    2.oldCap: 扩容前散列表的长度。
         *    3.oldThr: 扩容前的扩容阈值，即触发本次扩容的阈值。
         *    4.newCap: 扩容后的散列表长度。
         *    5.newThr: 扩容后的扩容阈值，下次触发扩容操作的阈值条件。
         */
        Node<K,V>[] oldTab = table;
        int oldCap = (oldTab == null) ? 0 : oldTab.length;
        int oldThr = threshold;
        int newCap, newThr = 0;
        // TODO:如果该if条件结果为true，表示当前散列表已经被初始化过了，本次扩容操作执行的便是正常的扩容逻辑。
        if (oldCap > 0) {
            // 如果当前散列表的长度已经超过了最大容量，则不再进行扩容操作，且将阈值设置为Integer.MAX_VALUE。
            if (oldCap >= MAXIMUM_CAPACITY) {
                threshold = Integer.MAX_VALUE;
                return oldTab;
            }
            /**
             * TODO:
             *  该else if分支分析:
             *      1.首先执行(newCap = oldCap << 1)操作，更新newCap的值为oldCap的两倍。
             *      2.然后进行相关比较操作进行逻辑判断，如果比较逻辑都为true，才会更新newThr，将其设置为oldThr的两倍。
             */
            else if ((newCap = oldCap << 1) < MAXIMUM_CAPACITY &&
                     oldCap >= DEFAULT_INITIAL_CAPACITY)
                newThr = oldThr << 1; // double threshold
        }
        // TODO:执行到这里时，说明oldCap <= 0，表示当前散列表还没有被初始化过，又由于oldCap >=0，所以此时oldCap只能为0。
        /**
         * TODO:
         *  该else if分支分析:
         *      疑问:为啥这里会存在oldThr > 0的情况？
         *      回答:
         *          因为在调用HashMap的相关构造函数时，如果指定了初始容量，可能会设置oldThr的值。相关构造函数如下:
         *          1.{@link #HashMap(int initialCapacity, float loadFactor)}
         *          2.{@link #HashMap(int initialCapacity)}
         *          3.{@link #HashMap(Map<? extends K, ? extends V> m)}
         */
        else if (oldThr > 0) // initial capacity was placed in threshold
            newCap = oldThr;
        /**
         * TODO:
         *  执行到这里时，说明oldCap == 0且oldThr == 0，表示当前散列表还没有被初始化过，需要进行初始化操作。
         *  此种情况调用的构造函数为:{@link #HashMap()}，即默认构造函数。
         */
        else {               // zero initial threshold signifies using defaults
            newCap = DEFAULT_INITIAL_CAPACITY;
            newThr = (int)(DEFAULT_LOAD_FACTOR * DEFAULT_INITIAL_CAPACITY);
        }
        /**
         * TODO:
         *  如果newThr == 0，表示当前散列表的阈值还没有被设置过，此前的逻辑链如下:
         *      1.执行if(oldCap > 0)逻辑，但在执行其内部逻辑时，未执行newThr = oldThr << 1操作
         *      2.执行else if(oldThr > 0)逻辑，没有设置newCap的值
         *  因为newThr == 0成立，则需要根据newCap和loadFactor计算出一个新的阈值。
         */
        if (newThr == 0) {
            float ft = (float)newCap * loadFactor;
            newThr = (newCap < MAXIMUM_CAPACITY && ft < (float)MAXIMUM_CAPACITY ?
                      (int)ft : Integer.MAX_VALUE);
        }
        threshold = newThr;
        // TODO:以这里为界，以前的逻辑都是计算对应参数的值，以下的逻辑才是实际的扩容操作。
        @SuppressWarnings({"rawtypes","unchecked"})
        Node<K,V>[] newTab = (Node<K,V>[])new Node[newCap];
        table = newTab;
        // TODO:如果oldTab不为null，表示当前散列表已经被初始化过了，需要将旧散列表中的元素迁移到新散列表中。
        if (oldTab != null) {
            // 遍历旧散列表中的每个桶，将其元素迁移到新散列表中。
            for (int j = 0; j < oldCap; ++j) {
                // 当前遍历的node节点。
                Node<K,V> e;
                // TODO:该if条件分析，首先执行(e = oldTab[j])操作获取旧散列表中索引位置j处桶的第一个元素。如果e不为null，表示该桶中有元素存在，但是不清楚该桶是正常链表，还是树化的桶。
                if ((e = oldTab[j]) != null) {
                    // TODO:设置旧散列表中索引位置j处的桶为null，表示该位置已经被迁移到新散列表中了，也方便GC回收。
                    oldTab[j] = null;
                    // TODO:第一种情况，如果e.next == null为true，表示当前桶中只有一个元素，则直接计算该元素在新散列表的桶位，然后将该元素放入对应桶中。
                    if (e.next == null)
                        newTab[e.hash & (newCap - 1)] = e;
                    // TODO:第二种情况，如果e instanceof TreeNode为true，说明当前桶已经树化了，则调用TreeNode的split方法将树化的节点拆分到新散列表中。
                    else if (e instanceof TreeNode)
                        ((TreeNode<K,V>)e).split(this, newTab, j, oldCap);
                    else { // preserve order
                        /**
                         * TODO:
                         *  第三种情况，当前桶是一个正常的链表结构，需要将其拆分成两个链表，将两个链表分别放入新散列表的不同位置桶位中。
                         *  疑问:为什么能够将链表拆分成两个链表呢？
                         *  回答:
                         *      在{@link #putVal(int, Object, Object, boolean, boolean)}方法中，是通过(n - 1) & hash计算出桶的索引位置i的。
                         *      n是散列表的长度，且是2的幂次方，其二进制表示只有一个高位1，其余位都是0。则n - 1的二进制表示就是将n的高位1变为0，其后的低位全是1。这使得(n - 1) & hash的结果范围为0到n-1之间的整数，保证了索引i在散列表的有效范围内。
                         *      设n对应高位1的位置为pos，则根据元素hash二进制数第pos位的取值不同(0或1)可以将链表拆分成两个链表。
                         *      hash值的第pos位为0的元素会被放入低位链表中，hash值的第pos位为1的元素会被放入高位链表中。
                         */
                        // 低位的链表头和尾
                        Node<K,V> loHead = null, loTail = null;
                        // 高位的链表头和尾
                        Node<K,V> hiHead = null, hiTail = null;
                        Node<K,V> next;
                        do {
                            next = e.next;
                            // TODO:如果该if条件为true，说明当前元素e的hash值二进制数第pos位为0，需要将其放入低位链表中
                            if ((e.hash & oldCap) == 0) {
                                if (loTail == null)
                                    loHead = e;
                                else
                                    loTail.next = e;
                                loTail = e;
                            }
                            // TODO:执行到这里时，说明当前元素e的hash值二进制数第pos位为1，需要将其放入高位链表中
                            else {
                                if (hiTail == null)
                                    hiHead = e;
                                else
                                    hiTail.next = e;
                                hiTail = e;
                            }
                        } while ((e = next) != null);
                        /**
                         * TODO:
                         *  在低位链表中，元素e的hash值二进制数第pos位为0，放入新散列表的索引位置j处。
                         *  疑问:为什么要将低位链表放入新散列表的索引位置j处？
                         *  回答:
                         *      计算元素e转移到新散列表的桶位i = (newCap - 1) & hash。
                         *      因为newCap = oldCap << 1，则newCap的第pos位为0，pos位的邻近高位为1.
                         *      则newCap - 1的pos邻近高位为0，pos位与其后的低位全为1。
                         *      针对低位链表中的元素e，其hash值二进制数第pos位为0。
                         *      则(newCap - 1) & hash的结果与(oldCap - 1) & hash的结果相同。
                         */
                        if (loTail != null) {
                            loTail.next = null;
                            newTab[j] = loHead;
                        }
                        /**
                         * TODO:
                         *  在高位链表中，元素e的hash值二进制数第pos位为1，放入新散列表的索引位置j + oldCap处。
                         *  疑问:为什么要将高位链表放入新散列表的索引位置j + oldCap处？
                         *  回答:
                         *      计算元素e转移到新散列表的桶位i = (newCap - 1) & hash。
                         *      因为newCap = oldCap << 1 = oldCap * 2，则newCap的第pos位为0，pos位的邻近高位为1.
                         *      则newCap - 1的pos邻近高位为0，pos位与其后的低位全为1。
                         *      针对高位链表中的元素e，其hash值二进制数第pos位为1。
                         *      则(newCap - 1) & hash = (oldCap * 2 - 1) & hash = (oldCap - 1) & hash + oldCap & hash = j + oldCap & hash。
                         *      因为oldCap的第pos位为1，其后低位全为0，且hash值的第pos位为1。
                         *      则oldCap & hash = oldCap。
                         *      则(newCap - 1) & hash = j + oldCap。
                         */
                        if (hiTail != null) {
                            hiTail.next = null;
                            newTab[j + oldCap] = hiHead;
                        }
                    }
                }
            }
        }
        return newTab;
    }

    /**
     * 替换给定哈希值的索引位置上的所有链接节点，除非表太小，在这种情况下，会改为调整表的大小。
     */
    final void treeifyBin(Node<K,V>[] tab, int hash) {
        int n, index; Node<K,V> e;
        if (tab == null || (n = tab.length) < MIN_TREEIFY_CAPACITY)
            resize();
        else if ((e = tab[index = (n - 1) & hash]) != null) {
            TreeNode<K,V> hd = null, tl = null;
            do {
                TreeNode<K,V> p = replacementTreeNode(e, null);
                if (tl == null)
                    hd = p;
                else {
                    p.prev = tl;
                    tl.next = p;
                }
                tl = p;
            } while ((e = e.next) != null);
            if ((tab[index] = hd) != null)
                hd.treeify(tab);
        }
    }

    /**
     * 将指定映射中的所有映射复制到此映射。
     * 这些映射将替换此映射针对指定映射中当前键所拥有的任何映射。
     *
     * @param m 要存储在此映射中的映射
     * @throws NullPointerException 如果指定的映射为null
     */
    public void putAll(Map<? extends K, ? extends V> m) {
        putMapEntries(m, true);
    }

    /**
     * 如果存在，则从此映射中移除指定键的映射关系。
     *
     * @param  key 要从映射中移除其映射关系的键
     * @return 先前与<tt>key</tt>关联的值，如果没有针对<tt>key</tt>的映射关系，则返回<tt>null</tt>。
     *         （<tt>null</tt>返回值也可能表示该映射先前将<tt>null</tt>与<tt>key</tt>关联。）
     */
    public V remove(Object key) {
        Node<K,V> e;
        return (e = removeNode(hash(key), key, null, false, true)) == null ?
            null : e.value;
    }

    /**
     * 实现Map.remove相关方法。
     *
     * @param hash 键的哈希值
     * @param key 键
     * @param value 如果matchValue为true，则匹配此值，否则忽略
     * @param matchValue 如果为true，则仅在值相等时移除
     * @param movable 如果为false，在移除时不移动其他节点
     * @return 节点，如果没有则返回null
     */
    final Node<K,V> removeNode(int hash, Object key, Object value,
                               boolean matchValue, boolean movable) {
        /**
         * TODO:
         *  变量说明:
         *      1.tab: 当前HashMap散列表的临时快照。
         *      2.p: 当前node元素。
         *      3.n: 当前HashMap散列表的长度。
         *      4.index: 当前哈希值在散列表中的索引位置。
         */
        Node<K,V>[] tab; Node<K,V> p; int n, index;
        /**
         * TODO:
         *  条件分析:
         *      1.(tab = table) != null && (n = tab.length) > 0，确保散列表已经初始化并且长度大于0。
         *      2.(p = tab[index = (n - 1) & hash]) != null，首先计算出当前哈希值在散列表中的索引位置，然后获取该位置的第一个节点，并判断第一个节点是否为null。
         */
        if ((tab = table) != null && (n = tab.length) > 0 &&
            (p = tab[index = (n - 1) & hash]) != null) {
            /**
             * TODO:
             *  执行到这里时，说明当前散列表对应桶中有元素存在。
             *  变量说明:
             *      node: 要删除的节点。
             *      e: node的下一个节点。
             */
            Node<K,V> node = null, e; K k; V v;
            // TODO:第一种情况:该if条件结果为true时，表示当前散列表对应桶的第一个节点p存储的元素是当前要删除的元素。
            if (p.hash == hash &&
                ((k = p.key) == key || (key != null && key.equals(k))))
                node = p;
            // TODO:该else if分支结果为true时，表示当前散列表对应桶有多个节点，但是不能判断该桶的结构是正常链表结构，还是树结构。
            else if ((e = p.next) != null) {
                // TODO:第二种情况:该if条件结果为true时，表示当前散列表对应桶是树结构，需要调用TreeNode的getTreeNode方法来获取要删除的节点。
                if (p instanceof TreeNode)
                    node = ((TreeNode<K,V>)p).getTreeNode(hash, key);
                else {
                    // TODO:第三种情况:执行到这里时，说明当前散列表对应桶是正常链表结构，这里的p就是node的前一个节点。
                    do {
                        if (e.hash == hash &&
                            ((k = e.key) == key ||
                             (key != null && key.equals(k)))) {
                            node = e;
                            break;
                        }
                        p = e;
                    } while ((e = e.next) != null);
                }
            }
            // TODO:条件node != null为true时，表示当前散列表对应桶中找到了要删除的节点，该if分支内部块执行删除操作。
            if (node != null && (!matchValue || (v = node.value) == value ||
                                 (value != null && value.equals(v)))) {
                // TODO:第一种情况:如果node是树节点，则调用TreeNode的removeTreeNode方法进行删除操作。
                if (node instanceof TreeNode)
                    ((TreeNode<K,V>)node).removeTreeNode(this, tab, movable);
                // TODO:第二种情况:如果node是对应桶的第一个节点p，则将该桶指针指向node的下一个节点。
                else if (node == p)
                    tab[index] = node.next;
                // TODO:第三种情况:如果node不是对应桶的第一个节点p，则将node的前一个节点p的next指针指向node的下一个节点。
                else
                    p.next = node.next;
                // TODO:因为执行了删除操作，导致HashMap的结构发生了变化，所以需要进行一些后续处理。
                ++modCount;
                --size;
                afterNodeRemoval(node);
                return node;
            }
        }
        return null;
    }

    /**
     * 移除此映射中的所有映射关系。
     * 此调用返回后，映射将为空。
     */
    public void clear() {
        Node<K,V>[] tab;
        modCount++;
        if ((tab = table) != null && size > 0) {
            size = 0;
            for (int i = 0; i < tab.length; ++i)
                tab[i] = null;
        }
    }

    /**
     * 如果此映射将一个或多个键映射到指定的值，则返回 <tt>true</tt>。
     *
     * @param value 要测试在此映射中存在的值
     * @return 如果此映射将一个或多个键映射到指定的值，则返回 <tt>true</tt>
     */
    public boolean containsValue(Object value) {
        Node<K,V>[] tab; V v;
        if ((tab = table) != null && size > 0) {
            for (int i = 0; i < tab.length; ++i) {
                for (Node<K,V> e = tab[i]; e != null; e = e.next) {
                    if ((v = e.value) == value ||
                        (value != null && value.equals(v)))
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * 返回此映射中包含的键的{@link Set}视图。
     * 该集合由映射支持，所以对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作除外），
     * 则迭代的结果是未定义的。该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Set.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作从映射中移除相应的映射。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     *
     * @return 此映射中包含的键的集合视图
     */
    public Set<K> keySet() {
        Set<K> ks = keySet;
        if (ks == null) {
            ks = new KeySet();
            keySet = ks;
        }
        return ks;
    }

    final class KeySet extends AbstractSet<K> {
        public final int size()                 { return size; }
        public final void clear()               { HashMap.this.clear(); }
        public final Iterator<K> iterator()     { return new KeyIterator(); }
        public final boolean contains(Object o) { return containsKey(o); }
        public final boolean remove(Object key) {
            return removeNode(hash(key), key, null, false, true) != null;
        }
        public final Spliterator<K> spliterator() {
            return new KeySpliterator<>(HashMap.this, 0, -1, 0, 0);
        }
        public final void forEach(Consumer<? super K> action) {
            Node<K,V>[] tab;
            if (action == null)
                throw new NullPointerException();
            if (size > 0 && (tab = table) != null) {
                int mc = modCount;
                for (int i = 0; i < tab.length; ++i) {
                    for (Node<K,V> e = tab[i]; e != null; e = e.next)
                        action.accept(e.key);
                }
                if (modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }
    }

    /**
     * 返回此映射中包含的值的{@link Collection}视图。
     * 该集合由映射支持，所以对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作除外），则迭代的结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Collection.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作从映射中移除相应的映射。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     *
     * @return 此映射中包含的值的视图
     */
    public Collection<V> values() {
        Collection<V> vs = values;
        if (vs == null) {
            vs = new Values();
            values = vs;
        }
        return vs;
    }

    final class Values extends AbstractCollection<V> {
        public final int size()                 { return size; }
        public final void clear()               { HashMap.this.clear(); }
        public final Iterator<V> iterator()     { return new ValueIterator(); }
        public final boolean contains(Object o) { return containsValue(o); }
        public final Spliterator<V> spliterator() {
            return new ValueSpliterator<>(HashMap.this, 0, -1, 0, 0);
        }
        public final void forEach(Consumer<? super V> action) {
            Node<K,V>[] tab;
            if (action == null)
                throw new NullPointerException();
            if (size > 0 && (tab = table) != null) {
                int mc = modCount;
                for (int i = 0; i < tab.length; ++i) {
                    for (Node<K,V> e = tab[i]; e != null; e = e.next)
                        action.accept(e.value);
                }
                if (modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }
    }

    /**
     * 返回此映射中包含的映射关系的{@link Set}视图。
     * 该集合由映射支持，所以对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作，或通过迭代器返回的映射条目上的<tt>setValue</tt>操作除外），则迭代的结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Set.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作从映射中移除相应的映射。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     *
     * @return 此映射中包含的映射关系的集合视图
     */
    public Set<Map.Entry<K,V>> entrySet() {
        Set<Map.Entry<K,V>> es;
        return (es = entrySet) == null ? (entrySet = new EntrySet()) : es;
    }

    final class EntrySet extends AbstractSet<Map.Entry<K,V>> {
        public final int size()                 { return size; }
        public final void clear()               { HashMap.this.clear(); }
        public final Iterator<Map.Entry<K,V>> iterator() {
            return new EntryIterator();
        }
        public final boolean contains(Object o) {
            if (!(o instanceof Map.Entry))
                return false;
            Map.Entry<?,?> e = (Map.Entry<?,?>) o;
            Object key = e.getKey();
            Node<K,V> candidate = getNode(hash(key), key);
            return candidate != null && candidate.equals(e);
        }
        public final boolean remove(Object o) {
            if (o instanceof Map.Entry) {
                Map.Entry<?,?> e = (Map.Entry<?,?>) o;
                Object key = e.getKey();
                Object value = e.getValue();
                return removeNode(hash(key), key, value, true, true) != null;
            }
            return false;
        }
        public final Spliterator<Map.Entry<K,V>> spliterator() {
            return new EntrySpliterator<>(HashMap.this, 0, -1, 0, 0);
        }
        public final void forEach(Consumer<? super Map.Entry<K,V>> action) {
            Node<K,V>[] tab;
            if (action == null)
                throw new NullPointerException();
            if (size > 0 && (tab = table) != null) {
                int mc = modCount;
                for (int i = 0; i < tab.length; ++i) {
                    for (Node<K,V> e = tab[i]; e != null; e = e.next)
                        action.accept(e);
                }
                if (modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }
    }

    // Overrides of JDK8 Map extension methods

    @Override
    public V getOrDefault(Object key, V defaultValue) {
        Node<K,V> e;
        return (e = getNode(hash(key), key)) == null ? defaultValue : e.value;
    }

    @Override
    public V putIfAbsent(K key, V value) {
        return putVal(hash(key), key, value, true, true);
    }

    @Override
    public boolean remove(Object key, Object value) {
        return removeNode(hash(key), key, value, true, true) != null;
    }

    @Override
    public boolean replace(K key, V oldValue, V newValue) {
        Node<K,V> e; V v;
        if ((e = getNode(hash(key), key)) != null &&
            ((v = e.value) == oldValue || (v != null && v.equals(oldValue)))) {
            e.value = newValue;
            afterNodeAccess(e);
            return true;
        }
        return false;
    }

    @Override
    public V replace(K key, V value) {
        Node<K,V> e;
        if ((e = getNode(hash(key), key)) != null) {
            V oldValue = e.value;
            e.value = value;
            afterNodeAccess(e);
            return oldValue;
        }
        return null;
    }

    @Override
    public V computeIfAbsent(K key,
                             Function<? super K, ? extends V> mappingFunction) {
        if (mappingFunction == null)
            throw new NullPointerException();
        int hash = hash(key);
        Node<K,V>[] tab; Node<K,V> first; int n, i;
        int binCount = 0;
        TreeNode<K,V> t = null;
        Node<K,V> old = null;
        if (size > threshold || (tab = table) == null ||
            (n = tab.length) == 0)
            n = (tab = resize()).length;
        if ((first = tab[i = (n - 1) & hash]) != null) {
            if (first instanceof TreeNode)
                old = (t = (TreeNode<K,V>)first).getTreeNode(hash, key);
            else {
                Node<K,V> e = first; K k;
                do {
                    if (e.hash == hash &&
                        ((k = e.key) == key || (key != null && key.equals(k)))) {
                        old = e;
                        break;
                    }
                    ++binCount;
                } while ((e = e.next) != null);
            }
            V oldValue;
            if (old != null && (oldValue = old.value) != null) {
                afterNodeAccess(old);
                return oldValue;
            }
        }
        V v = mappingFunction.apply(key);
        if (v == null) {
            return null;
        } else if (old != null) {
            old.value = v;
            afterNodeAccess(old);
            return v;
        }
        else if (t != null)
            t.putTreeVal(this, tab, hash, key, v);
        else {
            tab[i] = newNode(hash, key, v, first);
            if (binCount >= TREEIFY_THRESHOLD - 1)
                treeifyBin(tab, hash);
        }
        ++modCount;
        ++size;
        afterNodeInsertion(true);
        return v;
    }

    public V computeIfPresent(K key,
                              BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        if (remappingFunction == null)
            throw new NullPointerException();
        Node<K,V> e; V oldValue;
        int hash = hash(key);
        if ((e = getNode(hash, key)) != null &&
            (oldValue = e.value) != null) {
            V v = remappingFunction.apply(key, oldValue);
            if (v != null) {
                e.value = v;
                afterNodeAccess(e);
                return v;
            }
            else
                removeNode(hash, key, null, false, true);
        }
        return null;
    }

    @Override
    public V compute(K key,
                     BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        if (remappingFunction == null)
            throw new NullPointerException();
        int hash = hash(key);
        Node<K,V>[] tab; Node<K,V> first; int n, i;
        int binCount = 0;
        TreeNode<K,V> t = null;
        Node<K,V> old = null;
        if (size > threshold || (tab = table) == null ||
            (n = tab.length) == 0)
            n = (tab = resize()).length;
        if ((first = tab[i = (n - 1) & hash]) != null) {
            if (first instanceof TreeNode)
                old = (t = (TreeNode<K,V>)first).getTreeNode(hash, key);
            else {
                Node<K,V> e = first; K k;
                do {
                    if (e.hash == hash &&
                        ((k = e.key) == key || (key != null && key.equals(k)))) {
                        old = e;
                        break;
                    }
                    ++binCount;
                } while ((e = e.next) != null);
            }
        }
        V oldValue = (old == null) ? null : old.value;
        V v = remappingFunction.apply(key, oldValue);
        if (old != null) {
            if (v != null) {
                old.value = v;
                afterNodeAccess(old);
            }
            else
                removeNode(hash, key, null, false, true);
        }
        else if (v != null) {
            if (t != null)
                t.putTreeVal(this, tab, hash, key, v);
            else {
                tab[i] = newNode(hash, key, v, first);
                if (binCount >= TREEIFY_THRESHOLD - 1)
                    treeifyBin(tab, hash);
            }
            ++modCount;
            ++size;
            afterNodeInsertion(true);
        }
        return v;
    }

    @Override
    public V merge(K key, V value,
                   BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        if (value == null)
            throw new NullPointerException();
        if (remappingFunction == null)
            throw new NullPointerException();
        int hash = hash(key);
        Node<K,V>[] tab; Node<K,V> first; int n, i;
        int binCount = 0;
        TreeNode<K,V> t = null;
        Node<K,V> old = null;
        if (size > threshold || (tab = table) == null ||
            (n = tab.length) == 0)
            n = (tab = resize()).length;
        if ((first = tab[i = (n - 1) & hash]) != null) {
            if (first instanceof TreeNode)
                old = (t = (TreeNode<K,V>)first).getTreeNode(hash, key);
            else {
                Node<K,V> e = first; K k;
                do {
                    if (e.hash == hash &&
                        ((k = e.key) == key || (key != null && key.equals(k)))) {
                        old = e;
                        break;
                    }
                    ++binCount;
                } while ((e = e.next) != null);
            }
        }
        if (old != null) {
            V v;
            if (old.value != null)
                v = remappingFunction.apply(old.value, value);
            else
                v = value;
            if (v != null) {
                old.value = v;
                afterNodeAccess(old);
            }
            else
                removeNode(hash, key, null, false, true);
            return v;
        }
        if (value != null) {
            if (t != null)
                t.putTreeVal(this, tab, hash, key, value);
            else {
                tab[i] = newNode(hash, key, value, first);
                if (binCount >= TREEIFY_THRESHOLD - 1)
                    treeifyBin(tab, hash);
            }
            ++modCount;
            ++size;
            afterNodeInsertion(true);
        }
        return value;
    }

    @Override
    public void forEach(BiConsumer<? super K, ? super V> action) {
        Node<K,V>[] tab;
        if (action == null)
            throw new NullPointerException();
        if (size > 0 && (tab = table) != null) {
            int mc = modCount;
            for (int i = 0; i < tab.length; ++i) {
                for (Node<K,V> e = tab[i]; e != null; e = e.next)
                    action.accept(e.key, e.value);
            }
            if (modCount != mc)
                throw new ConcurrentModificationException();
        }
    }

    @Override
    public void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        Node<K,V>[] tab;
        if (function == null)
            throw new NullPointerException();
        if (size > 0 && (tab = table) != null) {
            int mc = modCount;
            for (int i = 0; i < tab.length; ++i) {
                for (Node<K,V> e = tab[i]; e != null; e = e.next) {
                    e.value = function.apply(e.key, e.value);
                }
            }
            if (modCount != mc)
                throw new ConcurrentModificationException();
        }
    }

    /* ------------------------------------------------------------ */
    // Cloning and serialization

    /**
     * 返回这个 <tt>HashMap</tt> 实例的浅拷贝：键和值本身不会被克隆。
     *
     * @return 此映射的浅拷贝
     */
    @SuppressWarnings("unchecked")
    @Override
    public Object clone() {
        HashMap<K,V> result;
        try {
            result = (HashMap<K,V>)super.clone();
        } catch (CloneNotSupportedException e) {
            // this shouldn't happen, since we are Cloneable
            throw new InternalError(e);
        }
        result.reinitialize();
        result.putMapEntries(this, false);
        return result;
    }

    // These methods are also used when serializing HashSets
    final float loadFactor() { return loadFactor; }
    final int capacity() {
        return (table != null) ? table.length :
            (threshold > 0) ? threshold :
            DEFAULT_INITIAL_CAPACITY;
    }

    /**
     * 将 <tt>HashMap</tt> 实例的状态保存到流中（即，序列化它）。
     *
     * @serialData HashMap 的<i>容量</i>（桶数组的长度）首先被输出（int 类型），
     *             然后是<i>大小</i>（int 类型，键值映射的数量），
     *             接着是每个键值映射的键（Object）和值（Object）。
     *             键值映射的输出顺序不确定。
     */
    private void writeObject(java.io.ObjectOutputStream s)
        throws IOException {
        int buckets = capacity();
        // Write out the threshold, loadfactor, and any hidden stuff
        s.defaultWriteObject();
        s.writeInt(buckets);
        s.writeInt(size);
        internalWriteEntries(s);
    }

    /**
     * 从流中重构此映射（即，反序列化它）。
     * @param s 流
     * @throws ClassNotFoundException 如果找不到序列化对象的类
     *
     * @throws IOException 如果发生I/O错误
     */
    private void readObject(ObjectInputStream s)
        throws IOException, ClassNotFoundException {

        ObjectInputStream.GetField fields = s.readFields();

        // Read loadFactor (ignore threshold)
        float lf = fields.get("loadFactor", 0.75f);
        if (lf <= 0 || Float.isNaN(lf))
            throw new InvalidObjectException("Illegal load factor: " + lf);

        lf = Math.min(Math.max(0.25f, lf), 4.0f);
        HashMap.UnsafeHolder.putLoadFactor(this, lf);

        reinitialize();

        s.readInt();                // Read and ignore number of buckets
        int mappings = s.readInt(); // Read number of mappings (size)
        if (mappings < 0) {
            throw new InvalidObjectException("Illegal mappings count: " + mappings);
        } else if (mappings == 0) {
            // use defaults
        } else if (mappings > 0) {
            float fc = (float)mappings / lf + 1.0f;
            int cap = ((fc < DEFAULT_INITIAL_CAPACITY) ?
                       DEFAULT_INITIAL_CAPACITY :
                       (fc >= MAXIMUM_CAPACITY) ?
                       MAXIMUM_CAPACITY :
                       tableSizeFor((int)fc));
            float ft = (float)cap * lf;
            threshold = ((cap < MAXIMUM_CAPACITY && ft < MAXIMUM_CAPACITY) ?
                         (int)ft : Integer.MAX_VALUE);

            // Check Map.Entry[].class since it's the nearest public type to
            // what we're actually creating.
            SharedSecrets.getJavaOISAccess().checkArray(s, Map.Entry[].class, cap);
            @SuppressWarnings({"rawtypes","unchecked"})
            Node<K,V>[] tab = (Node<K,V>[])new Node[cap];
            table = tab;

            // Read the keys and values, and put the mappings in the HashMap
            for (int i = 0; i < mappings; i++) {
                @SuppressWarnings("unchecked")
                    K key = (K) s.readObject();
                @SuppressWarnings("unchecked")
                    V value = (V) s.readObject();
                putVal(hash(key), key, value, false, false);
            }
        }
    }

    // Support for resetting final field during deserializing
    private static final class UnsafeHolder {
        private UnsafeHolder() { throw new InternalError(); }
        private static final sun.misc.Unsafe unsafe
                = sun.misc.Unsafe.getUnsafe();
        private static final long LF_OFFSET;
        static {
            try {
                LF_OFFSET = unsafe.objectFieldOffset(HashMap.class.getDeclaredField("loadFactor"));
            } catch (NoSuchFieldException e) {
                throw new InternalError();
            }
        }
        static void putLoadFactor(HashMap<?, ?> map, float lf) {
            unsafe.putFloat(map, LF_OFFSET, lf);
        }
    }

    /* ------------------------------------------------------------ */
    // iterators

    abstract class HashIterator {
        Node<K,V> next;        // next entry to return
        Node<K,V> current;     // current entry
        int expectedModCount;  // for fast-fail
        int index;             // current slot

        HashIterator() {
            expectedModCount = modCount;
            Node<K,V>[] t = table;
            current = next = null;
            index = 0;
            if (t != null && size > 0) { // advance to first entry
                do {} while (index < t.length && (next = t[index++]) == null);
            }
        }

        public final boolean hasNext() {
            return next != null;
        }

        final Node<K,V> nextNode() {
            Node<K,V>[] t;
            Node<K,V> e = next;
            if (modCount != expectedModCount)
                throw new ConcurrentModificationException();
            if (e == null)
                throw new NoSuchElementException();
            if ((next = (current = e).next) == null && (t = table) != null) {
                do {} while (index < t.length && (next = t[index++]) == null);
            }
            return e;
        }

        public final void remove() {
            Node<K,V> p = current;
            if (p == null)
                throw new IllegalStateException();
            if (modCount != expectedModCount)
                throw new ConcurrentModificationException();
            current = null;
            K key = p.key;
            removeNode(hash(key), key, null, false, false);
            expectedModCount = modCount;
        }
    }

    final class KeyIterator extends HashIterator
        implements Iterator<K> {
        public final K next() { return nextNode().key; }
    }

    final class ValueIterator extends HashIterator
        implements Iterator<V> {
        public final V next() { return nextNode().value; }
    }

    final class EntryIterator extends HashIterator
        implements Iterator<Map.Entry<K,V>> {
        public final Map.Entry<K,V> next() { return nextNode(); }
    }

    /* ------------------------------------------------------------ */
    // spliterators

    static class HashMapSpliterator<K,V> {
        final HashMap<K,V> map;
        Node<K,V> current;          // current node
        int index;                  // current index, modified on advance/split
        int fence;                  // one past last index
        int est;                    // size estimate
        int expectedModCount;       // for comodification checks

        HashMapSpliterator(HashMap<K,V> m, int origin,
                           int fence, int est,
                           int expectedModCount) {
            this.map = m;
            this.index = origin;
            this.fence = fence;
            this.est = est;
            this.expectedModCount = expectedModCount;
        }

        final int getFence() { // initialize fence and size on first use
            int hi;
            if ((hi = fence) < 0) {
                HashMap<K,V> m = map;
                est = m.size;
                expectedModCount = m.modCount;
                Node<K,V>[] tab = m.table;
                hi = fence = (tab == null) ? 0 : tab.length;
            }
            return hi;
        }

        public final long estimateSize() {
            getFence(); // force init
            return (long) est;
        }
    }

    static final class KeySpliterator<K,V>
        extends HashMapSpliterator<K,V>
        implements Spliterator<K> {
        KeySpliterator(HashMap<K,V> m, int origin, int fence, int est,
                       int expectedModCount) {
            super(m, origin, fence, est, expectedModCount);
        }

        public KeySpliterator<K,V> trySplit() {
            int hi = getFence(), lo = index, mid = (lo + hi) >>> 1;
            return (lo >= mid || current != null) ? null :
                new KeySpliterator<>(map, lo, index = mid, est >>>= 1,
                                        expectedModCount);
        }

        public void forEachRemaining(Consumer<? super K> action) {
            int i, hi, mc;
            if (action == null)
                throw new NullPointerException();
            HashMap<K,V> m = map;
            Node<K,V>[] tab = m.table;
            if ((hi = fence) < 0) {
                mc = expectedModCount = m.modCount;
                hi = fence = (tab == null) ? 0 : tab.length;
            }
            else
                mc = expectedModCount;
            if (tab != null && tab.length >= hi &&
                (i = index) >= 0 && (i < (index = hi) || current != null)) {
                Node<K,V> p = current;
                current = null;
                do {
                    if (p == null)
                        p = tab[i++];
                    else {
                        action.accept(p.key);
                        p = p.next;
                    }
                } while (p != null || i < hi);
                if (m.modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }

        public boolean tryAdvance(Consumer<? super K> action) {
            int hi;
            if (action == null)
                throw new NullPointerException();
            Node<K,V>[] tab = map.table;
            if (tab != null && tab.length >= (hi = getFence()) && index >= 0) {
                while (current != null || index < hi) {
                    if (current == null)
                        current = tab[index++];
                    else {
                        K k = current.key;
                        current = current.next;
                        action.accept(k);
                        if (map.modCount != expectedModCount)
                            throw new ConcurrentModificationException();
                        return true;
                    }
                }
            }
            return false;
        }

        public int characteristics() {
            return (fence < 0 || est == map.size ? Spliterator.SIZED : 0) |
                Spliterator.DISTINCT;
        }
    }

    static final class ValueSpliterator<K,V>
        extends HashMapSpliterator<K,V>
        implements Spliterator<V> {
        ValueSpliterator(HashMap<K,V> m, int origin, int fence, int est,
                         int expectedModCount) {
            super(m, origin, fence, est, expectedModCount);
        }

        public ValueSpliterator<K,V> trySplit() {
            int hi = getFence(), lo = index, mid = (lo + hi) >>> 1;
            return (lo >= mid || current != null) ? null :
                new ValueSpliterator<>(map, lo, index = mid, est >>>= 1,
                                          expectedModCount);
        }

        public void forEachRemaining(Consumer<? super V> action) {
            int i, hi, mc;
            if (action == null)
                throw new NullPointerException();
            HashMap<K,V> m = map;
            Node<K,V>[] tab = m.table;
            if ((hi = fence) < 0) {
                mc = expectedModCount = m.modCount;
                hi = fence = (tab == null) ? 0 : tab.length;
            }
            else
                mc = expectedModCount;
            if (tab != null && tab.length >= hi &&
                (i = index) >= 0 && (i < (index = hi) || current != null)) {
                Node<K,V> p = current;
                current = null;
                do {
                    if (p == null)
                        p = tab[i++];
                    else {
                        action.accept(p.value);
                        p = p.next;
                    }
                } while (p != null || i < hi);
                if (m.modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }

        public boolean tryAdvance(Consumer<? super V> action) {
            int hi;
            if (action == null)
                throw new NullPointerException();
            Node<K,V>[] tab = map.table;
            if (tab != null && tab.length >= (hi = getFence()) && index >= 0) {
                while (current != null || index < hi) {
                    if (current == null)
                        current = tab[index++];
                    else {
                        V v = current.value;
                        current = current.next;
                        action.accept(v);
                        if (map.modCount != expectedModCount)
                            throw new ConcurrentModificationException();
                        return true;
                    }
                }
            }
            return false;
        }

        public int characteristics() {
            return (fence < 0 || est == map.size ? Spliterator.SIZED : 0);
        }
    }

    static final class EntrySpliterator<K,V>
        extends HashMapSpliterator<K,V>
        implements Spliterator<Map.Entry<K,V>> {
        EntrySpliterator(HashMap<K,V> m, int origin, int fence, int est,
                         int expectedModCount) {
            super(m, origin, fence, est, expectedModCount);
        }

        public EntrySpliterator<K,V> trySplit() {
            int hi = getFence(), lo = index, mid = (lo + hi) >>> 1;
            return (lo >= mid || current != null) ? null :
                new EntrySpliterator<>(map, lo, index = mid, est >>>= 1,
                                          expectedModCount);
        }

        public void forEachRemaining(Consumer<? super Map.Entry<K,V>> action) {
            int i, hi, mc;
            if (action == null)
                throw new NullPointerException();
            HashMap<K,V> m = map;
            Node<K,V>[] tab = m.table;
            if ((hi = fence) < 0) {
                mc = expectedModCount = m.modCount;
                hi = fence = (tab == null) ? 0 : tab.length;
            }
            else
                mc = expectedModCount;
            if (tab != null && tab.length >= hi &&
                (i = index) >= 0 && (i < (index = hi) || current != null)) {
                Node<K,V> p = current;
                current = null;
                do {
                    if (p == null)
                        p = tab[i++];
                    else {
                        action.accept(p);
                        p = p.next;
                    }
                } while (p != null || i < hi);
                if (m.modCount != mc)
                    throw new ConcurrentModificationException();
            }
        }

        public boolean tryAdvance(Consumer<? super Map.Entry<K,V>> action) {
            int hi;
            if (action == null)
                throw new NullPointerException();
            Node<K,V>[] tab = map.table;
            if (tab != null && tab.length >= (hi = getFence()) && index >= 0) {
                while (current != null || index < hi) {
                    if (current == null)
                        current = tab[index++];
                    else {
                        Node<K,V> e = current;
                        current = current.next;
                        action.accept(e);
                        if (map.modCount != expectedModCount)
                            throw new ConcurrentModificationException();
                        return true;
                    }
                }
            }
            return false;
        }

        public int characteristics() {
            return (fence < 0 || est == map.size ? Spliterator.SIZED : 0) |
                Spliterator.DISTINCT;
        }
    }

    /* ------------------------------------------------------------ */
    // LinkedHashMap support


    /*
     * 以下包级保护的方法设计为由LinkedHashMap重写，
     * 但不应被任何其他子类重写。
     * 几乎所有其他内部方法也是包级保护的
     * 但被声明为final，因此可以被LinkedHashMap、视图
     * 类和HashSet使用。
     */

    // 创建一个常规（非树）节点
    Node<K,V> newNode(int hash, K key, V value, Node<K,V> next) {
        return new Node<>(hash, key, value, next);
    }

    // 用于将TreeNodes转换为普通节点
    Node<K,V> replacementNode(Node<K,V> p, Node<K,V> next) {
        return new Node<>(p.hash, p.key, p.value, next);
    }

    // 树型桶节点
    TreeNode<K,V> newTreeNode(int hash, K key, V value, Node<K,V> next) {
        return new TreeNode<>(hash, key, value, next);
    }

    // 用于树化操作
    TreeNode<K,V> replacementTreeNode(Node<K,V> p, Node<K,V> next) {
        return new TreeNode<>(p.hash, p.key, p.value, next);
    }

    /**
     * 重置为初始默认状态。由clone和readObject方法调用。
     */
    void reinitialize() {
        table = null;
        entrySet = null;
        keySet = null;
        values = null;
        modCount = 0;
        threshold = 0;
        size = 0;
    }

    // 回调以允许LinkedHashMap的后续操作
    void afterNodeAccess(Node<K,V> p) { }
    void afterNodeInsertion(boolean evict) { }
    void afterNodeRemoval(Node<K,V> p) { }

    // 仅由writeObject调用，以确保兼容的排序。
    void internalWriteEntries(java.io.ObjectOutputStream s) throws IOException {
        Node<K,V>[] tab;
        if (size > 0 && (tab = table) != null) {
            for (int i = 0; i < tab.length; ++i) {
                for (Node<K,V> e = tab[i]; e != null; e = e.next) {
                    s.writeObject(e.key);
                    s.writeObject(e.value);
                }
            }
        }
    }

    /* ------------------------------------------------------------ */
    // Tree bins

    /**
     * 树形桶的条目。
     * 继承自LinkedHashMap.Entry（后者又继承了Node），因此可以用作常规节点或链接节点的扩展。
     */
    static final class TreeNode<K,V> extends LinkedHashMap.Entry<K,V> {
        TreeNode<K,V> parent;  // red-black tree links
        TreeNode<K,V> left;
        TreeNode<K,V> right;
        TreeNode<K,V> prev;    // needed to unlink next upon deletion
        boolean red;
        TreeNode(int hash, K key, V val, Node<K,V> next) {
            super(hash, key, val, next);
        }

        /**
         * 返回包含此节点的树的根节点。
         */
        final TreeNode<K,V> root() {
            for (TreeNode<K,V> r = this, p;;) {
                if ((p = r.parent) == null)
                    return r;
                r = p;
            }
        }

        /**
         * 确保给定的根节点是其桶中的第一个节点。
         */
        static <K,V> void moveRootToFront(Node<K,V>[] tab, TreeNode<K,V> root) {
            int n;
            if (root != null && tab != null && (n = tab.length) > 0) {
                int index = (n - 1) & root.hash;
                TreeNode<K,V> first = (TreeNode<K,V>)tab[index];
                if (root != first) {
                    Node<K,V> rn;
                    tab[index] = root;
                    TreeNode<K,V> rp = root.prev;
                    if ((rn = root.next) != null)
                        ((TreeNode<K,V>)rn).prev = rp;
                    if (rp != null)
                        rp.next = rn;
                    if (first != null)
                        first.prev = root;
                    root.next = first;
                    root.prev = null;
                }
                assert checkInvariants(root);
            }
        }

        /**
         * 从根节点p开始查找具有给定哈希值和键的节点。
         * kc参数在首次比较键时缓存comparableClassFor(key)的结果。
         */
        final TreeNode<K,V> find(int h, Object k, Class<?> kc) {
            TreeNode<K,V> p = this;
            do {
                int ph, dir; K pk;
                TreeNode<K,V> pl = p.left, pr = p.right, q;
                if ((ph = p.hash) > h)
                    p = pl;
                else if (ph < h)
                    p = pr;
                else if ((pk = p.key) == k || (k != null && k.equals(pk)))
                    return p;
                else if (pl == null)
                    p = pr;
                else if (pr == null)
                    p = pl;
                else if ((kc != null ||
                          (kc = comparableClassFor(k)) != null) &&
                         (dir = compareComparables(kc, k, pk)) != 0)
                    p = (dir < 0) ? pl : pr;
                else if ((q = pr.find(h, k, kc)) != null)
                    return q;
                else
                    p = pl;
            } while (p != null);
            return null;
        }

        /**
         * 为根节点调用find方法。
         */
        final TreeNode<K,V> getTreeNode(int h, Object k) {
            return ((parent != null) ? root() : this).find(h, k, null);
        }

        /**
         * 用于在相等的哈希码和不可比较对象的情况下对插入进行排序的决胜工具。
         * 我们不需要完全排序，只需要一个一致的插入规则来维持重新平衡时的等价性。
         * 比必要程度更深入的决胜处理可以简化一些测试工作。
         */
        static int tieBreakOrder(Object a, Object b) {
            int d;
            if (a == null || b == null ||
                (d = a.getClass().getName().
                 compareTo(b.getClass().getName())) == 0)
                d = (System.identityHashCode(a) <= System.identityHashCode(b) ?
                     -1 : 1);
            return d;
        }

        /**
         * 从此节点开始，将链接的节点形成一棵树。
         */
        final void treeify(Node<K,V>[] tab) {
            TreeNode<K,V> root = null;
            for (TreeNode<K,V> x = this, next; x != null; x = next) {
                next = (TreeNode<K,V>)x.next;
                x.left = x.right = null;
                if (root == null) {
                    x.parent = null;
                    x.red = false;
                    root = x;
                }
                else {
                    K k = x.key;
                    int h = x.hash;
                    Class<?> kc = null;
                    for (TreeNode<K,V> p = root;;) {
                        int dir, ph;
                        K pk = p.key;
                        if ((ph = p.hash) > h)
                            dir = -1;
                        else if (ph < h)
                            dir = 1;
                        else if ((kc == null &&
                                  (kc = comparableClassFor(k)) == null) ||
                                 (dir = compareComparables(kc, k, pk)) == 0)
                            dir = tieBreakOrder(k, pk);

                        TreeNode<K,V> xp = p;
                        if ((p = (dir <= 0) ? p.left : p.right) == null) {
                            x.parent = xp;
                            if (dir <= 0)
                                xp.left = x;
                            else
                                xp.right = x;
                            root = balanceInsertion(root, x);
                            break;
                        }
                    }
                }
            }
            moveRootToFront(tab, root);
        }

        /**
         * 返回用于替换从此节点链接的非树节点列表。
         */
        final Node<K,V> untreeify(HashMap<K,V> map) {
            Node<K,V> hd = null, tl = null;
            for (Node<K,V> q = this; q != null; q = q.next) {
                Node<K,V> p = map.replacementNode(q, null);
                if (tl == null)
                    hd = p;
                else
                    tl.next = p;
                tl = p;
            }
            return hd;
        }

        /**
         * putVal的树形版本。
         */
        final TreeNode<K,V> putTreeVal(HashMap<K,V> map, Node<K,V>[] tab,
                                       int h, K k, V v) {
            Class<?> kc = null;
            boolean searched = false;
            TreeNode<K,V> root = (parent != null) ? root() : this;
            for (TreeNode<K,V> p = root;;) {
                int dir, ph; K pk;
                if ((ph = p.hash) > h)
                    dir = -1;
                else if (ph < h)
                    dir = 1;
                else if ((pk = p.key) == k || (k != null && k.equals(pk)))
                    return p;
                else if ((kc == null &&
                          (kc = comparableClassFor(k)) == null) ||
                         (dir = compareComparables(kc, k, pk)) == 0) {
                    if (!searched) {
                        TreeNode<K,V> q, ch;
                        searched = true;
                        if (((ch = p.left) != null &&
                             (q = ch.find(h, k, kc)) != null) ||
                            ((ch = p.right) != null &&
                             (q = ch.find(h, k, kc)) != null))
                            return q;
                    }
                    dir = tieBreakOrder(k, pk);
                }

                TreeNode<K,V> xp = p;
                if ((p = (dir <= 0) ? p.left : p.right) == null) {
                    Node<K,V> xpn = xp.next;
                    TreeNode<K,V> x = map.newTreeNode(h, k, v, xpn);
                    if (dir <= 0)
                        xp.left = x;
                    else
                        xp.right = x;
                    xp.next = x;
                    x.parent = x.prev = xp;
                    if (xpn != null)
                        ((TreeNode<K,V>)xpn).prev = x;
                    moveRootToFront(tab, balanceInsertion(root, x));
                    return null;
                }
            }
        }

        /**
         * 移除给定的节点，该节点在调用此方法前必须存在。
         * 这比典型的红黑树删除代码更复杂，因为我们不能将内部节点的内容与叶子节点后继节点交换，
         * 因为后继节点被"next"指针固定，这些指针在遍历过程中可以独立访问。
         * 所以我们交换树的链接关系。
         * 如果当前树的节点数看起来太少，该桶会被转换回普通桶。（
         * 触发测试的节点数在2到6之间，取决于树的结构）。
         */
        final void removeTreeNode(HashMap<K,V> map, Node<K,V>[] tab,
                                  boolean movable) {
            int n;
            if (tab == null || (n = tab.length) == 0)
                return;
            int index = (n - 1) & hash;
            TreeNode<K,V> first = (TreeNode<K,V>)tab[index], root = first, rl;
            TreeNode<K,V> succ = (TreeNode<K,V>)next, pred = prev;
            if (pred == null)
                tab[index] = first = succ;
            else
                pred.next = succ;
            if (succ != null)
                succ.prev = pred;
            if (first == null)
                return;
            if (root.parent != null)
                root = root.root();
            if (root == null
                || (movable
                    && (root.right == null
                        || (rl = root.left) == null
                        || rl.left == null))) {
                tab[index] = first.untreeify(map);  // too small
                return;
            }
            TreeNode<K,V> p = this, pl = left, pr = right, replacement;
            if (pl != null && pr != null) {
                TreeNode<K,V> s = pr, sl;
                while ((sl = s.left) != null) // find successor
                    s = sl;
                boolean c = s.red; s.red = p.red; p.red = c; // swap colors
                TreeNode<K,V> sr = s.right;
                TreeNode<K,V> pp = p.parent;
                if (s == pr) { // p was s's direct parent
                    p.parent = s;
                    s.right = p;
                }
                else {
                    TreeNode<K,V> sp = s.parent;
                    if ((p.parent = sp) != null) {
                        if (s == sp.left)
                            sp.left = p;
                        else
                            sp.right = p;
                    }
                    if ((s.right = pr) != null)
                        pr.parent = s;
                }
                p.left = null;
                if ((p.right = sr) != null)
                    sr.parent = p;
                if ((s.left = pl) != null)
                    pl.parent = s;
                if ((s.parent = pp) == null)
                    root = s;
                else if (p == pp.left)
                    pp.left = s;
                else
                    pp.right = s;
                if (sr != null)
                    replacement = sr;
                else
                    replacement = p;
            }
            else if (pl != null)
                replacement = pl;
            else if (pr != null)
                replacement = pr;
            else
                replacement = p;
            if (replacement != p) {
                TreeNode<K,V> pp = replacement.parent = p.parent;
                if (pp == null)
                    root = replacement;
                else if (p == pp.left)
                    pp.left = replacement;
                else
                    pp.right = replacement;
                p.left = p.right = p.parent = null;
            }

            TreeNode<K,V> r = p.red ? root : balanceDeletion(root, replacement);

            if (replacement == p) {  // detach
                TreeNode<K,V> pp = p.parent;
                p.parent = null;
                if (pp != null) {
                    if (p == pp.left)
                        pp.left = null;
                    else if (p == pp.right)
                        pp.right = null;
                }
            }
            if (movable)
                moveRootToFront(tab, r);
        }

        /**
         * 将树桶中的节点分割为较低和较高的树桶，或者如果现在太小则取消树化。
         * 仅从resize方法调用；参见上面关于分割位和索引的讨论。
         *
         * @param map 映射
         * @param tab 记录桶头的表
         * @param index 要分割的表的索引
         * @param bit 要分割的哈希位
         */
        final void split(HashMap<K,V> map, Node<K,V>[] tab, int index, int bit) {
            TreeNode<K,V> b = this;
            // Relink into lo and hi lists, preserving order
            TreeNode<K,V> loHead = null, loTail = null;
            TreeNode<K,V> hiHead = null, hiTail = null;
            int lc = 0, hc = 0;
            for (TreeNode<K,V> e = b, next; e != null; e = next) {
                next = (TreeNode<K,V>)e.next;
                e.next = null;
                if ((e.hash & bit) == 0) {
                    if ((e.prev = loTail) == null)
                        loHead = e;
                    else
                        loTail.next = e;
                    loTail = e;
                    ++lc;
                }
                else {
                    if ((e.prev = hiTail) == null)
                        hiHead = e;
                    else
                        hiTail.next = e;
                    hiTail = e;
                    ++hc;
                }
            }

            if (loHead != null) {
                if (lc <= UNTREEIFY_THRESHOLD)
                    tab[index] = loHead.untreeify(map);
                else {
                    tab[index] = loHead;
                    if (hiHead != null) // (else is already treeified)
                        loHead.treeify(tab);
                }
            }
            if (hiHead != null) {
                if (hc <= UNTREEIFY_THRESHOLD)
                    tab[index + bit] = hiHead.untreeify(map);
                else {
                    tab[index + bit] = hiHead;
                    if (loHead != null)
                        hiHead.treeify(tab);
                }
            }
        }

        /* ------------------------------------------------------------ */
        // Red-black tree methods, all adapted from CLR

        static <K,V> TreeNode<K,V> rotateLeft(TreeNode<K,V> root,
                                              TreeNode<K,V> p) {
            TreeNode<K,V> r, pp, rl;
            if (p != null && (r = p.right) != null) {
                if ((rl = p.right = r.left) != null)
                    rl.parent = p;
                if ((pp = r.parent = p.parent) == null)
                    (root = r).red = false;
                else if (pp.left == p)
                    pp.left = r;
                else
                    pp.right = r;
                r.left = p;
                p.parent = r;
            }
            return root;
        }

        static <K,V> TreeNode<K,V> rotateRight(TreeNode<K,V> root,
                                               TreeNode<K,V> p) {
            TreeNode<K,V> l, pp, lr;
            if (p != null && (l = p.left) != null) {
                if ((lr = p.left = l.right) != null)
                    lr.parent = p;
                if ((pp = l.parent = p.parent) == null)
                    (root = l).red = false;
                else if (pp.right == p)
                    pp.right = l;
                else
                    pp.left = l;
                l.right = p;
                p.parent = l;
            }
            return root;
        }

        static <K,V> TreeNode<K,V> balanceInsertion(TreeNode<K,V> root,
                                                    TreeNode<K,V> x) {
            x.red = true;
            for (TreeNode<K,V> xp, xpp, xppl, xppr;;) {
                if ((xp = x.parent) == null) {
                    x.red = false;
                    return x;
                }
                else if (!xp.red || (xpp = xp.parent) == null)
                    return root;
                if (xp == (xppl = xpp.left)) {
                    if ((xppr = xpp.right) != null && xppr.red) {
                        xppr.red = false;
                        xp.red = false;
                        xpp.red = true;
                        x = xpp;
                    }
                    else {
                        if (x == xp.right) {
                            root = rotateLeft(root, x = xp);
                            xpp = (xp = x.parent) == null ? null : xp.parent;
                        }
                        if (xp != null) {
                            xp.red = false;
                            if (xpp != null) {
                                xpp.red = true;
                                root = rotateRight(root, xpp);
                            }
                        }
                    }
                }
                else {
                    if (xppl != null && xppl.red) {
                        xppl.red = false;
                        xp.red = false;
                        xpp.red = true;
                        x = xpp;
                    }
                    else {
                        if (x == xp.left) {
                            root = rotateRight(root, x = xp);
                            xpp = (xp = x.parent) == null ? null : xp.parent;
                        }
                        if (xp != null) {
                            xp.red = false;
                            if (xpp != null) {
                                xpp.red = true;
                                root = rotateLeft(root, xpp);
                            }
                        }
                    }
                }
            }
        }

        static <K,V> TreeNode<K,V> balanceDeletion(TreeNode<K,V> root,
                                                   TreeNode<K,V> x) {
            for (TreeNode<K,V> xp, xpl, xpr;;) {
                if (x == null || x == root)
                    return root;
                else if ((xp = x.parent) == null) {
                    x.red = false;
                    return x;
                }
                else if (x.red) {
                    x.red = false;
                    return root;
                }
                else if ((xpl = xp.left) == x) {
                    if ((xpr = xp.right) != null && xpr.red) {
                        xpr.red = false;
                        xp.red = true;
                        root = rotateLeft(root, xp);
                        xpr = (xp = x.parent) == null ? null : xp.right;
                    }
                    if (xpr == null)
                        x = xp;
                    else {
                        TreeNode<K,V> sl = xpr.left, sr = xpr.right;
                        if ((sr == null || !sr.red) &&
                            (sl == null || !sl.red)) {
                            xpr.red = true;
                            x = xp;
                        }
                        else {
                            if (sr == null || !sr.red) {
                                if (sl != null)
                                    sl.red = false;
                                xpr.red = true;
                                root = rotateRight(root, xpr);
                                xpr = (xp = x.parent) == null ?
                                    null : xp.right;
                            }
                            if (xpr != null) {
                                xpr.red = (xp == null) ? false : xp.red;
                                if ((sr = xpr.right) != null)
                                    sr.red = false;
                            }
                            if (xp != null) {
                                xp.red = false;
                                root = rotateLeft(root, xp);
                            }
                            x = root;
                        }
                    }
                }
                else { // symmetric
                    if (xpl != null && xpl.red) {
                        xpl.red = false;
                        xp.red = true;
                        root = rotateRight(root, xp);
                        xpl = (xp = x.parent) == null ? null : xp.left;
                    }
                    if (xpl == null)
                        x = xp;
                    else {
                        TreeNode<K,V> sl = xpl.left, sr = xpl.right;
                        if ((sl == null || !sl.red) &&
                            (sr == null || !sr.red)) {
                            xpl.red = true;
                            x = xp;
                        }
                        else {
                            if (sl == null || !sl.red) {
                                if (sr != null)
                                    sr.red = false;
                                xpl.red = true;
                                root = rotateLeft(root, xpl);
                                xpl = (xp = x.parent) == null ?
                                    null : xp.left;
                            }
                            if (xpl != null) {
                                xpl.red = (xp == null) ? false : xp.red;
                                if ((sl = xpl.left) != null)
                                    sl.red = false;
                            }
                            if (xp != null) {
                                xp.red = false;
                                root = rotateRight(root, xp);
                            }
                            x = root;
                        }
                    }
                }
            }
        }

        /**
         * 递归不变性检查
         */
        static <K,V> boolean checkInvariants(TreeNode<K,V> t) {
            TreeNode<K,V> tp = t.parent, tl = t.left, tr = t.right,
                tb = t.prev, tn = (TreeNode<K,V>)t.next;
            if (tb != null && tb.next != t)
                return false;
            if (tn != null && tn.prev != t)
                return false;
            if (tp != null && t != tp.left && t != tp.right)
                return false;
            if (tl != null && (tl.parent != t || tl.hash > t.hash))
                return false;
            if (tr != null && (tr.parent != t || tr.hash < t.hash))
                return false;
            if (t.red && tl != null && tl.red && tr != null && tr.red)
                return false;
            if (tl != null && !checkInvariants(tl))
                return false;
            if (tr != null && !checkInvariants(tr))
                return false;
            return true;
        }
    }

}
