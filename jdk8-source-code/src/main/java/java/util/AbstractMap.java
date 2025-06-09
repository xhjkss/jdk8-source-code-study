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
import java.util.Map.Entry;

/**
 * 这个类提供了<tt>Map</tt>接口的骨架实现，以减少实现此接口所需的工作量。
 *
 * <p>要实现一个不可修改的映射，程序员只需扩展此类并为<tt>entrySet</tt>方法提供实现，该方法返回映射映射的集合视图。
 * 通常，返回的集合将基于<tt>AbstractSet</tt>实现。
 * 此集合不应支持<tt>add</tt>或<tt>remove</tt>方法，其迭代器也不应支持<tt>remove</tt>方法。
 *
 * <p>要实现可修改的映射，程序员必须额外重写此类的<tt>put</tt>方法
 * （否则会抛出<tt>UnsupportedOperationException</tt>异常），
 * 并且<tt>entrySet().iterator()</tt>返回的迭代器必须额外实现其<tt>remove</tt>方法。
 *
 * <p>按照<tt>Map</tt>接口规范中的建议，程序员通常应该提供一个无参数构造函数和一个映射构造函数。
 *
 * <p>本类中每个非抽象方法的文档都详细描述了其实现。如果所实现的映射允许更高效的实现，则可以重写每个这些方法。
 *
 * <p>此类是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 *
 * @author  Josh Bloch
 * @author  Neal Gafter
 * @see Map
 * @see Collection
 * @since 1.2
 */

public abstract class AbstractMap<K,V> implements Map<K,V> {
    /**
     * 唯一构造函数。
     * （供子类构造函数调用，通常是隐式的。）
     */
    protected AbstractMap() {
    }

    // Query Operations

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现返回 <tt>entrySet().size()</tt>。
     */
    public int size() {
        return entrySet().size();
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现返回 <tt>size() == 0</tt>。
     */
    public boolean isEmpty() {
        return size() == 0;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现遍历 <tt>entrySet()</tt> 查具有指定值的条目。
     * 如果找到这样的条目，则返回 <tt>true</tt>。
     * 如果迭代结束而没有找到这样的条目，则返回 <tt>false</tt>。
     * 请注意，这个实现需要与映射大小成线性比例的时间。
     *
     * @throws ClassCastException   {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     */
    public boolean containsValue(Object value) {
        Iterator<Entry<K,V>> i = entrySet().iterator();
        if (value==null) {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (e.getValue()==null)
                    return true;
            }
        } else {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (value.equals(e.getValue()))
                    return true;
            }
        }
        return false;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现遍历 <tt>entrySet()</tt> 查找具有指定键的条目。
     * 如果找到这样的条目，则返回 <tt>true</tt>。
     * 如果迭代结束而没有找到这样的条目，则返回 <tt>false</tt>。
     * 请注意，这个实现需要与映射大小成线性比例的时间；许多实现会重写此方法。
     *
     * @throws ClassCastException   {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     */
    public boolean containsKey(Object key) {
        Iterator<Map.Entry<K,V>> i = entrySet().iterator();
        if (key==null) {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (e.getKey()==null)
                    return true;
            }
        } else {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (key.equals(e.getKey()))
                    return true;
            }
        }
        return false;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现遍历 <tt>entrySet()</tt> 查找具有指定键的条目。
     * 如果找到这样的条目，则返回该条目的值。
     * 如果迭代结束而没有找到这样的条目，则返回 <tt>null</tt>。
     * 请注意，这个实现需要与映射大小成线性比例的时间；许多实现会重写此方法。
     *
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     */
    public V get(Object key) {
        Iterator<Entry<K,V>> i = entrySet().iterator();
        if (key==null) {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (e.getKey()==null)
                    return e.getValue();
            }
        } else {
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                if (key.equals(e.getKey()))
                    return e.getValue();
            }
        }
        return null;
    }


    // Modification Operations

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现始终抛出
     * <tt>UnsupportedOperationException</tt>异常。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     * @throws IllegalArgumentException      {@inheritDoc}
     */
    public V put(K key, V value) {
        throw new UnsupportedOperationException();
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现遍历 <tt>entrySet()</tt> 查找具有指定键的条目。
     * 如果找到这样的条目，会通过该条目的<tt>getValue</tt> 操作获取其值，
     * 然后通过迭代器的<tt>remove</tt> 操作从集合（和底层映射）中移除该条目，并返回保存的值。
     * 如果迭代结束而没有找到这样的条目，则返回 <tt>null</tt>。
     * 请注意，这个实现需要与映射大小成线性比例的时间；许多实现会重写此方法。
     *
     * <p>请注意，如果 <tt>entrySet</tt> 迭代器不支持 <tt>remove</tt>方法，并且此映射包含指定键的映射，
     * 则此实现会抛出<tt>UnsupportedOperationException</tt>。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     */
    public V remove(Object key) {
        Iterator<Entry<K,V>> i = entrySet().iterator();
        Entry<K,V> correctEntry = null;
        if (key==null) {
            while (correctEntry==null && i.hasNext()) {
                Entry<K,V> e = i.next();
                if (e.getKey()==null)
                    correctEntry = e;
            }
        } else {
            while (correctEntry==null && i.hasNext()) {
                Entry<K,V> e = i.next();
                if (key.equals(e.getKey()))
                    correctEntry = e;
            }
        }

        V oldValue = null;
        if (correctEntry !=null) {
            oldValue = correctEntry.getValue();
            i.remove();
        }
        return oldValue;
    }


    // Bulk Operations

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现遍历指定映射的
     * <tt>entrySet()</tt>集合，并对迭代返回的每个条目调用一次此映射的<tt>put</tt>操作。
     *
     * <p>请注意，如果此映射不支持<tt>put</tt>操作并且指定映射非空，
     * 则此实现会抛出<tt>UnsupportedOperationException</tt>异常。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     * @throws IllegalArgumentException      {@inheritDoc}
     */
    public void putAll(Map<? extends K, ? extends V> m) {
        for (Map.Entry<? extends K, ? extends V> e : m.entrySet())
            put(e.getKey(), e.getValue());
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现调用 <tt>entrySet().clear()</tt>。
     *
     * <p>请注意，如果 <tt>entrySet</tt> 不支持 <tt>clear</tt> 操作，
     * 则此实现会抛出 <tt>UnsupportedOperationException</tt> 异常。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     */
    public void clear() {
        entrySet().clear();
    }


    // Views

    /**
     * 这些字段中的每一个都在第一次请求相应视图时被初始化为包含该视图的实例。
     * 这些视图是无状态的，因此没有理由创建多个视图实例。
     *
     * <p>由于访问这些字段时不执行任何同步操作，
     * 因此期望使用这些字段的java.util.Map视图类没有非final字段（或者除了outer-this之外没有任何字段）。
     * 遵守这个规则将使这些字段上的竞争变得良性。
     *
     * <p>实现必须只读取字段一次，如下所示：
     *
     * <pre> {@code
     * public Set<K> keySet() {
     *   Set<K> ks = keySet;  // 单次有竞争的读取
     *   if (ks == null) {
     *     ks = new KeySet();
     *     keySet = ks;
     *   }
     *   return ks;
     * }
     *}</pre>
     */
    transient Set<K>        keySet;
    transient Collection<V> values;

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现返回一个子类化 {@link AbstractSet} 的集合。
     * 子类的迭代器方法返回一个此映射的 <tt>entrySet()</tt> 迭代器的"包装对象"。
     * <tt>size</tt> 方法委托给此映射的 <tt>size</tt> 方法，
     * 而 <tt>contains</tt> 方法委托给此映射的 <tt>containsKey</tt> 方法。
     *
     * <p>该集合在首次调用此方法时创建，并在所有后续调用中返回。
     * 不执行任何同步操作，因此存在微小可能性：对此方法的多次调用可能不会都返回相同的集合。
     */
    public Set<K> keySet() {
        Set<K> ks = keySet;
        if (ks == null) {
            ks = new AbstractSet<K>() {
                public Iterator<K> iterator() {
                    return new Iterator<K>() {
                        private Iterator<Entry<K,V>> i = entrySet().iterator();

                        public boolean hasNext() {
                            return i.hasNext();
                        }

                        public K next() {
                            return i.next().getKey();
                        }

                        public void remove() {
                            i.remove();
                        }
                    };
                }

                public int size() {
                    return AbstractMap.this.size();
                }

                public boolean isEmpty() {
                    return AbstractMap.this.isEmpty();
                }

                public void clear() {
                    AbstractMap.this.clear();
                }

                public boolean contains(Object k) {
                    return AbstractMap.this.containsKey(k);
                }
            };
            keySet = ks;
        }
        return ks;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 此实现返回一个子类化 {@link AbstractCollection} 的集合。
     * 子类的迭代器方法返回一个此映射的 <tt>entrySet()</tt> 迭代器的"包装对象"。
     * <tt>size</tt> 方法委托给此映射的 <tt>size</tt> 方法，
     * 而 <tt>contains</tt> 方法委托给此映射的 <tt>containsValue</tt> 方法。
     *
     * <p>该集合在首次调用此方法时创建，并在所有后续调用中返回。
     * 不执行任何同步操作，因此存在微小可能性：对此方法的多次调用可能不会都返回相同的集合。
     */
    public Collection<V> values() {
        Collection<V> vals = values;
        if (vals == null) {
            vals = new AbstractCollection<V>() {
                public Iterator<V> iterator() {
                    return new Iterator<V>() {
                        private Iterator<Entry<K,V>> i = entrySet().iterator();

                        public boolean hasNext() {
                            return i.hasNext();
                        }

                        public V next() {
                            return i.next().getValue();
                        }

                        public void remove() {
                            i.remove();
                        }
                    };
                }

                public int size() {
                    return AbstractMap.this.size();
                }

                public boolean isEmpty() {
                    return AbstractMap.this.isEmpty();
                }

                public void clear() {
                    AbstractMap.this.clear();
                }

                public boolean contains(Object v) {
                    return AbstractMap.this.containsValue(v);
                }
            };
            values = vals;
        }
        return vals;
    }

    public abstract Set<Entry<K,V>> entrySet();


    // Comparison and hashing

    /**
     * 将指定对象与此映射进行相等性比较。
     * 如果给定对象也是映射且两个映射表示相同的映射关系，则返回<tt>true</tt>。
     * 更正式地说，如果两个映射
     * <tt>m1</tt>和<tt>m2</tt>满足<tt>m1.entrySet().equals(m2.entrySet())</tt>，则它们表示相同的映射关系。
     * 这确保了<tt>equals</tt>方法在不同的<tt>Map</tt>接口实现之间正常工作。
     *
     * @implSpec
     * 此实现首先检查指定对象是否为此映射；
     * 如果是，则返回<tt>true</tt>。然后，它检查指定对象是否为映射，且其大小与此映射的大小相同；
     * 如果不是，则返回<tt>false</tt>。
     * 如果是，它会遍历此映射的<tt>entrySet</tt>集合，并检查指定映射是否包含此映射所包含的每个映射关系。
     * 如果指定映射未能包含这样的映射关系，则返回<tt>false</tt>。
     * 如果迭代完成，则返回<tt>true</tt>。
     *
     * @param o 要与此映射进行相等性比较的对象
     * @return 如果指定对象等于此映射，则返回<tt>true</tt>
     */
    public boolean equals(Object o) {
        if (o == this)
            return true;

        if (!(o instanceof Map))
            return false;
        Map<?,?> m = (Map<?,?>) o;
        if (m.size() != size())
            return false;

        try {
            Iterator<Entry<K,V>> i = entrySet().iterator();
            while (i.hasNext()) {
                Entry<K,V> e = i.next();
                K key = e.getKey();
                V value = e.getValue();
                if (value == null) {
                    if (!(m.get(key)==null && m.containsKey(key)))
                        return false;
                } else {
                    if (!value.equals(m.get(key)))
                        return false;
                }
            }
        } catch (ClassCastException unused) {
            return false;
        } catch (NullPointerException unused) {
            return false;
        }

        return true;
    }

    /**
     * 返回此映射的哈希码值。
     * 映射的哈希码被定义为映射的<tt>entrySet()</tt>视图中每个条目的哈希码的总和。
     * 这确保了对于任意两个映射<tt>m1</tt>和<tt>m2</tt>，
     * 如果<tt>m1.equals(m2)</tt>，则<tt>m1.hashCode()==m2.hashCode()</tt>，
     * 符合{@link Object#hashCode}的一般约定。
     *
     * @implSpec
     * 此实现遍历<tt>entrySet()</tt>，对集合中的每个元素（条目）调用{@link Map.Entry#hashCode hashCode()}方法，并将结果相加。
     *
     * @return 此映射的哈希码值
     * @see Map.Entry#hashCode()
     * @see Object#equals(Object)
     * @see Set#equals(Object)
     */
    public int hashCode() {
        int h = 0;
        Iterator<Entry<K,V>> i = entrySet().iterator();
        while (i.hasNext())
            h += i.next().hashCode();
        return h;
    }

    /**
     * 返回此映射的字符串表示形式。
     * 字符串表示形式由映射的<tt>entrySet</tt>视图的迭代器返回的键值映射列表组成，并用大括号（<tt>"{}"</tt>）括起来。
     * 相邻的映射通过字符<tt>", "</tt>（逗号和空格）分隔。
     * 每个键值映射表示为键后跟等号（<tt>"="</tt>），然后是关联值。
     * 键和值通过{@link String#valueOf(Object)}转换为字符串。
     *
     * @return 此映射的字符串表示形式
     */
    public String toString() {
        Iterator<Entry<K,V>> i = entrySet().iterator();
        if (! i.hasNext())
            return "{}";

        StringBuilder sb = new StringBuilder();
        sb.append('{');
        for (;;) {
            Entry<K,V> e = i.next();
            K key = e.getKey();
            V value = e.getValue();
            sb.append(key   == this ? "(this Map)" : key);
            sb.append('=');
            sb.append(value == this ? "(this Map)" : value);
            if (! i.hasNext())
                return sb.append('}').toString();
            sb.append(',').append(' ');
        }
    }

    /**
     * 返回此 <tt>AbstractMap</tt> 实例的浅表副本：键和值本身不会被克隆。
     *
     * @return 此映射的浅表副本
     */
    protected Object clone() throws CloneNotSupportedException {
        AbstractMap<?,?> result = (AbstractMap<?,?>)super.clone();
        result.keySet = null;
        result.values = null;
        return result;
    }

    /**
     * SimpleEntry和SimpleImmutableEntry的实用方法。
     * 测试相等性，检查空值。
     *
     * 注意：在JDK-8015417解决之前，不要用Object.equals替换此方法。
     */
    private static boolean eq(Object o1, Object o2) {
        return o1 == null ? o2 == null : o1.equals(o2);
    }

    /**
     * 实现说明：SimpleEntry和SimpleImmutableEntry是两个不相关的独立类，尽管它们共享一些代码。
     * 由于在子类中无法添加或移除字段的final修饰符，它们不能共享表示，
     * 而且重复的代码量太小，不足以证明有必要暴露一个公共抽象类。
     */

    /**
     * 维护一个键和一个值的条目。值可以通过<tt>setValue</tt>方法更改。
     * 此类便于构建自定义映射实现的过程。
     * 例如，在方法<tt>Map.entrySet().toArray</tt>中返回<tt>SimpleEntry</tt>实例的数组可能会很方便。
     *
     * @since 1.6
     */
    public static class SimpleEntry<K,V>
        implements Entry<K,V>, java.io.Serializable
    {
        private static final long serialVersionUID = -8499721149061103585L;

        private final K key;
        private V value;

        /**
         * 创建表示从指定键到指定值的映射的条目。
         *
         * @param key 由此条目表示的键
         * @param value 由此条目表示的值
         */
        public SimpleEntry(K key, V value) {
            this.key   = key;
            this.value = value;
        }

        /**
         * 创建表示与指定条目相同映射的条目。
         *
         * @param entry 要复制的条目
         */
        public SimpleEntry(Entry<? extends K, ? extends V> entry) {
            this.key   = entry.getKey();
            this.value = entry.getValue();
        }

        /**
         * 返回对应此条目的键。
         *
         * @return 对应此条目的键
         */
        public K getKey() {
            return key;
        }

        /**
         * 返回对应此条目的值。
         *
         * @return 对应此条目的值
         */
        public V getValue() {
            return value;
        }

        /**
         * 将此条目对应的值替换为指定的值。
         *
         * @param value 要存储在此条目中的新值
         * @return 条目的旧值
         */
        public V setValue(V value) {
            V oldValue = this.value;
            this.value = value;
            return oldValue;
        }

        /**
         * 比较指定对象与此条目是否相等。
         * 如果给定对象也是一个映射条目且两个条目表示相同的映射关系，则返回{@code true}。
         * 更正式地说，如果两个条目{@code e1}和{@code e2}表示相同的映射关系，
         * 则满足<pre>
         *   (e1.getKey()==null ?
         *    e2.getKey()==null :
         *    e1.getKey().equals(e2.getKey()))
         *   &amp;&amp;
         *   (e1.getValue()==null ?
         *    e2.getValue()==null :
         *    e1.getValue().equals(e2.getValue()))</pre>
         * 这确保了{@code equals}方法能够在{@code Map.Entry}接口的不同实现之间正常工作。
         *
         * @param o 要与此映射条目进行相等性比较的对象
         * @return 如果指定对象等于此映射条目，则返回{@code true}
         * @see    #hashCode
         */
        public boolean equals(Object o) {
            if (!(o instanceof Map.Entry))
                return false;
            Map.Entry<?,?> e = (Map.Entry<?,?>)o;
            return eq(key, e.getKey()) && eq(value, e.getValue());
        }

        /**
         * 返回此映射条目的哈希码值。映射条目
         * {@code e}的哈希码定义为：<pre>
         *   (e.getKey()==null   ? 0 : e.getKey().hashCode()) ^
         *   (e.getValue()==null ? 0 : e.getValue().hashCode())</pre>
         * 这确保了对于任何两个条目
         * {@code e1}和{@code e2}，如果{@code e1.equals(e2)}，则
         * {@code e1.hashCode()==e2.hashCode()}，正如
         * {@link Object#hashCode}的一般契约所要求的。
         *
         * @return 此映射条目的哈希码值
         * @see    #equals
         */
        public int hashCode() {
            return (key   == null ? 0 :   key.hashCode()) ^
                   (value == null ? 0 : value.hashCode());
        }

        /**
         * 返回此映射条目的字符串表示形式。
         * 此实现返回此条目的键的字符串表示形式，后跟等号字符("<tt>=</tt>")，再后跟此条目的值的字符串表示形式。
         *
         * @return 此映射条目的字符串表示形式
         */
        public String toString() {
            return key + "=" + value;
        }

    }

    /**
     * 维护不可变的键和值的条目。此类
     * 不支持方法 <tt>setValue</tt>。
     * 此类可能在返回键值映射的线程安全快照的方法中非常方便。
     *
     * @since 1.6
     */
    public static class SimpleImmutableEntry<K,V>
        implements Entry<K,V>, java.io.Serializable
    {
        private static final long serialVersionUID = 7138329143949025153L;

        private final K key;
        private final V value;

        /**
         * 创建表示从指定键到指定值的映射的条目。
         *
         * @param key 由此条目表示的键
         * @param value 由此条目表示的值
         */
        public SimpleImmutableEntry(K key, V value) {
            this.key   = key;
            this.value = value;
        }

        /**
         * 创建表示与指定条目相同映射的条目。
         *
         * @param entry 要复制的条目
         */
        public SimpleImmutableEntry(Entry<? extends K, ? extends V> entry) {
            this.key   = entry.getKey();
            this.value = entry.getValue();
        }

        /**
         * 返回对应此条目的键。
         *
         * @return 对应此条目的键
         */
        public K getKey() {
            return key;
        }

        /**
         * 返回对应此条目的值。
         *
         * @return 对应此条目的值
         */
        public V getValue() {
            return value;
        }

        /**
         * 将此条目对应的值替换为指定的值（可选操作）。
         * 此实现简单地抛出<tt>UnsupportedOperationException</tt>异常，因为此类实现的是<i>不可变的</i>映射条目。
         *
         * @param value 要存储在此条目中的新值
         * @return （不返回）
         * @throws UnsupportedOperationException 总是
         */
        public V setValue(V value) {
            throw new UnsupportedOperationException();
        }

        /**
         * 比较指定对象与此条目是否相等。
         * 如果给定对象也是一个映射条目且两个条目表示相同的映射关系，则返回{@code true}。
         * 更正式地说，如果两个条目{@code e1}和{@code e2}表示相同的映射关系，
         * 则满足<pre>
         *   (e1.getKey()==null ?
         *    e2.getKey()==null :
         *    e1.getKey().equals(e2.getKey()))
         *   &amp;&amp;
         *   (e1.getValue()==null ?
         *    e2.getValue()==null :
         *    e1.getValue().equals(e2.getValue()))</pre>
         * 这确保了{@code equals}方法能够在{@code Map.Entry}接口的不同实现之间正常工作。
         *
         * @param o 要与此映射条目进行相等性比较的对象
         * @return {@code true} 如果指定对象等于此映射条目
         * @see    #hashCode
         */
        public boolean equals(Object o) {
            if (!(o instanceof Map.Entry))
                return false;
            Map.Entry<?,?> e = (Map.Entry<?,?>)o;
            return eq(key, e.getKey()) && eq(value, e.getValue());
        }

        /**
         * 返回此映射条目的哈希码值。
         * 映射条目{@code e}的哈希码定义为：<pre>
         *   (e.getKey()==null   ? 0 : e.getKey().hashCode()) ^
         *   (e.getValue()==null ? 0 : e.getValue().hashCode())</pre>
         * 这确保了对于任何两个条目
         * {@code e1}和{@code e2}，如果{@code e1.equals(e2)}，则
         * {@code e1.hashCode()==e2.hashCode()}，正如
         * {@link Object#hashCode}的一般契约所要求的。
         *
         * @return 此映射条目的哈希码值
         * @see    #equals
         */
        public int hashCode() {
            return (key   == null ? 0 :   key.hashCode()) ^
                   (value == null ? 0 : value.hashCode());
        }

        /**
         * 返回此映射条目的字符串表示形式。
         * 此实现返回此条目的键的字符串表示形式，后跟等号字符("<tt>=</tt>")，再后跟此条目的值的字符串表示形式。
         *
         * @return 此映射条目的字符串表示形式
         */
        public String toString() {
            return key + "=" + value;
        }

    }

}
