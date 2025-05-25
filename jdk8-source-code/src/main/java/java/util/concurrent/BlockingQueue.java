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

import java.util.Collection;
import java.util.Queue;

/**
 * 一个{@link java.util.Queue}，它额外支持操作，当检索元素时需要等待队列变为非空，当存储元素时需要等待队列中有可用空间。
 *
 * <p>{@code BlockingQueue}方法有四种形式，以不同方式处理不能立即满足但可能在未来某个时刻满足的操作：
 * 一种抛出异常，
 * 第二种返回特殊值（取决于操作，返回{@code null}或{@code false}），
 * 第三种无限期阻塞当前线程直到操作可以成功，
 * 第四种在放弃前只阻塞一个给定的最大时间限制。
 * 这些方法在下表中进行了总结：
 *
 * <table BORDER CELLPADDING=3 CELLSPACING=1>
 * <caption>BlockingQueue方法总结</caption>
 *  <tr>
 *    <td></td>
 *    <td ALIGN=CENTER><em>抛出异常</em></td>
 *    <td ALIGN=CENTER><em>特殊值</em></td>
 *    <td ALIGN=CENTER><em>阻塞</em></td>
 *    <td ALIGN=CENTER><em>超时</em></td>
 *  </tr>
 *  <tr>
 *    <td><b>插入</b></td>
 *    <td>{@link #add add(e)}</td>
 *    <td>{@link #offer offer(e)}</td>
 *    <td>{@link #put put(e)}</td>
 *    <td>{@link #offer(Object, long, TimeUnit) offer(e, time, unit)}</td>
 *  </tr>
 *  <tr>
 *    <td><b>移除</b></td>
 *    <td>{@link #remove remove()}</td>
 *    <td>{@link #poll poll()}</td>
 *    <td>{@link #take take()}</td>
 *    <td>{@link #poll(long, TimeUnit) poll(time, unit)}</td>
 *  </tr>
 *  <tr>
 *    <td><b>检查</b></td>
 *    <td>{@link #element element()}</td>
 *    <td>{@link #peek peek()}</td>
 *    <td><em>不适用</em></td>
 *    <td><em>不适用</em></td>
 *  </tr>
 * </table>
 *
 * <p>{@code BlockingQueue}不接受{@code null}元素。
 * 在尝试{@code add}、{@code put}或{@code offer}一个{@code null}时，
 * 实现会抛出{@code NullPointerException}。
 * {@code null}被用作一个标记值来指示{@code poll}操作的失败。
 *
 * <p>{@code BlockingQueue}可能是有容量限制的。
 * 在任何给定时间，它可能有一个{@code remainingCapacity}，超过这个容量，无法在不阻塞的情况下{@code put}额外的元素。
 * 没有任何固有容量约束的{@code BlockingQueue}总是报告剩余容量为{@code Integer.MAX_VALUE}。
 *
 * <p>{@code BlockingQueue}的实现主要设计用于生产者-消费者队列，但也支持{@link java.util.Collection}接口。
 * 因此，例如，可以使用{@code remove(x)}从队列中移除任意元素。
 * 然而，这类操作通常<em>不是</em>高效执行的，仅适用于偶尔使用，例如当队列中的消息被取消时。
 *
 * <p>{@code BlockingQueue}的实现是线程安全的。
 * 所有队列方法使用内部锁或其他形式的并发控制来原子地实现其效果。
 * 但是，<em>批量</em>集合操作
 * {@code addAll}、{@code containsAll}、{@code retainAll}和{@code removeAll}
 * <em>不</em>一定原子执行，除非在实现中另有说明。
 * 因此，例如，{@code addAll(c)}可能在添加{@code c}中的部分元素后失败（抛出异常）。
 *
 * <p>{@code BlockingQueue}<em>不</em>本质上支持任何"关闭"或"停止"操作来表示不会再添加更多项。
 * 此类功能的需求和使用往往取决于具体实现。
 * 例如，常见策略是生产者插入特殊的<em>end-of-stream</em>或<em>poison</em>对象，当被消费者获取时进行相应解释。
 *
 * <p>
 * 使用示例，基于典型的生产者-消费者场景。
 * 注意，{@code BlockingQueue}可以安全地用于多个生产者和多个消费者。
 *  <pre> {@code
 * class Producer implements Runnable {
 *   private final BlockingQueue queue;
 *   Producer(BlockingQueue q) { queue = q; }
 *   public void run() {
 *     try {
 *       while (true) { queue.put(produce()); }
 *     } catch (InterruptedException ex) { ... handle ...}
 *   }
 *   Object produce() { ... }
 * }
 *
 * class Consumer implements Runnable {
 *   private final BlockingQueue queue;
 *   Consumer(BlockingQueue q) { queue = q; }
 *   public void run() {
 *     try {
 *       while (true) { consume(queue.take()); }
 *     } catch (InterruptedException ex) { ... handle ...}
 *   }
 *   void consume(Object x) { ... }
 * }
 *
 * class Setup {
 *   void main() {
 *     BlockingQueue q = new SomeQueueImplementation();
 *     Producer p = new Producer(q);
 *     Consumer c1 = new Consumer(q);
 *     Consumer c2 = new Consumer(q);
 *     new Thread(p).start();
 *     new Thread(c1).start();
 *     new Thread(c2).start();
 *   }
 * }}</pre>
 *
 * <p>内存一致性影响：与其他并发集合一样，在一个线程中将对象放入{@code BlockingQueue}的操作
 * <a href="package-summary.html#MemoryVisibility"><i>happens-before</i></a>
 * 另一个线程中从该{@code BlockingQueue}访问或移除该元素的后续操作。
 *
 * <p>此接口是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @since 1.5
 * @author Doug Lea
 * @param <E> 此集合中持有的元素类型
 */
public interface BlockingQueue<E> extends Queue<E> {
    /**
     * 如果可以在不违反容量限制的情况下立即将指定元素插入此队列中，则成功时返回{@code true}，
     * 如果当前没有可用空间则抛出{@code IllegalStateException}。
     * 当使用容量受限的队列时，通常优先使用{@link #offer(Object) offer}方法。
     *
     * @param e 要添加的元素
     * @return {@code true}（根据{@link Collection#add}的规范）
     * @throws IllegalStateException 如果由于容量限制，此时元素无法添加
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列
     * @throws NullPointerException 如果指定的元素为null
     * @throws IllegalArgumentException 如果指定元素的某些属性阻止它被添加到此队列
     */
    boolean add(E e);

    /**
     * 如果可以立即将指定元素插入此队列中而不违反容量限制，则执行插入操作，
     * 成功时返回{@code true}，如果当前没有可用空间则返回{@code false}。
     * 当使用容量受限的队列时，此方法通常优于{@link #add}方法，后者只能通过抛出异常来表示插入元素失败。
     *
     * @param e 要添加的元素
     * @return {@code true}如果元素已添加到此队列，否则{@code false}
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列
     * @throws NullPointerException 如果指定元素为null
     * @throws IllegalArgumentException 如果指定元素的某些属性阻止它被添加到此队列
     */
    boolean offer(E e);

    /**
     * 将指定元素插入此队列，必要时等待空间变得可用。
     *
     * @param e 要添加的元素
     * @throws InterruptedException 如果等待时被中断
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列
     * @throws NullPointerException 如果指定元素为null
     * @throws IllegalArgumentException 如果指定元素的某些属性阻止它被添加到此队列
     */
    void put(E e) throws InterruptedException;

    /**
     * 将指定的元素插入此队列，必要时等待最多指定的等待时间以使空间变得可用。
     *
     * @param e 要添加的元素
     * @param timeout 放弃前等待的时间，以{@code unit}为单位
     * @param unit 一个{@code TimeUnit}，用于确定如何解释{@code timeout}参数
     * @return 如果成功则为{@code true}，如果指定的等待时间在空间可用之前过期则为{@code false}
     * @throws InterruptedException 如果在等待时被中断
     * @throws ClassCastException 如果指定元素的类阻止它被添加到此队列
     * @throws NullPointerException 如果指定的元素为null
     * @throws IllegalArgumentException 如果指定元素的某些属性阻止它被添加到此队列
     */
    boolean offer(E e, long timeout, TimeUnit unit)
        throws InterruptedException;

    /**
     * 检索并移除此队列的头部元素，必要时等待直到有元素可用。
     *
     * @return 此队列的头部元素
     * @throws InterruptedException 如果在等待时被中断
     */
    E take() throws InterruptedException;

    /**
     * 检索并移除此队列的头部元素，必要时等待最多指定的等待时间以使元素变得可用。
     *
     * @param timeout 放弃前等待的时间，以{@code unit}为单位
     * @param unit 一个{@code TimeUnit}，用于确定如何解释{@code timeout}参数
     * @return 此队列的头部元素，如果指定的等待时间在元素可用之前过期则返回{@code null}
     * @throws InterruptedException 如果在等待时被中断
     */
    E poll(long timeout, TimeUnit unit)
        throws InterruptedException;

    /**
     * 返回此队列理想情况下（在没有内存或资源约束的情况下）可以不阻塞地接受的额外元素数量，
     * 如果没有内在限制，则返回{@code Integer.MAX_VALUE}。
     *
     * <p>请注意，您<em>不能</em>总是通过检查{@code remainingCapacity}来判断插入元素的尝试是否会成功，
     * 因为可能会有另一个线程即将插入或移除一个元素。
     *
     * @return 剩余容量
     */
    int remainingCapacity();

    /**
     * 如果指定元素存在，则从此队列中移除该元素的单个实例。
     * 更正式地说，如果此队列包含一个或多个这样的元素，则移除一个元素 {@code e}，使得 {@code o.equals(e)}。
     * 如果此队列包含指定的元素（或者等效地，此队列因调用而改变），则返回 {@code true}。
     *
     * @param o 要从此队列中移除的元素（如果存在）
     * @return {@code true} 如果此队列因调用而改变
     * @throws ClassCastException 如果指定元素的类与此队列不兼容
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定元素为null
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     */
    boolean remove(Object o);

    /**
     * 如果此队列包含指定元素，则返回 {@code true}。
     * 更正式地说，当且仅当此队列包含至少一个元素 {@code e} 使得 {@code o.equals(e)} 时，返回 {@code true}。
     *
     * @param o 要检查在此队列中是否存在的对象
     * @return {@code true} 如果此队列包含指定元素
     * @throws ClassCastException 如果指定元素的类与此队列不兼容
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     * @throws NullPointerException 如果指定元素为null
     *         (<a href="../Collection.html#optional-restrictions">可选</a>)
     */
    public boolean contains(Object o);

    /**
     * 从此队列中移除所有可用元素并将它们添加到指定集合中。此操作可能比重复轮询此队列更有效率。
     * 在尝试添加元素到集合 {@code c} 时遇到的失败可能导致元素在抛出相关异常时既不在原队列中，也不在目标集合中，或者同时存在于两个集合中，或者仅存在于其中一个集合中。
     * 尝试将队列排空到其自身会导致 {@code IllegalArgumentException}。
     * 此外，如果在操作进行过程中修改了指定的集合，则此操作的行为是未定义的。
     *
     * @param c 要转移元素到的集合
     * @return 转移的元素数量
     * @throws UnsupportedOperationException 如果指定集合不支持添加元素
     * @throws ClassCastException 如果此队列中某个元素的类阻止它被添加到指定集合
     * @throws NullPointerException 如果指定的集合为null
     * @throws IllegalArgumentException 如果指定的集合是此队列，或者此队列中某个元素的某些属性阻止它被添加到指定集合
     */
    int drainTo(Collection<? super E> c);

    /**
     * 从此队列中移除最多给定数量的可用元素，并将它们添加到指定集合中。
     * 在尝试添加元素到集合 {@code c} 时遇到的失败可能导致元素在抛出相关异常时既不在原队列中，也不在目标集合中，或者同时存在于两个集合中，或者仅存在于其中一个集合中。
     * 尝试将队列排空到其自身会导致 {@code IllegalArgumentException}。
     * 此外，如果在操作进行过程中修改了指定的集合，则此操作的行为是未定义的。
     *
     * @param c 要转移元素到的集合
     * @param maxElements 要转移的最大元素数量
     * @return 转移的元素数量
     * @throws UnsupportedOperationException 如果指定集合不支持添加元素
     * @throws ClassCastException 如果此队列中某个元素的类阻止它被添加到指定集合
     * @throws NullPointerException 如果指定的集合为null
     * @throws IllegalArgumentException 如果指定的集合是此队列，或者此队列中某个元素的某些属性阻止它被添加到指定集合
     */
    int drainTo(Collection<? super E> c, int maxElements);
}
