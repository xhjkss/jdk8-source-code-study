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

package java.util.concurrent;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * 提供线程安全和原子性保证的 {@link java.util.Map} 接口。
 *
 * <p>内存一致性影响：
 * 与其他并发集合一样，在一个线程中将对象放入{@code ConcurrentMap}作为键或值的操作
 * <a href="package-summary.html#MemoryVisibility"><i>先行发生于</i></a>
 * 在另一个线程中访问或移除该对象的操作。
 *
 * <p>此接口是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java 集合框架</a>的成员。
 *
 * @since 1.5
 * @author Doug Lea
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 */
public interface ConcurrentMap<K, V> extends Map<K, V> {

    /**
     * {@inheritDoc}
     *
     * @implNote 此实现假定 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws ClassCastException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default V getOrDefault(Object key, V defaultValue) {
        V v;
        return ((v = get(key)) != null) ? v : defaultValue;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec 默认实现等效于，对于此
     * {@code map}:
     * <pre> {@code
     * for ((Map.Entry<K, V> entry : map.entrySet())
     *     action.accept(entry.getKey(), entry.getValue());
     * }</pre>
     *
     * @implNote 默认实现假设由{@code getKey()}或{@code getValue()}
     * 抛出的{@code IllegalStateException}表明条目已被移除且无法处理。
     * 操作将继续处理后续条目。
     *
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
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
                continue;
            }
            action.accept(k, v);
        }
    }

    /**
     * 如果指定的键尚未与值关联，则将其与给定值关联。
     * 这等效于
     *  <pre> {@code
     * if (!map.containsKey(key))
     *   return map.put(key, value);
     * else
     *   return map.get(key);
     * }</pre>
     *
     * 不同之处在于该操作是原子性执行的。
     *
     * @implNote 此实现有意重新抽象了{@code Map}中提供的不适当默认实现。
     *
     * @param key 要与指定值关联的键
     * @param value 要与指定键关联的值
     * @return 与指定键关联的先前值，如果没有该键的映射，则返回{@code null}。
     *         (如果实现支持null值，{@code null}返回值也可能表示该映射之前将{@code null}与该键关联。)
     * @throws UnsupportedOperationException 如果此映射不支持{@code put}操作
     * @throws ClassCastException 如果指定键或值的类阻止它存储在此映射中
     * @throws NullPointerException 如果指定的键或值为null，且此映射不允许null键或值
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     */
     V putIfAbsent(K key, V value);

    /**
     * 仅当键当前映射到给定值时才移除该键的条目。
     * 这等效于
     *  <pre> {@code
     * if (map.containsKey(key) && Objects.equals(map.get(key), value)) {
     *   map.remove(key);
     *   return true;
     * } else
     *   return false;
     * }</pre>
     *
     * 不同之处在于该操作是原子性执行的。
     *
     * @implNote 此实现有意重新抽象了{@code Map}中提供的不适当默认实现。
     *
     * @param key 与指定值关联的键
     * @param value 期望与指定键关联的值
     * @return {@code true} 如果值被移除
     * @throws UnsupportedOperationException 如果此映射不支持{@code remove}操作
     * @throws ClassCastException 如果键或值的类型对此映射不适用
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定的键或值为null，且此映射不允许null键或值
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     */
    boolean remove(Object key, Object value);

    /**
     * 仅当键当前映射到给定值时才替换该键的条目。
     * 这等效于
     *  <pre> {@code
     * if (map.containsKey(key) && Objects.equals(map.get(key), oldValue)) {
     *   map.put(key, newValue);
     *   return true;
     * } else
     *   return false;
     * }</pre>
     *
     * 不同之处在于该操作是原子性执行的。
     *
     * @implNote 此实现有意重新抽象了
     * {@code Map}中提供的不适当默认实现。
     *
     * @param key 与指定值关联的键
     * @param oldValue 期望与指定键关联的值
     * @param newValue 要与指定键关联的新值
     * @return {@code true} 如果值被替换
     * @throws UnsupportedOperationException 如果此映射不支持{@code put}操作
     * @throws ClassCastException 如果指定键或值的类阻止它存储在此映射中
     * @throws NullPointerException 如果指定的键或值为null，且此映射不允许null键或值
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     */
    boolean replace(K key, V oldValue, V newValue);

    /**
     * 仅当键当前映射到某个值时才替换该键的条目。
     * 这等效于
     *  <pre> {@code
     * if (map.containsKey(key)) {
     *   return map.put(key, value);
     * } else
     *   return null;
     * }</pre>
     *
     * 不同之处在于该操作是原子性执行的。
     *
     * @implNote 此实现有意重新抽象了{@code Map}中提供的不适当默认实现。
     *
     * @param key 要与指定值关联的键
     * @param value 要与指定键关联的值
     * @return 与指定键关联的先前值，如果没有该键的映射，则返回{@code null}。
     *         (如果实现支持null值，{@code null}返回值也可能表示该映射之前将{@code null}与该键关联。)
     * @throws UnsupportedOperationException 如果此映射不支持{@code put}操作
     * @throws ClassCastException 如果指定键或值的类阻止它存储在此映射中
     * @throws NullPointerException 如果指定的键或值为null，且此映射不允许null键或值
     * @throws IllegalArgumentException 如果指定键或值的某些属性阻止它存储在此映射中
     */
    V replace(K key, V value);

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * <p>默认实现等效于，对于此 {@code map}：
     * <pre> {@code
     * for ((Map.Entry<K, V> entry : map.entrySet())
     *     do {
     *        K k = entry.getKey();
     *        V v = entry.getValue();
     *     } while(!replace(k, v, function.apply(k, v)));
     * }</pre>
     *
     * 当多个线程尝试更新时，默认实现可能会重试这些步骤，包括可能对给定键重复调用函数。
     *
     * <p>此实现假设 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null 明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @throws ClassCastException {@inheritDoc}
     * @throws IllegalArgumentException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        Objects.requireNonNull(function);
        forEach((k,v) -> {
            while(!replace(k, v, function.apply(k, v))) {
                // v changed or k is gone
                if ( (v = get(k)) == null) {
                    // k is no longer in the map.
                    break;
                }
            }
        });
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 默认实现等效于执行以下步骤，对于此
     * {@code map}，然后返回当前值或如果现在不存在则返回{@code null}：
     *
     * <pre> {@code
     * if (map.get(key) == null) {
     *     V newValue = mappingFunction.apply(key);
     *     if (newValue != null)
     *         return map.putIfAbsent(key, newValue);
     * }
     * }</pre>
     *
     * 当多个线程尝试更新时，默认实现可能会重试这些步骤，包括可能多次调用映射函数。
     *
     * <p>此实现假设 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null 明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default V computeIfAbsent(K key,
            Function<? super K, ? extends V> mappingFunction) {
        Objects.requireNonNull(mappingFunction);
        V v, newValue;
        return ((v = get(key)) == null &&
                (newValue = mappingFunction.apply(key)) != null &&
                (v = putIfAbsent(key, newValue)) == null) ? newValue : v;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 默认实现等效于执行以下步骤，对于此{@code map}，然后返回当前值或如果现在不存在则返回{@code null}：
     *
     * <pre> {@code
     * if (map.get(key) != null) {
     *     V oldValue = map.get(key);
     *     V newValue = remappingFunction.apply(key, oldValue);
     *     if (newValue != null)
     *         map.replace(key, oldValue, newValue);
     *     else
     *         map.remove(key, oldValue);
     * }
     * }</pre>
     *
     * 当多个线程尝试更新时，默认实现可能会重试这些步骤，包括可能多次调用重映射函数。
     *
     * <p>此实现假设 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null 明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default V computeIfPresent(K key,
            BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        V oldValue;
        while((oldValue = get(key)) != null) {
            V newValue = remappingFunction.apply(key, oldValue);
            if (newValue != null) {
                if (replace(key, oldValue, newValue))
                    return newValue;
            } else if (remove(key, oldValue))
               return null;
        }
        return oldValue;
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 默认实现等效于执行以下步骤，对于此{@code map}，然后返回当前值或如果不存在则返回{@code null}：
     *
     * <pre> {@code
     * V oldValue = map.get(key);
     * V newValue = remappingFunction.apply(key, oldValue);
     * if (oldValue != null ) {
     *    if (newValue != null)
     *       map.replace(key, oldValue, newValue);
     *    else
     *       map.remove(key, oldValue);
     * } else {
     *    if (newValue != null)
     *       map.putIfAbsent(key, newValue);
     *    else
     *       return null;
     * }
     * }</pre>
     *
     * 当多个线程尝试更新时，默认实现可能会重试这些步骤，包括可能多次调用重映射函数。
     *
     * <p>此实现假设 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null 明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default V compute(K key,
            BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        V oldValue = get(key);
        for(;;) {
            V newValue = remappingFunction.apply(key, oldValue);
            if (newValue == null) {
                // delete mapping
                if (oldValue != null || containsKey(key)) {
                    // something to remove
                    if (remove(key, oldValue)) {
                        // removed the old value as expected
                        return null;
                    }

                    // some other value replaced old value. try again.
                    oldValue = get(key);
                } else {
                    // nothing to do. Leave things as they were.
                    return null;
                }
            } else {
                // add or replace old mapping
                if (oldValue != null) {
                    // replace
                    if (replace(key, oldValue, newValue)) {
                        // replaced as expected.
                        return newValue;
                    }

                    // some other value replaced old value. try again.
                    oldValue = get(key);
                } else {
                    // add (replace if oldValue was null)
                    if ((oldValue = putIfAbsent(key, newValue)) == null) {
                        // replaced
                        return newValue;
                    }

                    // some other value replaced old value. try again.
                }
            }
        }
    }


    /**
     * {@inheritDoc}
     *
     * @implSpec
     * 默认实现等效于执行以下步骤，对于此{@code map}，然后返回当前值或如果不存在则返回{@code null}：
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
     * <p>当多个线程尝试更新时，默认实现可能会重试这些步骤，包括可能多次调用重映射函数。
     *
     * <p>此实现假设 ConcurrentMap 不能包含 null 值，且 {@code get()} 返回 null 明确表示键不存在。
     * 支持 null 值的实现<strong>必须</strong>重写此默认实现。
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     * @since 1.8
     */
    @Override
    default V merge(K key, V value,
            BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        Objects.requireNonNull(value);
        V oldValue = get(key);
        for (;;) {
            if (oldValue != null) {
                V newValue = remappingFunction.apply(oldValue, value);
                if (newValue != null) {
                    if (replace(key, oldValue, newValue))
                        return newValue;
                } else if (remove(key, oldValue)) {
                    return null;
                }
                oldValue = get(key);
            } else {
                if ((oldValue = putIfAbsent(key, value)) == null) {
                    return value;
                }
            }
        }
    }
}
