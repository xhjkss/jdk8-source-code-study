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

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.io.Serializable;

/**
 * 一个将键映射到值的对象。映射不能包含重复的键；
 * 每个键最多映射到一个值。
 *
 * <p>该接口取代了 <tt>Dictionary</tt> 类，后者是一个完全抽象的类而不是接口。
 *
 * <p><tt>Map</tt> 接口提供了三种<i>集合视图</i>，
 * 允许将映射的内容视为一组键、值的集合或键值映射集。
 * 映射的<i>顺序</i>定义为映射的集合视图的迭代器返回其元素的顺序。
 * 一些映射实现，如 <tt>TreeMap</tt> 类，对其顺序提供了特定的保证；
 * 而其他如 <tt>HashMap</tt>类则不提供。
 *
 * <p>注意：如果可变对象用作映射键，必须格外小心。
 * 如果对象作为映射中的键时，其值的改变会影响 <tt>equals</tt>比较，则映射的行为是未指定的。
 * 此禁止的一个特殊情况是不允许映射包含其自身作为键。
 * 虽然允许映射包含其自身作为值，但建议极度谨慎：
 * <tt>equals</tt> 和 <tt>hashCode</tt> 方法在这样的映射上不再明确定义。
 *
 * <p>所有通用映射实现类都应提供两个"标准"构造函数：
 * 一个无参构造函数，用于创建一个空映射，以及一个带有类型为 <tt>Map</tt> 的单参数的构造函数，用于创建一个与其参数具有相同键值映射的新映射。
 * 实际上，后一个构造函数允许用户复制任何映射，生成所需类的等效映射。
 * 无法强制执行此建议（因为接口不能包含构造函数），但JDK中所有通用映射实现都遵循此建议。
 *
 * <p>此接口中包含的"破坏性"方法，即那些修改它们所操作的映射的方法，
 * 如果此映射不支持该操作，则指定抛出 <tt>UnsupportedOperationException</tt>。
 * 如果是这种情况，这些方法可能会（但不是必需）在调用不会对映射产生影响时抛出 <tt>UnsupportedOperationException</tt>。
 * 例如，在不可修改的映射上调用 {@link #putAll(Map)} 方法时，如果要"叠加"的映射是空的，可能会（但不一定要）抛出异常。
 *
 * <p>一些映射实现对其可能包含的键和值有限制。
 * 例如，一些实现禁止空键和值，而一些则对其键的类型有限制。
 * 尝试插入不符合条件的键或值会抛出未检查异常，通常是 <tt>NullPointerException</tt> 或 <tt>ClassCastException</tt>。
 * 尝试查询不符合条件的键或值的存在可能会抛出异常，或者可能仅返回 false；
 * 一些实现将表现出前一种行为，而一些则表现出后一种行为。
 * 一般来说，对不符合条件的键或值进行操作，而该操作的完成不会导致将不符合条件的元素插入到映射中，
 * 可能会抛出异常，或者可能会成功，这取决于实现的选择。
 * 在此接口的规范中，这些异常被标记为"可选"。
 *
 * <p>集合框架接口中的许多方法都是基于{@link Object#equals(Object) equals} 方法定义的。
 * 例如，{@link #containsKey(Object) containsKey(Object key)} 方法的规范说：
 * "如果且仅当该映射包含键 <tt>k</tt> 的映射，满足<tt>(key==null ? k==null : key.equals(k))</tt>，则返回 <tt>true</tt>。"
 * 此规范<i>不</i>应解释为意味着用非空参数 <tt>key</tt>调用 <tt>Map.containsKey</tt> 将导致对任何键 <tt>k</tt>调用 <tt>key.equals(k)</tt>。
 * 实现可以自由地实现优化，从而避免 <tt>equals</tt> 的调用，例如，通过首先比较两个键的哈希码。
 * （{@link Object#hashCode()}规范保证具有不相等哈希码的两个对象不能相等。）
 * 更一般地说，各种集合框架接口的实现可以在实现者认为适当的情况下，自由地利用底层 {@link Object} 方法的指定行为。
 *
 * <p>一些执行映射递归遍历的映射操作可能会在自引用实例中（其中映射直接或间接地包含其自身）因异常而失败。
 * 这包括 {@code clone()}、{@code equals()}、{@code hashCode()} 和 {@code toString()} 方法。
 * 实现可以选择性地处理自引用场景，但是大多数当前实现都不这么做。
 *
 * <p>此接口是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java 集合框架</a>的成员。
 *
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 *
 * @author  Josh Bloch
 * @see HashMap
 * @see TreeMap
 * @see Hashtable
 * @see SortedMap
 * @see Collection
 * @see Set
 * @since 1.2
 */
public interface Map<K,V> {
    // Query Operations

    /**
     * 返回此映射中的键值映射数量。
     * 如果映射包含超过<tt>Integer.MAX_VALUE</tt>个元素，则返回<tt>Integer.MAX_VALUE</tt>。
     *
     * @return 此映射中的键值映射数量
     */
    int size();

    /**
     * 如果此映射不包含键值映射，则返回 <tt>true</tt>。
     *
     * @return 如果此映射不包含键值映射，则返回 <tt>true</tt>
     */
    boolean isEmpty();

    /**
     * 如果此映射包含指定键的映射，则返回 <tt>true</tt>。
     * 更正式地说，当且仅当此映射包含键 <tt>k</tt> 的映射，
     * 使得 <tt>(key==null ? k==null : key.equals(k))</tt> 时，返回 <tt>true</tt>。
     * （最多只能有一个这样的映射。）
     *
     * @param key 要测试其在此映射中是否存在的键
     * @return 如果此映射包含指定键的映射，则返回 <tt>true</tt>
     * @throws ClassCastException 如果键的类型对此映射不适用
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键为 null，且此映射不允许 null 键
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     */
    boolean containsKey(Object key);

    /**
     * 如果此映射将一个或多个键映射到指定的值，则返回 <tt>true</tt>。
     * 更正式地说，当且仅当此映射包含至少一个映射到值 <tt>v</tt> 的映射，
     * 使得 <tt>(value==null ? v==null : value.equals(v))</tt> 时，返回 <tt>true</tt>。
     * 对于大多数 <tt>Map</tt> 接口的实现，此操作可能需要与映射大小成线性比例的时间。
     *
     * @param value 要测试其在此映射中存在的值
     * @return 如果此映射将一个或多个键映射到指定的值，则返回 <tt>true</tt>
     * @throws ClassCastException 如果值的类型对此映射不适用
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的值为 null，且此映射不允许 null 值
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     */
    boolean containsValue(Object value);

    /**
     * 返回指定键所映射到的值，如果此映射不包含该键的映射关系，则返回 {@code null}。
     *
     * <p>更正式地说，如果此映射包含从键 {@code k} 到值 {@code v} 的映射关系，
     * 使得 {@code (key==null ? k==null : key.equals(k))}，则此方法返回 {@code v}；否则它返回 {@code null}。
     * （最多只能有一个这样的映射关系。）
     *
     * <p>如果此映射允许空值，那么返回值为 {@code null} 并不 <i>一定</i> 表示映射不包含该键的映射关系；也可能是映射将该键明确映射到了 {@code null}。
     * 可以使用 {@link #containsKey containsKey} 操作来区分这两种情况。
     *
     * @param key 要返回其关联值的键
     * @return 指定键所映射到的值，如果此映射不包含该键的映射关系，则返回 {@code null}
     * @throws ClassCastException 如果键的类型对此映射不适用
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键为 null 且此映射不允许 null 键
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     */
    V get(Object key);

    // Modification Operations

    /**
     * 将指定的值与指定的键相关联到此映射中（可选操作）。
     * 如果映射之前已包含该键的映射关系，则旧值被指定的值替换。（如果且仅当
     * {@link #containsKey(Object) m.containsKey(k)} 返回
     * <tt>true</tt>，则称映射 <tt>m</tt> 包含键 <tt>k</tt> 的映射关系。）
     *
     * @param key 与指定值相关联的键
     * @param value 与指定键相关联的值
     * @return 先前与 <tt>key</tt> 关联的值，如果不存在该键的映射关系，则返回 <tt>null</tt>。
     *        （如果实现支持 <tt>null</tt> 值，返回 <tt>null</tt> 也可能表示映射之前将 <tt>null</tt> 与 <tt>key</tt> 关联。）
     * @throws UnsupportedOperationException 如果此映射不支持 <tt>put</tt> 操作
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     * @throws NullPointerException 如果指定的键或值为 null，且此映射不允许 null 键或值
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     */
    V put(K key, V value);

    /**
     * 从此映射中移除指定键的映射关系（如果存在）（可选操作）。
     * 更正式地说，如果此映射包含从键 <tt>k</tt> 到值 <tt>v</tt> 的映射关系，
     * 使得 <code>(key==null ? k==null : key.equals(k))</code>，则该映射被移除。
     * （映射最多只能包含一个这样的映射关系。）
     *
     * <p>返回此映射先前与该键关联的值，如果映射中没有该键的映射关系，则返回 <tt>null</tt>。
     *
     * <p>如果此映射允许 null 值，那么返回值为<tt>null</tt> 并不 <i>一定</i> 表示映射不包含该键的映射关系；
     * 也可能是映射显式地将该键映射到了 <tt>null</tt>。
     *
     * <p>一旦调用返回，映射将不再包含指定键的映射关系。
     *
     * @param key 要从映射中移除其映射关系的键
     * @return 先前与 <tt>key</tt> 关联的值，或如果没有该键的映射关系，则返回 <tt>null</tt>。
     * @throws UnsupportedOperationException 如果此映射不支持 <tt>remove</tt> 操作
     * @throws ClassCastException 如果键的类型对此映射不适用
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键为 null 且此映射不允许 null 键
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     */
    V remove(Object key);


    // Bulk Operations

    /**
     * 将指定映射中的所有映射关系复制到此映射中（可选操作）。
     * 此调用的效果等同于对指定映射中的每个键 <tt>k</tt> 到值 <tt>v</tt> 的映射调用一次此映射上的 {@link #put(Object,Object) put(k, v)}。
     * 如果在操作进行时修改了指定的映射，则此操作的行为是未定义的。
     *
     * @param m 要存储在此映射中的映射关系
     * @throws UnsupportedOperationException 如果此映射不支持 <tt>putAll</tt> 操作
     * @throws ClassCastException 如果指定映射中的键或值的类型阻止它存储在此映射中
     * @throws NullPointerException 如果指定的映射为 null，或者此映射不允许 null 键或值，并且指定的映射包含 null 键或值
     * @throws IllegalArgumentException 如果指定映射中键或值的某些属性阻止它存储在此映射中
     */
    void putAll(Map<? extends K, ? extends V> m);

    /**
     * 从此映射中移除所有映射关系（可选操作）。
     * 此调用返回后，映射将为空。
     *
     * @throws UnsupportedOperationException 如果此映射不支持 <tt>clear</tt> 操作
     */
    void clear();


    // Views

    /**
     * 返回此映射中包含的键的 {@link Set} 视图。
     * 该集合由映射支持，因此对映射的更改会反映到集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（除非通过迭代器自己的 <tt>remove</tt> 操作），则迭代结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、<tt>Set.remove</tt>、
     * <tt>removeAll</tt>、<tt>retainAll</tt> 和 <tt>clear</tt>
     * 操作从映射中移除相应的映射关系。
     * 它不支持 <tt>add</tt> 或 <tt>addAll</tt>操作。
     *
     * @return 此映射中包含的键的集合视图
     */
    Set<K> keySet();

    /**
     * 返回此映射中包含的值的 {@link Collection} 视图。
     * 该集合由映射支持，因此对映射的更改会反映到集合中，反之亦然。
     * 如果在对集合进行迭代时修改了映射（除非通过迭代器自己的 <tt>remove</tt> 操作），则迭代结果是未定义的。
     * 该集合支持元素移除，
     * 通过
     * <tt>Iterator.remove</tt>、<tt>Collection.remove</tt>、
     * <tt>removeAll</tt>、<tt>retainAll</tt> 和 <tt>clear</tt>
     * 操作从映射中移除相应的映射关系。
     * 它不支持 <tt>add</tt> 或 <tt>addAll</tt>操作。
     *
     * @return 此映射中包含的值的集合视图
     */
    Collection<V> values();

    /**
     * 返回此映射中包含的映射关系的 {@link Set} 视图。
     * 该集合由映射支持，因此对映射的更改会反映到集合中，反之亦然。如果在对集合进行迭代时修改了映射（除非通过迭代器自己的 <tt>remove</tt> 操作，
     * 或通过迭代器返回的映射条目上的 <tt>setValue</tt> 操作），则迭代结果是未定义的。
     * 该集合支持元素移除，通过
     * <tt>Iterator.remove</tt>、
     * <tt>Set.remove</tt>、<tt>removeAll</tt>、<tt>retainAll</tt> 和
     * <tt>clear</tt>
     * 操作从映射中移除相应的映射关系。
     * 它不支持 <tt>add</tt> 或 <tt>addAll</tt>操作。
     *
     * @return 此映射中包含的映射关系的集合视图
     */
    Set<Map.Entry<K, V>> entrySet();

    /**
     * 映射条目（键值对）。
     * <tt>Map.entrySet</tt>方法返回映射的集合视图，其元素是此类的实例。
     * 获取映射条目引用的<i>唯一</i>方法是通过该集合视图的迭代器。
     * 这些<tt>Map.Entry</tt>对象<i>仅</i>在迭代期间有效；
     * 更正式地说，如果在条目被迭代器返回后对后备映射进行了修改，则映射条目的行为是未定义的，
     * 除非通过映射条目上的<tt>setValue</tt>操作进行修改。
     *
     * @see Map#entrySet()
     * @since 1.2
     */
    interface Entry<K,V> {
        /**
         * 返回对应此条目的键。
         *
         * @return 对应此条目的键
         * @throws IllegalStateException 如果条目已从后备映射中移除，实现可以（但不是必须）抛出此异常。
         */
        K getKey();

        /**
         * 返回对应此条目的值。
         * 如果映射已从后备映射中移除（通过迭代器的 <tt>remove</tt> 操作），则此调用的结果是未定义的。
         *
         * @return 对应此条目的值
         * @throws IllegalStateException 如果条目已从后备映射中移除，实现可以（但不是必须）抛出此异常。
         */
        V getValue();

        /**
         * 使用指定的值替换此条目对应的值（可选操作）。（写入到映射。）
         * 如果映射已从映射中移除（通过迭代器的 <tt>remove</tt> 操作），
         * 则此调用的行为是未定义的。
         *
         * @param value 要存储在此条目中的新值
         * @return 对应于条目的旧值
         * @throws UnsupportedOperationException 如果后备映射不支持 <tt>put</tt> 操作
         * @throws ClassCastException 如果指定值的类阻止它存储在后备映射中
         * @throws NullPointerException 如果后备映射不允许 null 值，且指定的值为 null
         * @throws IllegalArgumentException 如果此值的某些属性阻止它存储在后备映射中
         * @throws IllegalStateException 如果条目已从后备映射中移除，实现可以（但不是必须）抛出此异常。
         */
        V setValue(V value);

        /**
         * 将指定对象与此条目进行相等性比较。
         * 如果给定对象也是一个映射条目，且两个条目表示相同的映射关系，则返回 <tt>true</tt>。
         * 更正式地说，如果两个条目 <tt>e1</tt> 和 <tt>e2</tt> 满足以下条件，
         * 则它们表示相同的映射关系：<pre>
         *     (e1.getKey()==null ?
         *      e2.getKey()==null : e1.getKey().equals(e2.getKey()))  &amp;&amp;
         *     (e1.getValue()==null ?
         *      e2.getValue()==null : e1.getValue().equals(e2.getValue()))
         * </pre>
         * 这确保了 <tt>equals</tt> 方法在不同的 <tt>Map.Entry</tt> 接口实现中能够正常工作。
         *
         * @param o 要与此映射条目进行相等性比较的对象
         * @return 如果指定对象等于此映射条目，则返回 <tt>true</tt>
         */
        boolean equals(Object o);

        /**
         * 返回此映射条目的哈希码值。映射条目 <tt>e</tt> 的哈希码
         * 定义为：<pre>
         *     (e.getKey()==null   ? 0 : e.getKey().hashCode()) ^
         *     (e.getValue()==null ? 0 : e.getValue().hashCode())
         * </pre>
         * 这确保了对于任何两个条目 <tt>e1</tt> 和 <tt>e2</tt>，
         * <tt>e1.equals(e2)</tt> 意味着 <tt>e1.hashCode()==e2.hashCode()</tt>，
         * 符合 <tt>Object.hashCode</tt> 的通用约定。
         *
         * @return 此映射条目的哈希码值
         * @see Object#hashCode()
         * @see Object#equals(Object)
         * @see #equals(Object)
         */
        int hashCode();

        /**
         * 返回一个比较器，按键的自然顺序比较 {@link Map.Entry}。
         *
         * <p>返回的比较器是可序列化的，当比较具有空键的条目时会抛出 {@link NullPointerException}。
         *
         * @param  <K> 映射键的 {@link Comparable} 类型
         * @param  <V> 映射值的类型
         * @return 按键的自然顺序比较 {@link Map.Entry} 的比较器
         * @see Comparable
         * @since 1.8
         */
        public static <K extends Comparable<? super K>, V> Comparator<Map.Entry<K,V>> comparingByKey() {
            return (Comparator<Map.Entry<K, V>> & Serializable)
                (c1, c2) -> c1.getKey().compareTo(c2.getKey());
        }

        /**
         * 返回一个比较器，按值的自然顺序比较 {@link Map.Entry}。
         *
         * <p>返回的比较器是可序列化的，当比较具有空值的条目时会抛出 {@link NullPointerException}。
         *
         * @param <K> 映射键的类型
         * @param <V> 映射值的 {@link Comparable} 类型
         * @return 按值的自然顺序比较 {@link Map.Entry} 的比较器
         * @see Comparable
         * @since 1.8
         */
        public static <K, V extends Comparable<? super V>> Comparator<Map.Entry<K,V>> comparingByValue() {
            return (Comparator<Map.Entry<K, V>> & Serializable)
                (c1, c2) -> c1.getValue().compareTo(c2.getValue());
        }

        /**
         * 返回一个比较器，使用给定的 {@link Comparator} 按键比较 {@link Map.Entry}。
         *
         * <p>如果指定的比较器是可序列化的，则返回的比较器也是可序列化的。
         *
         * @param  <K> 映射键的类型
         * @param  <V> 映射值的类型
         * @param  cmp 键的 {@link Comparator}
         * @return 一个按键比较 {@link Map.Entry} 的比较器
         * @since 1.8
         */
        public static <K, V> Comparator<Map.Entry<K, V>> comparingByKey(Comparator<? super K> cmp) {
            Objects.requireNonNull(cmp);
            return (Comparator<Map.Entry<K, V>> & Serializable)
                (c1, c2) -> cmp.compare(c1.getKey(), c2.getKey());
        }

        /**
         * 返回一个比较器，使用给定的 {@link Comparator} 按值比较 {@link Map.Entry}。
         *
         * <p>如果指定的比较器是可序列化的，则返回的比较器也是可序列化的。
         *
         * @param  <K> 映射键的类型
         * @param  <V> 映射值的类型
         * @param  cmp 值的 {@link Comparator}
         * @return 一个按值比较 {@link Map.Entry} 的比较器
         * @since 1.8
         */
        public static <K, V> Comparator<Map.Entry<K, V>> comparingByValue(Comparator<? super V> cmp) {
            Objects.requireNonNull(cmp);
            return (Comparator<Map.Entry<K, V>> & Serializable)
                (c1, c2) -> cmp.compare(c1.getValue(), c2.getValue());
        }
    }

    // Comparison and hashing

    /**
     * 将指定对象与此映射进行相等性比较。
     * 如果给定对象也是一个映射，并且两个映射表示相同的映射关系，则返回 <tt>true</tt>。
     * 更正式地说，如果两个映射
     * <tt>m1</tt> 和 <tt>m2</tt> 满足 <tt>m1.entrySet().equals(m2.entrySet())</tt>，则它们表示相同的映射关系。
     * 这确保了 <tt>equals</tt> 方法在 <tt>Map</tt> 接口的不同实现中能正常工作。
     *
     * @param o 要与此映射进行相等性比较的对象
     * @return 如果指定对象等于此映射，则返回 <tt>true</tt>
     */
    boolean equals(Object o);

    /**
     * 返回此映射的哈希码值。
     * 映射的哈希码被定义为映射的 <tt>entrySet()</tt> 视图中每个条目的哈希码的总和。
     * 这确保了对于任何两个映射
     * <tt>m1</tt> 和 <tt>m2</tt>，<tt>m1.equals(m2)</tt> 意味着 <tt>m1.hashCode()==m2.hashCode()</tt>，
     * 符合 {@link Object#hashCode} 的一般约定。
     *
     * @return 此映射的哈希码值
     * @see Map.Entry#hashCode()
     * @see Object#equals(Object)
     * @see #equals(Object)
     */
    int hashCode();

    // Defaultable methods

    /**
     * 返回指定键映射到的值，如果此映射不包含该键的映射关系，则返回 {@code defaultValue}。
     *
     * @implSpec
     * 默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param key 要返回其关联值的键
     * @param defaultValue 键的默认映射
     * @return 指定键映射到的值，如果此映射不包含该键的映射关系，则返回 {@code defaultValue}
     * @throws ClassCastException 如果键的类型对此映射不适用
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键为 null 且此映射不允许 null 键
     * (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default V getOrDefault(Object key, V defaultValue) {
        V v;
        return (((v = get(key)) != null) || containsKey(key))
            ? v
            : defaultValue;
    }

    /**
     * 对此映射中的每个条目执行给定操作，直到所有条目都已处理完毕或操作引发异常。
     * 除非实现类另有规定，否则操作将按条目集合迭代的顺序执行（如果指定了迭代顺序）。
     * 操作引发的异常将传递给调用者。
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于：
     * <pre> {@code
     * for (Map.Entry<K, V> entry : map.entrySet())
     *     action.accept(entry.getKey(), entry.getValue());
     * }</pre>
     *
     * 默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param action 要对每个条目执行的操作
     * @throws NullPointerException 如果指定的操作为 null
     * @throws ConcurrentModificationException 如果在迭代期间发现某个条目被移除
     * @since 1.8
     */
    default void forEach(BiConsumer<? super K, ? super V> action) {
        Objects.requireNonNull(action);
        for (Map.Entry<K, V> entry : entrySet()) {
            K k;
            V v;
            try {
                k = entry.getKey();
                v = entry.getValue();
            } catch(IllegalStateException ise) {
                // this usually means the entry is no longer in the map.
                throw new ConcurrentModificationException(ise);
            }
            action.accept(k, v);
        }
    }

    /**
     * 使用对每个条目调用给定函数的结果替换每个条目的值，直到所有条目都已处理完毕或函数抛出异常。
     * 函数抛出的异常会传递给调用者。
     *
     * @implSpec
     * <p>默认实现等效于，对于此 {@code map}：
     * <pre> {@code
     * for (Map.Entry<K, V> entry : map.entrySet())
     *     entry.setValue(function.apply(entry.getKey(), entry.getValue()));
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param function 应用于每个条目的函数
     * @throws UnsupportedOperationException 如果此映射的条目集迭代器不支持 {@code set} 操作。
     * @throws ClassCastException 如果替换值的类阻止它存储在此映射中
     * @throws NullPointerException 如果指定的函数为 null，或指定的替换值为 null，且此映射不允许 null值
     * @throws ClassCastException 如果替换值的类型对此映射不适用
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果函数或替换值为 null，且此映射不允许 null 键或值
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws IllegalArgumentException 如果替换值的某些属性阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ConcurrentModificationException 如果在迭代期间发现某个条目被移除
     * @since 1.8
     */
    default void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        Objects.requireNonNull(function);
        for (Map.Entry<K, V> entry : entrySet()) {
            K k;
            V v;
            try {
                k = entry.getKey();
                v = entry.getValue();
            } catch(IllegalStateException ise) {
                // this usually means the entry is no longer in the map.
                throw new ConcurrentModificationException(ise);
            }

            // ise thrown from function is not a cme.
            v = function.apply(k, v);

            try {
                entry.setValue(v);
            } catch(IllegalStateException ise) {
                // this usually means the entry is no longer in the map.
                throw new ConcurrentModificationException(ise);
            }
        }
    }

    /**
     * 如果指定键尚未与值关联（或映射到 {@code null}），
     * 则将其与给定值关联并返回 {@code null}，否则返回当前值。
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于：
     *
     * <pre> {@code
     * V v = map.get(key);
     * if (v == null)
     *     v = map.put(key, value);
     *
     * return v;
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param key 要与指定值关联的键
     * @param value 要与指定键关联的值
     * @return 先前与指定键关联的值，如果不存在该键的映射关系，则返回 {@code null}。
     *         （如果实现支持 null 值，返回 {@code null} 也可能表示映射之前将 {@code null} 与该键关联。）
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果键或值的类型不适合此映射
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键或值为 null，且此映射不允许 null 键或值
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default V putIfAbsent(K key, V value) {
        V v = get(key);
        if (v == null) {
            v = put(key, value);
        }

        return v;
    }

    /**
     * 当且仅当指定键当前映射到指定值时才移除该键的条目。
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于：
     *
     * <pre> {@code
     * if (map.containsKey(key) && Objects.equals(map.get(key), value)) {
     *     map.remove(key);
     *     return true;
     * } else
     *     return false;
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param key 与指定值关联的键
     * @param value 期望与指定键关联的值
     * @return {@code true} 如果值被移除
     * @throws UnsupportedOperationException 如果此映射不支持 {@code remove} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果键或值的类型对此映射不适用
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键或值为 null，且此映射不允许 null 键或值
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default boolean remove(Object key, Object value) {
        Object curValue = get(key);
        if (!Objects.equals(curValue, value) ||
            (curValue == null && !containsKey(key))) {
            return false;
        }
        remove(key);
        return true;
    }

    /**
     * 仅当指定键当前映射到指定值时，替换该键的条目。
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于：
     *
     * <pre> {@code
     * if (map.containsKey(key) && Objects.equals(map.get(key), value)) {
     *     map.put(key, newValue);
     *     return true;
     * } else
     *     return false;
     * }</pre>
     *
     * 如果映射不支持 null 值，当 oldValue 为 null 时，
     * 默认实现不会抛出 NullPointerException，除非 newValue 也为 null。
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param key 与指定值关联的键
     * @param oldValue 期望与指定键关联的值
     * @param newValue 要与指定键关联的值
     * @return {@code true} 如果值被替换
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     * @throws NullPointerException 如果指定的键或 newValue 为 null，且此映射不允许 null 键或值
     * @throws NullPointerException 如果 oldValue 为 null 且此映射不允许null 值
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     * @since 1.8
     */
    default boolean replace(K key, V oldValue, V newValue) {
        Object curValue = get(key);
        if (!Objects.equals(curValue, oldValue) ||
            (curValue == null && !containsKey(key))) {
            return false;
        }
        put(key, newValue);
        return true;
    }

    /**
     * 仅当指定键当前已映射到某个值时，替换该键的条目。
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于：
     *
     * <pre> {@code
     * if (map.containsKey(key)) {
     *     return map.put(key, value);
     * } else
     *     return null;
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     *
     * @param key 与指定值关联的键
     * @param value 要与指定键关联的值
     * @return 先前与指定键关联的值，如果不存在该键的映射关系，则返回 {@code null}。
     *         （如果实现支持 null 值，返回 {@code null} 也可能表示映射之前将 {@code null} 与该键关联。）
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键或值为 null，且此映射不允许 null 键或值
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     * @since 1.8
     */
    default V replace(K key, V value) {
        V curValue;
        if (((curValue = get(key)) != null) || containsKey(key)) {
            curValue = put(key, value);
        }
        return curValue;
    }

    /**
     * 如果指定的键尚未与值关联（或映射到 {@code null}），
     * 则尝试使用给定的映射函数计算其值，并将其录入此映射中，
     * 除非计算结果为 {@code null}。
     *
     * <p>如果函数返回 {@code null}，则不记录任何映射关系。
     * 如果函数本身抛出（未检查的）异常，则异常会被重新抛出，且不记录任何映射关系。
     * 最常见的用法是构造一个新对象，作为初始映射值或记忆化结果，例如：
     *
     * <pre> {@code
     * map.computeIfAbsent(key, k -> new Value(f(k)));
     * }</pre>
     *
     * <p>或者实现一个多值映射 {@code Map<K,Collection<V>>}，支持每个键多个值：
     *
     * <pre> {@code
     * map.computeIfAbsent(key, k -> new HashSet<V>()).add(v);
     * }</pre>
     *
     *
     * @implSpec
     * 对于此 {@code map}，默认实现等效于以下步骤，
     * 然后返回当前值，如果现在不存在则返回 {@code null}：
     *
     * <pre> {@code
     * if (map.get(key) == null) {
     *     V newValue = mappingFunction.apply(key);
     *     if (newValue != null)
     *         map.put(key, newValue);
     * }
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     * 特别是，{@link java.util.concurrent.ConcurrentMap} 子接口的所有实现都必须说明，
     * 当值不存在时，函数是否仅以原子方式应用一次。
     *
     * @param key 要与指定值相关联的键
     * @param mappingFunction 用于计算值的函数
     * @return 与指定键关联的当前（已存在或计算的）值，如果计算值为 null，则返回 null
     * @throws NullPointerException 如果指定的键为 null 且此映射不支持 null 键，或者 mappingFunction为 null
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default V computeIfAbsent(K key,
            Function<? super K, ? extends V> mappingFunction) {
        Objects.requireNonNull(mappingFunction);
        V v;
        if ((v = get(key)) == null) {
            V newValue;
            if ((newValue = mappingFunction.apply(key)) != null) {
                put(key, newValue);
                return newValue;
            }
        }

        return v;
    }

    /**
     * 如果指定键的值存在且非空，则尝试使用该键及其当前映射值计算新的映射关系。
     *
     * <p>如果函数返回 {@code null}，则移除该映射关系。
     * 如果函数本身抛出（未检查的）异常，则异常会被重新抛出，且当前映射保持不变。
     *
     * @implSpec
     * 默认实现等效于对此 {@code map} 执行以下步骤，
     * 然后返回当前值，如果现在不存在则返回 {@code null}：
     *
     * <pre> {@code
     * if (map.get(key) != null) {
     *     V oldValue = map.get(key);
     *     V newValue = remappingFunction.apply(key, oldValue);
     *     if (newValue != null)
     *         map.put(key, newValue);
     *     else
     *         map.remove(key);
     * }
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     * 特别是，{@link java.util.concurrent.ConcurrentMap} 子接口的所有实现都必须说明，
     * 当值不存在时，函数是否仅以原子方式应用一次。
     *
     * @param key 要与指定值相关联的键
     * @param remappingFunction 用于计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws NullPointerException 如果指定的键为 null 且此映射不支持 null 键，或者 remappingFunction为 null
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default V computeIfPresent(K key,
            BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        V oldValue;
        if ((oldValue = get(key)) != null) {
            V newValue = remappingFunction.apply(key, oldValue);
            if (newValue != null) {
                put(key, newValue);
                return newValue;
            } else {
                remove(key);
                return null;
            }
        } else {
            return null;
        }
    }

    /**
     * 尝试为指定的键及其当前映射的值（如果没有当前映射则为 {@code null}）计算映射关系。
     * 例如，要创建或向值映射追加 {@code String} 消息：
     *
     * <pre> {@code
     * map.compute(key, (k, v) -> (v == null) ? msg : v.concat(msg))}</pre>
     * （{@link #merge merge()} 方法通常更简单地用于此类目的。）
     *
     * <p>如果函数返回 {@code null}，则映射关系被移除（或如果初始不存在则保持不存在）。
     * 如果函数本身抛出（未检查的）异常，则异常被重新抛出，当前映射保持不变。
     *
     * @implSpec
     * 默认实现等效于对此 {@code map} 执行以下步骤，
     * 然后返回当前值，如果不存在则返回 {@code null}：
     *
     * <pre> {@code
     * V oldValue = map.get(key);
     * V newValue = remappingFunction.apply(key, oldValue);
     * if (oldValue != null ) {
     *    if (newValue != null)
     *       map.put(key, newValue);
     *    else
     *       map.remove(key);
     * } else {
     *    if (newValue != null)
     *       map.put(key, newValue);
     *    else
     *       return null;
     * }
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     * 特别是，{@link java.util.concurrent.ConcurrentMap}子接口的所有实现都必须说明，
     * 当值不存在时，函数是否仅以原子方式应用一次。
     *
     * @param key 要与指定值相关联的键
     * @param remappingFunction 用于计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws NullPointerException 如果指定的键为 null 且此映射不支持 null 键，或者 remappingFunction 为 null
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @since 1.8
     */
    default V compute(K key,
            BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        V oldValue = get(key);

        V newValue = remappingFunction.apply(key, oldValue);
        if (newValue == null) {
            // delete mapping
            if (oldValue != null || containsKey(key)) {
                // something to remove
                remove(key);
                return null;
            } else {
                // nothing to do. Leave things as they were.
                return null;
            }
        } else {
            // add or replace old mapping
            put(key, newValue);
            return newValue;
        }
    }

    /**
     * 如果指定键尚未与值关联或与 null 关联，则将其与给定的非 null 值关联。
     * 否则，用给定重映射函数的结果替换关联的值，如果结果为 {@code null} 则移除映射关系。
     * 此方法可用于组合键的多个映射值。
     * 例如，要创建或向值映射追加 {@code String msg}：
     *
     * <pre> {@code
     * map.merge(key, msg, String::concat)
     * }</pre>
     *
     * <p>如果函数返回 {@code null}，则移除映射关系。
     * 如果函数本身抛出（未检查的）异常，则异常会被重新抛出，且当前映射保持不变。
     *
     * @implSpec
     * 默认实现等效于对此 {@code map} 执行以下步骤，
     * 然后返回当前值，如果不存在则返回 {@code null}：
     *
     * <pre> {@code
     * V oldValue = map.get(key);
     * V newValue = (oldValue == null) ? value :
     *              remappingFunction.apply(oldValue, value);
     * if (newValue == null)
     *     map.remove(key);
     * else
     *     map.put(key, newValue);
     * }</pre>
     *
     * <p>默认实现不对此方法的同步性或原子性属性做任何保证。
     * 任何提供原子性保证的实现都必须重写此方法并记录其并发特性。
     * 特别是，{@link java.util.concurrent.ConcurrentMap} 子接口的所有实现都必须说明，
     * 当值不存在时，函数是否仅以原子方式应用一次。
     *
     * @param key 要与结果值关联的键
     * @param value 要与现有值合并的非 null 值，或者，如果没有现有值或现有值为 null，则与键关联的值
     * @param remappingFunction 在值存在时重新计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws UnsupportedOperationException 如果此映射不支持 {@code put} 操作
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws ClassCastException 如果指定键或值的类别阻止它存储在此映射中
     *         (<a href="{@docRoot}/java/util/Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键为 null 且此映射不支持 null 键，或者值或重映射函数为 null
     * @since 1.8
     */
    default V merge(K key, V value,
            BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        Objects.requireNonNull(value);
        V oldValue = get(key);
        V newValue = (oldValue == null) ? value :
                   remappingFunction.apply(oldValue, value);
        if(newValue == null) {
            remove(key);
        } else {
            put(key, newValue);
        }
        return newValue;
    }
}
