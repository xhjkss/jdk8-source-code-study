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

package java.util;

/**
 * 一个为处理之前保存元素而设计的集合。
 * 除了基本的{@link java.util.Collection Collection}操作外，队列还提供额外的插入、提取和检查操作。
 * 这些方法都有两种形式：一种在操作失败时抛出异常，另一种返回一个特殊值（根据操作不同，返回{@code null}或{@code false}）。
 * 后一种形式的插入操作专门为有容量限制的{@code Queue}
 * 实现设计；在大多数实现中，插入操作不会失败。
 *
 * <table BORDER CELLPADDING=3 CELLSPACING=1>
 * <caption>Queue方法总结</caption>
 *  <tr>
 *    <td></td>
 *    <td ALIGN=CENTER><em>抛出异常</em></td>
 *    <td ALIGN=CENTER><em>返回特殊值</em></td>
 *  </tr>
 *  <tr>
 *    <td><b>插入</b></td>
 *    <td>{@link Queue#add add(e)}</td>
 *    <td>{@link Queue#offer offer(e)}</td>
 *  </tr>
 *  <tr>
 *    <td><b>移除</b></td>
 *    <td>{@link Queue#remove remove()}</td>
 *    <td>{@link Queue#poll poll()}</td>
 *  </tr>
 *  <tr>
 *    <td><b>检查</b></td>
 *    <td>{@link Queue#element element()}</td>
 *    <td>{@link Queue#peek peek()}</td>
 *  </tr>
 * </table>
 *
 * <p>队列通常（但不一定）以FIFO（先进先出）方式对元素进行排序。
 * 例外情况包括优先队列，它根据提供的比较器或元素的自然顺序对元素进行排序，
 * 以及LIFO队列（或栈）按照LIFO（后进先出）顺序排列元素。
 * 无论使用哪种排序，队列的<em>头部</em>都是通过调用{@link #remove() }或{@link #poll()}将被移除的元素。
 * 在FIFO队列中，所有新元素都被插入到队列的<em>尾部</em>。
 * 其他类型的队列可能使用不同的放置规则。
 * 每个{@code Queue}实现必须指定其排序属性。
 *
 * <p>{@link #offer offer}方法在可能的情况下插入一个元素，否则返回{@code false}。
 * 这与{@link java.util.Collection#add Collection.add}方法不同，后者只能通过抛出未检查异常来表示添加元素失败。
 * {@code offer}方法设计用于当失败是正常而非异常情况时，例如，在固定容量（或"有界"）队列中。
 *
 * <p>{@link #remove()}和{@link #poll()}方法移除并返回队列的头部元素。
 * 具体从队列中移除哪个元素是队列排序策略的功能，这因实现而异。
 * {@code remove()}和{@code poll()}方法仅在队列为空时的行为不同：
 * {@code remove()}方法抛出异常，
 * 而{@code poll()}方法返回{@code null}。
 *
 * <p>{@link #element()}和{@link #peek()}方法返回但不移除队列的头部元素。
 *
 * <p>{@code Queue}接口没有定义<i>阻塞队列方法</i>，这些方法在并发编程中很常见。
 * 这些等待元素出现或空间可用的方法在{@link java.util.concurrent.BlockingQueue}接口中定义，该接口扩展了本接口。
 *
 * <p>{@code Queue}实现通常不允许插入{@code null}元素，尽管某些实现，如{@link LinkedList}，不禁止插入{@code null}。
 * 即使在允许的实现中，也不应该将{@code null}插入到{@code Queue}中，因为{@code null}也被{@code poll}方法用作特殊返回值，表示队列不包含元素。
 *
 * <p>{@code Queue}实现通常不定义基于元素的{@code equals}和{@code hashCode}方法，而是从{@code Object}类继承基于身份的版本，
 * 因为对于具有相同元素但不同排序属性的队列，基于元素的相等性并不总是明确定义的。
 *
 *
 * <p>此接口是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @see java.util.Collection
 * @see LinkedList
 * @see PriorityQueue
 * @see java.util.concurrent.LinkedBlockingQueue
 * @see java.util.concurrent.BlockingQueue
 * @see java.util.concurrent.ArrayBlockingQueue
 * @see java.util.concurrent.LinkedBlockingQueue
 * @see java.util.concurrent.PriorityBlockingQueue
 * @since 1.5
 * @author Doug Lea
 * @param <E> 此集合中保存的元素类型
 */
public interface Queue<E> extends Collection<E> {
    /**
     * 如果可以在不违反容量限制的情况下立即插入指定元素到此队列中，
     * 在成功时返回{@code true}，如果当前没有可用空间则抛出{@code IllegalStateException}。
     *
     * @param e 要添加的元素
     * @return {@code true}（根据{@link Collection#add}的规范）
     * @throws IllegalStateException 如果由于容量限制，此时无法添加元素
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列中
     * @throws NullPointerException 如果指定元素为null，且此队列不允许null元素
     * @throws IllegalArgumentException 如果元素的某些属性阻止它被添加到此队列中
     */
    boolean add(E e);

    /**
     * 如果可以在不违反容量限制的情况下立即将指定元素插入此队列，则执行插入操作。
     * 当使用有容量限制的队列时，此方法通常优于{@link #add}方法，因为后者仅能通过抛出异常来表示元素插入失败。
     *
     * @param e 要添加的元素
     * @return {@code true}如果元素已添加到此队列，否则{@code false}
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列中
     * @throws NullPointerException 如果指定元素为null且此队列不允许null元素
     * @throws IllegalArgumentException 如果此元素的某些属性阻止它被添加到此队列中
     */
    boolean offer(E e);

    /**
     * 检索并移除此队列的头部元素。此方法与{@link #poll poll}的唯一区别是，如果此队列为空，则抛出异常。
     *
     * @return 此队列的头部元素
     * @throws NoSuchElementException 如果此队列为空
     */
    E remove();

    /**
     * 检索并移除此队列的头部元素，如果此队列为空，则返回{@code null}。
     *
     * @return 此队列的头部元素，如果此队列为空则返回{@code null}
     */
    E poll();

    /**
     * 检索但不移除此队列的头部元素。此方法与{@link #peek peek}的唯一区别是，如果此队列为空，则抛出异常。
     *
     * @return 此队列的头部元素
     * @throws NoSuchElementException 如果此队列为空
     */
    E element();

    /**
     * 检索但不移除此队列的头部元素，如果此队列为空，则返回{@code null}。
     *
     * @return 此队列的头部元素，如果此队列为空则返回{@code null}
     */
    E peek();
}
