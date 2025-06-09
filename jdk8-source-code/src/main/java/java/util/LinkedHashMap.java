/*
 * Copyright (c) 1997, 2013, Oracle and/or its affiliates. All rights reserved.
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

import java.util.function.Consumer;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.io.IOException;

/**
 * <p>Map接口的哈希表和链表实现，具有可预测的迭代顺序。
 * 这个实现与<tt>HashMap</tt>的不同之处在于它维护了一个贯穿所有条目的双向链表。
 * 这个链表定义了迭代顺序，通常是键插入到映射中的顺序(<i>插入顺序</i>)。
 * 注意，如果一个键被<i>重新插入</i>到映射中，插入顺序不会受到影响。
 * (当<tt>m.containsKey(k)</tt>在调用前返回<tt>true</tt>时，
 * 调用<tt>m.put(k, v)</tt>会使键<tt>k</tt>重新插入到映射<tt>m</tt>中。)
 *
 * <p>这个实现使其客户端免于由{@link HashMap}（和{@link Hashtable}）提供的不确定的、通常混乱的排序，且不会产生与{@link TreeMap}相关的增加成本。
 * 它可用于生成与原始映射具有相同顺序的映射副本，而不管原始映射的实现如何：
 * <pre>
 *     void foo(Map m) {
 *         Map copy = new LinkedHashMap(m);
 *         ...
 *     }
 * </pre>
 * 如果模块接收映射作为输入，复制它，并且后续返回结果的顺序由副本决定，这种技术特别有用。
 * (客户端通常喜欢以与提供相同的顺序返回内容。)
 *
 * <p>提供了一个特殊的{@link #LinkedHashMap(int,float,boolean) 构造函数}来创建一个链接哈希映射，
 * 其迭代顺序是条目最后访问的顺序，从最近最少访问到最近最多访问(<i>访问顺序</i>)。
 * 这种映射非常适合构建LRU缓存。
 * 调用
 * {@code put}、{@code putIfAbsent}、{@code get}、{@code getOrDefault}、
 * {@code compute}、{@code computeIfAbsent}、{@code computeIfPresent}或{@code merge}
 * 方法会导致对相应条目的访问（假设它在调用完成后存在）。
 * 只有在值被替换时，{@code replace}方法才会导致对条目的访问。
 * {@code putAll}方法为指定映射中的每个映射生成一次条目访问，按照指定映射的条目集迭代器提供键值映射的顺序。
 * <i>没有其他方法会产生条目访问。</i>
 * 特别是，对集合视图的操作<i>不会</i>影响后台映射的迭代顺序。
 *
 * <p>{@link #removeEldestEntry(Map.Entry)}方法可以被覆盖，以便在向映射添加新映射时自动删除过时映射。
 *
 * <p>此类提供了所有可选的<tt>Map</tt>操作，并允许空元素。
 * 与<tt>HashMap</tt>一样，它为基本操作(<tt>add</tt>、<tt>contains</tt>和<tt>remove</tt>)提供常量时间性能，假设哈希函数正确地将元素分散在桶中。
 * 性能可能比<tt>HashMap</tt>略低，因为维护链表的额外开销，但有一个例外：
 * 对<tt>LinkedHashMap</tt>集合视图的迭代需要的时间与映射的<i>大小</i>成正比，而与其容量无关。
 * 对<tt>HashMap</tt>的迭代可能更昂贵，需要与其<i>容量</i>成正比的时间。
 *
 * <p>链接哈希映射有两个参数会影响其性能：<i>初始容量</i>和<i>负载因子</i>。它们的定义与<tt>HashMap</tt>完全相同。
 * 但是，对于这个类来说，选择过高的初始容量值的惩罚没有<tt>HashMap</tt>那么严重，因为这个类的迭代时间不受容量影响。
 *
 * <p><strong>注意，此实现不是同步的。</strong>
 * 如果多个线程同时访问链接哈希映射，且至少有一个线程在结构上修改了映射，则<em>必须</em>在外部进行同步。
 * 这通常是通过同步自然封装映射的某个对象来实现的。
 *
 * 如果不存在这样的对象，则应使用{@link Collections#synchronizedMap Collections.synchronizedMap}方法"包装"该映射。
 * 最好在创建时执行此操作，以防止意外的非同步访问映射：<pre>
 *   Map m = Collections.synchronizedMap(new LinkedHashMap(...));</pre>
 *
 * 结构修改是指添加或删除一个或多个映射的任何操作，或者在访问顺序的链接哈希映射的情况下，影响迭代顺序的操作。
 * 在插入顺序的链接哈希映射中，仅更改已包含在映射中的键关联的值不是结构修改。
 * <strong>在访问顺序的链接哈希映射中，仅使用<tt>get</tt>查询映射就是结构修改。</strong>)
 *
 * <p>由此类所有集合视图方法返回的集合的<tt>iterator</tt>方法返回的迭代器是<em>快速失败的</em>：
 * 如果映射在迭代器创建之后的任何时间进行结构修改，除了通过迭代器自己的<tt>remove</tt>方法外，迭代器将抛出{@link ConcurrentModificationException}。
 * 因此，面对并发修改，迭代器快速而干净地失败，而不是冒险在未来不确定的时间产生任意、不确定的行为。
 *
 * <p>请注意，迭代器的快速失败行为不能得到保证，因为一般来说，在存在非同步并发修改的情况下，不可能做出任何硬性保证。
 * 快速失败迭代器尽最大努力抛出<tt>ConcurrentModificationException</tt>。
 * 因此，编写依赖于此异常的程序的正确性是错误的：<i>迭代器的快速失败行为应该只用于检测错误。</i>
 *
 * <p>由此类所有集合视图方法返回的集合的spliterator方法返回的分割迭代器是
 * <em><a href="Spliterator.html#binding">延迟绑定</a></em>、
 * <em>快速失败</em>的，并且额外报告{@link Spliterator#ORDERED}。
 *
 * <p>此类是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @implNote
 * 由此类所有集合视图方法返回的集合的spliterator方法返回的分割迭代器是从相应集合的迭代器创建的。
 *
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 *
 * @author  Josh Bloch
 * @see     Object#hashCode()
 * @see     Collection
 * @see     Map
 * @see     HashMap
 * @see     TreeMap
 * @see     Hashtable
 * @since   1.4
 */
public class LinkedHashMap<K,V>
    extends HashMap<K,V>
    implements Map<K,V>
{

    /**
     * 实现说明。本类的先前版本在内部结构上略有不同。
     * 由于超类HashMap现在对其某些节点使用树形结构，类LinkedHashMap.Entry现在被视为中间节点类，也可以转换为树形。
     * 这个类的名称，LinkedHashMap.Entry，在当前上下文中有几种令人困惑的方式，但不能更改。
     * 否则，即使它没有在此包外导出，
     * 已知一些现有源代码依赖于在调用removeEldestEntry时的符号解析特殊情况规则，该规则抑制了由于歧义使用导致的编译错误。
     * 所以，我们保留这个名称以保持未修改的可编译性。
     *
     * 节点类的变更还要求使用两个字段(head, tail)而不是指向头节点的指针来维护双向链接的前/后列表。
     * 此类还先前使用了不同风格的回调方法来处理访问、插入和删除。
     */

    /**
     * HashMap.Node的子类，用于普通的LinkedHashMap条目。
     */
    static class Entry<K,V> extends HashMap.Node<K,V> {
        Entry<K,V> before, after;
        Entry(int hash, K key, V value, Node<K,V> next) {
            super(hash, key, value, next);
        }
    }

    private static final long serialVersionUID = 3801124242820219131L;

    /**
     * 双向链表的头部（最老的）。
     */
    transient LinkedHashMap.Entry<K,V> head;

    /**
     * 双向链表的尾部（最新的）。
     */
    transient LinkedHashMap.Entry<K,V> tail;

    /**
     * 此链接哈希映射的迭代顺序方法：<tt>true</tt>表示按访问顺序，<tt>false</tt>表示按插入顺序。
     *
     * @serial
     */
    final boolean accessOrder;

    // internal utilities

    // link at the end of list
    private void linkNodeLast(LinkedHashMap.Entry<K,V> p) {
        LinkedHashMap.Entry<K,V> last = tail;
        tail = p;
        if (last == null)
            head = p;
        else {
            p.before = last;
            last.after = p;
        }
    }

    // apply src's links to dst
    private void transferLinks(LinkedHashMap.Entry<K,V> src,
                               LinkedHashMap.Entry<K,V> dst) {
        LinkedHashMap.Entry<K,V> b = dst.before = src.before;
        LinkedHashMap.Entry<K,V> a = dst.after = src.after;
        if (b == null)
            head = dst;
        else
            b.after = dst;
        if (a == null)
            tail = dst;
        else
            a.before = dst;
    }

    // overrides of HashMap hook methods

    void reinitialize() {
        super.reinitialize();
        head = tail = null;
    }

    Node<K,V> newNode(int hash, K key, V value, Node<K,V> e) {
        LinkedHashMap.Entry<K,V> p =
            new LinkedHashMap.Entry<K,V>(hash, key, value, e);
        linkNodeLast(p);
        return p;
    }

    Node<K,V> replacementNode(Node<K,V> p, Node<K,V> next) {
        LinkedHashMap.Entry<K,V> q = (LinkedHashMap.Entry<K,V>)p;
        LinkedHashMap.Entry<K,V> t =
            new LinkedHashMap.Entry<K,V>(q.hash, q.key, q.value, next);
        transferLinks(q, t);
        return t;
    }

    TreeNode<K,V> newTreeNode(int hash, K key, V value, Node<K,V> next) {
        TreeNode<K,V> p = new TreeNode<K,V>(hash, key, value, next);
        linkNodeLast(p);
        return p;
    }

    TreeNode<K,V> replacementTreeNode(Node<K,V> p, Node<K,V> next) {
        LinkedHashMap.Entry<K,V> q = (LinkedHashMap.Entry<K,V>)p;
        TreeNode<K,V> t = new TreeNode<K,V>(q.hash, q.key, q.value, next);
        transferLinks(q, t);
        return t;
    }

    void afterNodeRemoval(Node<K,V> e) { // unlink
        LinkedHashMap.Entry<K,V> p =
            (LinkedHashMap.Entry<K,V>)e, b = p.before, a = p.after;
        p.before = p.after = null;
        if (b == null)
            head = a;
        else
            b.after = a;
        if (a == null)
            tail = b;
        else
            a.before = b;
    }

    void afterNodeInsertion(boolean evict) { // possibly remove eldest
        LinkedHashMap.Entry<K,V> first;
        if (evict && (first = head) != null && removeEldestEntry(first)) {
            K key = first.key;
            removeNode(hash(key), key, null, false, true);
        }
    }

    void afterNodeAccess(Node<K,V> e) { // move node to last
        LinkedHashMap.Entry<K,V> last;
        if (accessOrder && (last = tail) != e) {
            LinkedHashMap.Entry<K,V> p =
                (LinkedHashMap.Entry<K,V>)e, b = p.before, a = p.after;
            p.after = null;
            if (b == null)
                head = a;
            else
                b.after = a;
            if (a != null)
                a.before = b;
            else
                last = b;
            if (last == null)
                head = p;
            else {
                p.before = last;
                last.after = p;
            }
            tail = p;
            ++modCount;
        }
    }

    void internalWriteEntries(java.io.ObjectOutputStream s) throws IOException {
        for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after) {
            s.writeObject(e.key);
            s.writeObject(e.value);
        }
    }

    /**
     * 构造一个空的、按插入顺序排序的 <tt>LinkedHashMap</tt> 实例，具有指定的初始容量和负载因子。
     *
     * @param  initialCapacity 初始容量
     * @param  loadFactor      负载因子
     * @throws IllegalArgumentException 如果初始容量为负数或者负载因子不是正数
     */
    public LinkedHashMap(int initialCapacity, float loadFactor) {
        super(initialCapacity, loadFactor);
        accessOrder = false;
    }

    /**
     * 构造一个空的、按插入顺序排序的 <tt>LinkedHashMap</tt> 实例，具有指定的初始容量和默认负载因子 (0.75)。
     *
     * @param  initialCapacity 初始容量
     * @throws IllegalArgumentException 如果初始容量为负数
     */
    public LinkedHashMap(int initialCapacity) {
        super(initialCapacity);
        accessOrder = false;
    }

    /**
     * 构造一个空的、按插入顺序排序的 <tt>LinkedHashMap</tt> 实例，具有默认的初始容量 (16) 和负载因子 (0.75)。
     */
    public LinkedHashMap() {
        super();
        accessOrder = false;
    }

    /**
     * 构造一个按插入顺序排序的 <tt>LinkedHashMap</tt> 实例，包含与指定映射相同的映射。
     * <tt>LinkedHashMap</tt>实例创建时使用默认负载因子 (0.75) 和足以容纳指定映射中的映射的初始容量。
     *
     * @param  m 要放入此映射中的映射
     * @throws NullPointerException 如果指定的映射为 null
     */
    public LinkedHashMap(Map<? extends K, ? extends V> m) {
        super();
        accessOrder = false;
        putMapEntries(m, false);
    }

    /**
     * 构造一个空的 <tt>LinkedHashMap</tt> 实例，具有指定的初始容量、负载因子和排序模式。
     *
     * @param  initialCapacity 初始容量
     * @param  loadFactor      负载因子
     * @param  accessOrder     排序模式 - <tt>true</tt> 表示按访问顺序，<tt>false</tt> 表示按插入顺序
     * @throws IllegalArgumentException 如果初始容量为负数或者负载因子不是正数
     */
    public LinkedHashMap(int initialCapacity,
                         float loadFactor,
                         boolean accessOrder) {
        super(initialCapacity, loadFactor);
        this.accessOrder = accessOrder;
    }


    /**
     * 返回 <tt>true</tt>，如果此映射将一个或多个键映射到指定的值。
     *
     * @param value 要测试在此映射中是否存在的值
     * @return <tt>true</tt>，如果此映射将一个或多个键映射到指定的值
     */
    public boolean containsValue(Object value) {
        for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after) {
            V v = e.value;
            if (v == value || (value != null && value.equals(v)))
                return true;
        }
        return false;
    }

    /**
     * 返回指定键所映射到的值，如果此映射不包含该键的映射关系，则返回 {@code null}。
     *
     * <p>更正式地说，如果此映射包含一个键 {@code k} 到值 {@code v} 的映射关系，
     * 使得 {@code (key==null ? k==null : key.equals(k))}，则此方法返回 {@code v}；
     * 否则返回 {@code null}。（最多只能有一个这样的映射关系。）
     *
     * <p>返回值 {@code null} 并<i>不一定</i>表示映射中不包含该键的映射关系；也可能是映射将该键显式映射到 {@code null}。
     * 可以使用 {@link #containsKey containsKey}操作来区分这两种情况。
     */
    public V get(Object key) {
        Node<K,V> e;
        if ((e = getNode(hash(key), key)) == null)
            return null;
        if (accessOrder)
            afterNodeAccess(e);
        return e.value;
    }

    /**
     * {@inheritDoc}
     */
    public V getOrDefault(Object key, V defaultValue) {
       Node<K,V> e;
       if ((e = getNode(hash(key), key)) == null)
           return defaultValue;
       if (accessOrder)
           afterNodeAccess(e);
       return e.value;
   }

    /**
     * {@inheritDoc}
     */
    public void clear() {
        super.clear();
        head = tail = null;
    }

    /**
     * 返回 <tt>true</tt>，如果此映射应该移除其最老的条目。
     * 此方法在向映射中插入新条目后由 <tt>put</tt> 和 <tt>putAll</tt> 调用。
     * 它为实现者提供了每次添加新条目时移除最老条目的机会。
     * 这在映射表示缓存时非常有用：它允许映射通过删除过时条目来减少内存消耗。
     *
     * <p>示例用法：
     * 此重写将允许映射最多增长到100个条目，然后在每次添加新条目时删除最老的条目，维持稳定的100个条目状态。
     * <pre>
     *     private static final int MAX_ENTRIES = 100;
     *
     *     protected boolean removeEldestEntry(Map.Entry eldest) {
     *        return size() &gt; MAX_ENTRIES;
     *     }
     * </pre>
     *
     * <p>此方法通常不会以任何方式修改映射，而是允许映射按照其返回值的指示来修改自身。
     * 此方法<i>可以</i>直接修改映射，但如果这样做，它<i>必须</i>返回<tt>false</tt>（表示映射不应尝试任何进一步修改）。
     * 在此方法中修改映射后返回<tt>true</tt>的效果是未指定的。
     *
     * <p>此实现仅返回<tt>false</tt>（因此此映射像正常映射一样 - 最老的元素永不移除）。
     *
     * @param    eldest 映射中最近插入的条目，或者如果这是一个按访问顺序排序的映射，则为最近最少访问的条目。
     *                  如果此方法返回<tt>true</tt>，这就是将被移除的条目。
     *                  如果在导致此调用的<tt>put</tt>或<tt>putAll</tt>调用之前映射为空，这将是刚刚插入的条目；
     *                  换句话说，如果映射包含单个条目，最老的条目也是最新的。
     * @return   <tt>true</tt> 如果最老的条目应该从映射中移除；
     *           <tt>false</tt> 如果它应该被保留。
     */
    protected boolean removeEldestEntry(Map.Entry<K,V> eldest) {
        return false;
    }

    /**
     * 返回此映射中包含的键的{@link Set}视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作除外），则迭代结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Set.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作，会从映射中移除相应的映射关系。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     * 其{@link Spliterator}通常提供比{@code HashMap}更快的顺序性能，但并行性能差得多。
     *
     * @return 此映射中包含的键的集合视图
     */
    public Set<K> keySet() {
        Set<K> ks = keySet;
        if (ks == null) {
            ks = new LinkedKeySet();
            keySet = ks;
        }
        return ks;
    }

    final class LinkedKeySet extends AbstractSet<K> {
        public final int size()                 { return size; }
        public final void clear()               { LinkedHashMap.this.clear(); }
        public final Iterator<K> iterator() {
            return new LinkedKeyIterator();
        }
        public final boolean contains(Object o) { return containsKey(o); }
        public final boolean remove(Object key) {
            return removeNode(hash(key), key, null, false, true) != null;
        }
        public final Spliterator<K> spliterator()  {
            return Spliterators.spliterator(this, Spliterator.SIZED |
                                            Spliterator.ORDERED |
                                            Spliterator.DISTINCT);
        }
        public final void forEach(Consumer<? super K> action) {
            if (action == null)
                throw new NullPointerException();
            int mc = modCount;
            for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after)
                action.accept(e.key);
            if (modCount != mc)
                throw new ConcurrentModificationException();
        }
    }

    /**
     * 返回此映射中包含的值的{@link Collection}视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作除外），则迭代结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Collection.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作，会从映射中移除相应的映射关系。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     * 其{@link Spliterator}通常提供比{@code HashMap}更快的顺序性能，但并行性能差得多。
     *
     * @return 此映射中包含的值的集合视图
     */
    public Collection<V> values() {
        Collection<V> vs = values;
        if (vs == null) {
            vs = new LinkedValues();
            values = vs;
        }
        return vs;
    }

    final class LinkedValues extends AbstractCollection<V> {
        public final int size()                 { return size; }
        public final void clear()               { LinkedHashMap.this.clear(); }
        public final Iterator<V> iterator() {
            return new LinkedValueIterator();
        }
        public final boolean contains(Object o) { return containsValue(o); }
        public final Spliterator<V> spliterator() {
            return Spliterators.spliterator(this, Spliterator.SIZED |
                                            Spliterator.ORDERED);
        }
        public final void forEach(Consumer<? super V> action) {
            if (action == null)
                throw new NullPointerException();
            int mc = modCount;
            for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after)
                action.accept(e.value);
            if (modCount != mc)
                throw new ConcurrentModificationException();
        }
    }

    /**
     * 返回此映射中包含的映射关系的{@link Set}视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（通过迭代器自己的<tt>remove</tt>操作，或通过迭代器返回的映射条目上的<tt>setValue</tt>操作除外），则迭代结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Set.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt>和<tt>clear</tt>
     * 操作，会从映射中移除相应的映射关系。
     * 它不支持<tt>add</tt>或<tt>addAll</tt>操作。
     * 其{@link Spliterator}通常提供比{@code HashMap}更快的顺序性能，但并行性能差得多。
     *
     * @return 此映射中包含的映射关系的集合视图
     */
    public Set<Map.Entry<K,V>> entrySet() {
        Set<Map.Entry<K,V>> es;
        return (es = entrySet) == null ? (entrySet = new LinkedEntrySet()) : es;
    }

    final class LinkedEntrySet extends AbstractSet<Map.Entry<K,V>> {
        public final int size()                 { return size; }
        public final void clear()               { LinkedHashMap.this.clear(); }
        public final Iterator<Map.Entry<K,V>> iterator() {
            return new LinkedEntryIterator();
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
            return Spliterators.spliterator(this, Spliterator.SIZED |
                                            Spliterator.ORDERED |
                                            Spliterator.DISTINCT);
        }
        public final void forEach(Consumer<? super Map.Entry<K,V>> action) {
            if (action == null)
                throw new NullPointerException();
            int mc = modCount;
            for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after)
                action.accept(e);
            if (modCount != mc)
                throw new ConcurrentModificationException();
        }
    }

    // Map overrides

    public void forEach(BiConsumer<? super K, ? super V> action) {
        if (action == null)
            throw new NullPointerException();
        int mc = modCount;
        for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after)
            action.accept(e.key, e.value);
        if (modCount != mc)
            throw new ConcurrentModificationException();
    }

    public void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        if (function == null)
            throw new NullPointerException();
        int mc = modCount;
        for (LinkedHashMap.Entry<K,V> e = head; e != null; e = e.after)
            e.value = function.apply(e.key, e.value);
        if (modCount != mc)
            throw new ConcurrentModificationException();
    }

    // Iterators

    abstract class LinkedHashIterator {
        LinkedHashMap.Entry<K,V> next;
        LinkedHashMap.Entry<K,V> current;
        int expectedModCount;

        LinkedHashIterator() {
            next = head;
            expectedModCount = modCount;
            current = null;
        }

        public final boolean hasNext() {
            return next != null;
        }

        final LinkedHashMap.Entry<K,V> nextNode() {
            LinkedHashMap.Entry<K,V> e = next;
            if (modCount != expectedModCount)
                throw new ConcurrentModificationException();
            if (e == null)
                throw new NoSuchElementException();
            current = e;
            next = e.after;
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

    final class LinkedKeyIterator extends LinkedHashIterator
        implements Iterator<K> {
        public final K next() { return nextNode().getKey(); }
    }

    final class LinkedValueIterator extends LinkedHashIterator
        implements Iterator<V> {
        public final V next() { return nextNode().value; }
    }

    final class LinkedEntryIterator extends LinkedHashIterator
        implements Iterator<Map.Entry<K,V>> {
        public final Map.Entry<K,V> next() { return nextNode(); }
    }


}
