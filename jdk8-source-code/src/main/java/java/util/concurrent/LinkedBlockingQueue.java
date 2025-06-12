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

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.AbstractQueue;
import java.util.Collection;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;

/**
 * 一个可选有界的、基于链接节点的{@linkplain BlockingQueue 阻塞队列}。
 * 此队列按FIFO（先进先出）顺序排列元素。
 * 队列的<em>头部</em>是在队列中停留时间最长的元素。
 * 队列的<em>尾部</em>是在队列中停留时间最短的元素。
 * 新元素插入到队列的尾部，队列检索操作从队列的头部获取元素。
 * 链接队列通常比基于数组的队列具有更高的吞吐量，但在大多数并发应用程序中性能较难预测。
 *
 * <p>可选的容量限制构造函数参数用作防止队列过度扩展的方法。
 * 如果未指定容量，则容量等于{@link Integer#MAX_VALUE}。
 * 每次插入时都会动态创建链接节点，除非这会使队列超过容量。
 *
 * <p>此类及其迭代器实现了{@link Collection}和{@link Iterator}接口的所有<em>可选</em>方法。
 *
 * <p>此类是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @since 1.5
 * @author Doug Lea
 * @param <E> 此集合中保存的元素类型
 *
 * 源码分析的参考链接:https://www.cnblogs.com/RunningSnails/p/17409258.html
 */
public class LinkedBlockingQueue<E> extends AbstractQueue<E>
        implements BlockingQueue<E>, java.io.Serializable {
    private static final long serialVersionUID = -6903933977591709194L;

    /**
     * "双锁队列"算法的一个变体。putLock控制进入put（和offer）操作，并有一个关联的条件用于等待put操作。takeLock也类似。
     * 两者都依赖的"count"字段被维护为一个原子变量，以避免在大多数情况下需要同时获取两把锁。
     * 同时，为了最小化put操作获取takeLock的需要，反之亦然，使用了级联通知机制。
     * 当put操作发现它已经使至少一个take操作可行时，它会通知等待的take操作。
     * 该take操作又会在发现有更多元素入队时通知其他take操作。take操作通知put操作也是类似的。
     * 像remove(Object)和迭代器这样的操作需要同时获取两把锁。
     *
     * 写入者和读取者之间的可见性保证如下：
     *
     * 每当一个元素被入队，putLock会被获取并更新count。
     * 后续的读取者通过获取putLock（通过fullyLock）或通过获取takeLock，然后读取n = count.get()来保证对入队Node的可见性；这提供了对前n个元素的可见性。
     *
     * 为了实现弱一致性迭代器，我们似乎需要保持所有Node从已出队的前驱Node可达。
     * 这会导致两个问题：
     * - 恶意的Iterator可能导致无限制的内存保留
     * - 如果一个Node在存活时被送入老年代，会导致老Node到新Node的跨代引用，这是分代GC难以处理的情况，会导致频繁的Full GC。
     * 然而，只有非删除的Node需要从已出队Node可达，且可达性不一定要是GC所理解的那种。
     * 我们使用了一个技巧：将刚刚出队的Node链接到自身。这样的自链接隐含着应该前进到head.next。
     */

    /**
     * 链表节点类
     */
    static class Node<E> {
        E item;

        /**
         * 下列之一：
         * - 真正的后继节点
         * - 当前节点自身，表示后继节点是head.next
         * - null，表示没有后继节点（这是最后一个节点）
         */
        Node<E> next;

        Node(E x) { item = x; }
    }

    /** 容量上限，如果没有设置则为Integer.MAX_VALUE */
    private final int capacity;

    /** 当前元素数量 */
    private final AtomicInteger count = new AtomicInteger();

    /**
     * 链表的头节点。
     * TODO:不变性：head.item == null
     */
    transient Node<E> head;

    /**
     * 链表的尾节点。
     * TODO:不变性：last.next == null
     */
    private transient Node<E> last;

    /** take、poll等方法持有的锁 */
    private final ReentrantLock takeLock = new ReentrantLock();

    /** 等待获取元素的等待队列 */
    private final Condition notEmpty = takeLock.newCondition();

    /** put、offer等方法持有的锁 */
    private final ReentrantLock putLock = new ReentrantLock();

    /** 等待放入元素的等待队列 */
    private final Condition notFull = putLock.newCondition();

    /**
     * S通知一个等待中的take操作。仅由put/offer调用（这些方法通常不会获取takeLock。）
     */
    private void signalNotEmpty() {
        final ReentrantLock takeLock = this.takeLock;
        takeLock.lock();
        try {
            notEmpty.signal();
        } finally {
            takeLock.unlock();
        }
    }

    /**
     * 通知一个等待中的put操作。仅由take/poll调用。
     */
    private void signalNotFull() {
        final ReentrantLock putLock = this.putLock;
        putLock.lock();
        try {
            notFull.signal();
        } finally {
            putLock.unlock();
        }
    }

    /**
     * 将节点链接到队列末尾。
     *
     * TODO:因为节点入队操作只有获取了putLock后才能执行，所以该方法没有相关同步代码
     *
     * @param node 要链接的节点
     */
    private void enqueue(Node<E> node) {
        // assert putLock.isHeldByCurrentThread();
        // assert last.next == null;
        last = last.next = node;
    }

    /**
     * 从队列的头部移除一个节点。
     *
     * @return 被移除的节点中的元素
     */
    private E dequeue() {
        // assert takeLock.isHeldByCurrentThread();
        // assert head.item == null;
        // TODO:获取队列头节点，该头结点是哑元节点(Dummy节点)，其元素值为null，不保存有效信息，只是为了方便代码编写进行相关处理。
        Node<E> h = head;
        // TODO:获取第一个有效节点，即Dummy节点的下一个节点。
        Node<E> first = h.next;
        // TODO:删除Dummy节点，对Dummy节点进行处理，方便垃圾回收。
        h.next = h; // help GC
        // TODO:更新head变量，使其指向新的Dummy节点
        head = first;
        // 获取第一个有效节点的元素值
        E x = first.item;
        // TODO:更新first节点，使其真正成为一个哑元节点(Dummy节点)，
        first.item = null;
        // 返回第一个有效节点的元素值
        return x;
    }

    /**
     * 锁定以防止puts和takes操作同时进行。
     */
    void fullyLock() {
        putLock.lock();
        takeLock.lock();
    }

    /**
     * 解锁以允许进行puts和takes操作。
     */
    void fullyUnlock() {
        takeLock.unlock();
        putLock.unlock();
    }

//     /**
//      * Tells whether both locks are held by current thread.
//      */
//     boolean isFullyLocked() {
//         return (putLock.isHeldByCurrentThread() &&
//                 takeLock.isHeldByCurrentThread());
//     }

    /**
     * 创建一个容量为{@link Integer#MAX_VALUE}的{@code LinkedBlockingQueue}。
     */
    public LinkedBlockingQueue() {
        this(Integer.MAX_VALUE);
    }

    /**
     * 创建一个具有给定（固定）容量的{@code LinkedBlockingQueue}。
     *
     * @param capacity 此队列的容量
     * @throws IllegalArgumentException 如果{@code capacity}不大于零
     */
    public LinkedBlockingQueue(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException();
        this.capacity = capacity;
        last = head = new Node<E>(null);
    }

    /**
     * 创建一个容量为{@link Integer#MAX_VALUE}的{@code LinkedBlockingQueue}，
     * 初始包含给定集合的元素，按照集合迭代器的遍历顺序添加。
     *
     * @param c 要初始包含的元素集合
     * @throws NullPointerException 如果指定的集合或其中任何元素为null
     */
    public LinkedBlockingQueue(Collection<? extends E> c) {
        this(Integer.MAX_VALUE);
        final ReentrantLock putLock = this.putLock;
        putLock.lock(); // Never contended, but necessary for visibility
        try {
            int n = 0;
            for (E e : c) {
                if (e == null)
                    throw new NullPointerException();
                if (n == capacity)
                    throw new IllegalStateException("Queue full");
                enqueue(new Node<E>(e));
                ++n;
            }
            count.set(n);
        } finally {
            putLock.unlock();
        }
    }

    // this doc comment is overridden to remove the reference to collections
    // greater in size than Integer.MAX_VALUE
    /**
     * 返回此队列中的元素数量。
     *
     * @return 此队列中的元素数量
     */
    public int size() {
        return count.get();
    }

    // this doc comment is a modified copy of the inherited doc comment,
    // without the reference to unlimited queues.
    /**
     /**
     * 返回此队列理想情况下（在没有内存或资源限制的情况下）可以在不阻塞的情况下接受的额外元素数量。
     * 这始终等于此队列的初始容量减去此队列的当前{@code size}。
     *
     * <p>请注意，您<em>不能</em>总是通过检查{@code remainingCapacity}来判断插入元素的尝试是否会成功，
     * 因为可能存在另一个线程即将插入或移除元素的情况。
     */
    public int remainingCapacity() {
        return capacity - count.get();
    }

    /**
     * 将指定元素插入此队列的尾部，必要时等待空间变得可用。
     *
     * @throws InterruptedException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     */
    public void put(E e) throws InterruptedException {
        // 检查元素是否为null
        if (e == null) throw new NullPointerException();
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 创建Node节点，封装添加的e元素
        Node<E> node = new Node<E>(e);
        // 获取锁对象
        final ReentrantLock putLock = this.putLock;
        // 获取当前队列中元素总数
        final AtomicInteger count = this.count;
        // 加锁
        putLock.lockInterruptibly();
        try {
            /**
             * 请注意，虽然count在等待条件中使用，但它并没有被锁保护。
             * 这是可行的，因为在此时count只能减少（所有其他的put操作都被锁排除在外），
             * 而且如果count值从capacity变化，我们（或其他等待的put操作）会收到信号。
             * 类似地，这也适用于其他等待条件中对count的使用。
             */
            while (count.get() == capacity) {
                notFull.await();
            }
            // 将节点添加到队列末尾
            enqueue(node);
            // 更新计数器，但返回的是旧值
            c = count.getAndIncrement();
            /**
             * TODO:
             *  1.如果队列容量未满，则唤醒某一同胞线程，通知其进行put操作。
             *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
             *  3.疑问:为啥put一个元素成功后，不唤醒等待take的线程呢？
             *    回答:
             *        基于put和take操作能够并行处理的思想，put线程不会影响take线程的处理。
             *        put线程们只需要同步协调它们之间的put操作，take线程们只需要同步协调它们之间的take操作。
             *        只有这样做，才能使得put操作和take操作线程能够并行处理。
             */
            if (c + 1 < capacity)
                notFull.signal();
        } finally {
            putLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果put操作成功，c一定会改变，c >= 0。如果c=0，表示put操作成功后，队列之前是空的，则需要唤醒等待take的线程。
         *      2.如果put操作失败，c还是等于-1，表示put操作失败。
         */
        if (c == 0)
            signalNotEmpty();
    }

    /**
     * 将指定元素插入此队列的尾部，必要时等待指定的等待时间以便空间变得可用。
     *
     * @return {@code true} 如果成功，或者 {@code false} 如果在空间可用之前指定的等待时间已过
     * @throws InterruptedException {@inheritDoc}
     * @throws NullPointerException {@inheritDoc}
     */
    public boolean offer(E e, long timeout, TimeUnit unit)
        throws InterruptedException {
        // 检查元素是否为null
        if (e == null) throw new NullPointerException();
        // 阻塞时间转化为纳秒
        long nanos = unit.toNanos(timeout);
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 获取锁对象
        final ReentrantLock putLock = this.putLock;
        // 获取当前队列中元素总数
        final AtomicInteger count = this.count;
        // 加锁
        putLock.lockInterruptibly();
        try {
            // TODO:如果队列已满，则自旋
            while (count.get() == capacity) {
                // 如果阻塞时间已经耗尽，则返回false
                if (nanos <= 0)
                    return false;
                // 阻塞时间未耗尽，继续阻塞，并返回阻塞的剩余时间
                nanos = notFull.awaitNanos(nanos);
            }
            // 将节点添加到队列末尾
            enqueue(new Node<E>(e));
            // 更新计数器，但返回的是旧值
            c = count.getAndIncrement();
            /**
             * TODO:
             *  1.如果队列容量未满，则唤醒某一同胞线程，通知其进行put操作。
             *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
             *  3.疑问:为啥put一个元素成功后，不唤醒等待take的线程呢？
             *    回答:
             *        基于put和take操作能够并行处理的思想，put线程不会影响take线程的处理。
             *        put线程们只需要同步协调它们之间的put操作，take线程们只需要同步协调它们之间的take操作。
             *        只有这样做，才能使得put操作和take操作线程能够并行处理。
             */
            if (c + 1 < capacity)
                notFull.signal();
        } finally {
            putLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果put操作成功，c一定会改变，c >= 0。如果c=0，表示put操作成功后，队列之前是空的，则需要唤醒等待take的线程。
         *      2.如果put操作失败，c还是等于-1，表示put操作失败。
         */
        if (c == 0)
            signalNotEmpty();
        return true;
    }

    /**
     * 如果可以在不超过队列容量的情况下立即将指定元素插入此队列的尾部，则返回{@code true}；
     * 如果此队列已满，则返回{@code false}。
     * 在使用容量受限的队列时，此方法通常比{@link BlockingQueue#add add}方法更可取，
     * 因为后者仅通过抛出异常来表示插入元素失败。
     *
     * @throws NullPointerException 如果指定元素为null
     */
    public boolean offer(E e) {
        // 检查元素是否为null
        if (e == null) throw new NullPointerException();
        // 获取当前队列中元素总数
        final AtomicInteger count = this.count;
        // 队列已满，添加元素失败，返回false
        if (count.get() == capacity)
            return false;
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 创建Node节点，封装添加的e元素
        Node<E> node = new Node<E>(e);
        // 获取锁对象
        final ReentrantLock putLock = this.putLock;
        // 加锁
        putLock.lock();
        try {
            // 双重检查，确保在获取锁后队列仍未满
            if (count.get() < capacity) {
                // 将节点添加到队列末尾
                enqueue(node);
                // 更新计数器，但返回的是旧值
                c = count.getAndIncrement();
                /**
                 * TODO:
                 *  1.如果队列容量未满，则唤醒某一同胞线程，通知其进行put操作。
                 *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
                 *  3.疑问:为啥put一个元素成功后，不唤醒等待take的线程呢？
                 *    回答:
                 *        基于put和take操作能够并行处理的思想，put线程不会影响take线程的处理。
                 *        put线程们只需要同步协调它们之间的put操作，take线程们只需要同步协调它们之间的take操作。
                 *        只有这样做，才能使得put操作和take操作线程能够并行处理。
                 */
                if (c + 1 < capacity)
                    notFull.signal();
            }
        } finally {
            putLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果put操作成功，c一定会改变，c >= 0。如果c=0，表示put操作成功后，队列之前是空的，则需要唤醒等待take的线程。
         *      2.如果put操作失败，c还是等于-1，表示put操作失败。
         */
        if (c == 0)
            signalNotEmpty();
        return c >= 0;
    }

    public E take() throws InterruptedException {
        // 定义返回元素变量x
        E x;
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 当前队列中元素总数
        final AtomicInteger count = this.count;
        // 获取锁对象
        final ReentrantLock takeLock = this.takeLock;
        // 加锁
        takeLock.lockInterruptibly();
        try {
            // TODO:如果队列为空，则自旋
            while (count.get() == 0) {
                notEmpty.await();
            }
            // 获取第一个有效元素
            x = dequeue();
            // 更新计数器，但返回的是旧值
            c = count.getAndDecrement();
            /**
             * TODO:
             *  1.如果队列容量不为空，则唤醒某一同胞线程，通知其进行take操作。
             *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
             *  3.疑问:为啥take一个元素成功后，不唤醒等待put的线程呢？
             *    回答:
             *        基于put和take操作能够并行处理的思想，take线程不会影响put线程的处理。
             *        take线程们只需要同步协调它们之间的take操作，put线程们只需要同步协调它们之间的put操作。
             *        只有这样做，才能使得take操作和put操作线程能够并行处理。
             */
            if (c > 1)
                notEmpty.signal();
        } finally {
            takeLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果take操作成功，c一定会改变，c >= 0。如果c=capacity，表示take操作成功后，队列之前是满的，则需要唤醒等待put的线程。
         *      2.如果take操作失败，c还是等于-1，表示take操作失败。
         */
        if (c == capacity)
            signalNotFull();
        return x;
    }

    public E poll(long timeout, TimeUnit unit) throws InterruptedException {
        // 定义返回元素变量x
        E x = null;
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 阻塞时间转化为纳秒
        long nanos = unit.toNanos(timeout);
        // 当前队列中元素总数
        final AtomicInteger count = this.count;
        // 获取锁对象
        final ReentrantLock takeLock = this.takeLock;
        // 加锁
        takeLock.lockInterruptibly();
        try {
            // TODO:如果队列为空，则自旋
            while (count.get() == 0) {
                // 如果阻塞时间已经耗尽，则返回null
                if (nanos <= 0)
                    return null;
                // 阻塞时间未耗尽，继续阻塞，并返回阻塞的剩余时间
                nanos = notEmpty.awaitNanos(nanos);
            }
            // 获取第一个有效元素
            x = dequeue();
            // 更新计数器，但返回的是旧值
            c = count.getAndDecrement();
            /**
             * TODO:
             *  1.如果队列容量不为空，则唤醒某一同胞线程，通知其进行take操作。
             *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
             *  3.疑问:为啥take一个元素成功后，不唤醒等待put的线程呢？
             *    回答:
             *        基于put和take操作能够并行处理的思想，take线程不会影响put线程的处理。
             *        take线程们只需要同步协调它们之间的take操作，put线程们只需要同步协调它们之间的put操作。
             *        只有这样做，才能使得take操作和put操作线程能够并行处理。
             */
            if (c > 1)
                notEmpty.signal();
        } finally {
            takeLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果take操作成功，c一定会改变，c >= 0。如果c=capacity，表示take操作成功后，队列之前是满的，则需要唤醒等待put的线程。
         *      2.如果take操作失败，c还是等于-1，表示take操作失败。
         */
        if (c == capacity)
            signalNotFull();
        return x;
    }

    public E poll() {
        // 获取队列中的元素总数
        final AtomicInteger count = this.count;
        // 队列为空，获取元素失败，返回null
        if (count.get() == 0)
            return null;
        // 定义返回元素变量x
        E x = null;
        // TODO:注意：所有的put/take/等操作中的约定是预先将持有count的局部变量设置为负值，以表示失败（除非该值被设置为其他值）。
        int c = -1;
        // 获取锁对象
        final ReentrantLock takeLock = this.takeLock;
        // 加锁
        takeLock.lock();
        try {
            // 双重检查，确保在获取锁后队列仍非空
            if (count.get() > 0) {
                // 获取第一个有效元素
                x = dequeue();
                // 更新计数器，但返回的是旧值
                c = count.getAndDecrement();
                /**
                 * TODO:
                 *  1.如果队列容量不为空，则唤醒某一同胞线程，通知其进行take操作。
                 *  2.这里不是唤醒所有同胞线程，这是为了防止线程竞争。
                 *  3.疑问:为啥take一个元素成功后，不唤醒等待put的线程呢？
                 *    回答:
                 *        基于put和take操作能够并行处理的思想，take线程不会影响put线程的处理。
                 *        take线程们只需要同步协调它们之间的take操作，put线程们只需要同步协调它们之间的put操作。
                 *        只有这样做，才能使得take操作和put操作线程能够并行处理。
                 */
                if (c > 1)
                    notEmpty.signal();
            }
        } finally {
            takeLock.unlock();
        }
        /**
         * TODO:
         *  条件分析:
         *      1.c的默认值为-1。
         *      1.如果take操作成功，c一定会改变，c >= 0。如果c=capacity，表示take操作成功后，队列之前是满的，则需要唤醒等待put的线程。
         *      2.如果take操作失败，c还是等于-1，表示take操作失败。
         */
        if (c == capacity)
            signalNotFull();
        return x;
    }

    /**
     * 检索但不移除此队列的头部元素，如果此队列为空，则返回{@code null}。
     *
     * @return 此队列的头部元素，如果此队列为空则返回{@code null}
     */
    public E peek() {
        // 如果队列为空，则返回null
        if (count.get() == 0)
            return null;
        // 获取锁对象
        final ReentrantLock takeLock = this.takeLock;
        // 加锁
        takeLock.lock();
        try {
            // 获取第一个有效节点
            Node<E> first = head.next;
            // 判断第一个有效节点是否为null
            if (first == null)
                return null;
            else
                return first.item;
        } finally {
            // 释放锁
            takeLock.unlock();
        }
    }

    /**
     * 将内部节点p与其前驱节点trail断开链接。
     */
    void unlink(Node<E> p, Node<E> trail) {
        // assert isFullyLocked();
        // p.next is not changed, to allow iterators that are
        // traversing p to maintain their weak-consistency guarantee.
        // 当前Node的item设置为null，应该是方便GC
        p.item = null;
        // 改变节点指针
        trail.next = p.next;
        // 若p是尾节点，则更新尾节点为trail
        if (last == p)
            last = trail;
        // 更新计数器，如果删除节点前，队列是满的，则唤醒等待put的线程
        if (count.getAndDecrement() == capacity)
            notFull.signal();
    }

    /**
     * 如果指定元素存在于此队列中，则移除此队列中该元素的一个实例。
     * 更正式地讲，如果此队列包含一个或多个满足{@code o.equals(e)}的元素{@code e}，则移除这样的一个元素。
     * 如果此队列包含指定元素（或者等同地说，如果此队列因调用而改变），则返回{@code true}。
     *
     * @param o 要从此队列中移除的元素（如果存在）
     * @return {@code true} 如果此队列因调用而改变
     */
    public boolean remove(Object o) {
        // 删除元素为null，返回false
        if (o == null) return false;
        // 加锁，写锁/读
        fullyLock();
        try {
            // 遍历单向链表
            for (Node<E> trail = head, p = trail.next;
                 p != null;
                 trail = p, p = p.next) {
                // 匹配到链表中的元素
                if (o.equals(p.item)) {
                    // 将当前Node从链表中移除
                    unlink(p, trail);
                    // 返回移除成功标识
                    return true;
                }
            }
            // 返回移除失败标识
            return false;
        } finally {
            fullyUnlock();
        }
    }

    /**
     * 如果此队列包含指定元素，则返回{@code true}。
     * 更正式地讲，当且仅当此队列包含至少一个元素{@code e}，满足{@code o.equals(e)}时，返回{@code true}。
     *
     * @param o 要检查是否包含在此队列中的对象
     * @return {@code true} 如果此队列包含指定元素
     */
    public boolean contains(Object o) {
        if (o == null) return false;
        fullyLock();
        try {
            for (Node<E> p = head.next; p != null; p = p.next)
                if (o.equals(p.item))
                    return true;
            return false;
        } finally {
            fullyUnlock();
        }
    }

    /**
     * 返回一个包含此队列中所有元素的数组，按适当顺序排列。
     *
     * <p>返回的数组将是"安全的"，因为此队列不会保留对它的引用。
     * （换句话说，此方法必须分配一个新的数组）。因此调用者可以自由修改返回的数组。
     *
     * <p>此方法充当基于数组和基于集合的API之间的桥梁。
     *
     * @return 一个包含此队列中所有元素的数组
     */
    public Object[] toArray() {
        fullyLock();
        try {
            int size = count.get();
            Object[] a = new Object[size];
            int k = 0;
            for (Node<E> p = head.next; p != null; p = p.next)
                a[k++] = p.item;
            return a;
        } finally {
            fullyUnlock();
        }
    }

    /**
     * 返回一个包含此队列中所有元素的数组，按适当顺序排列；返回的数组的运行时类型是指定数组的类型。
     * 如果队列适合在指定的数组中，则将其返回。
     * 否则，将使用指定数组的运行时类型和此队列的大小分配一个新数组。
     *
     * <p>如果此队列适合在指定数组中且有多余空间（即，数组的元素比此队列多），
     * 则紧随队列末尾的数组中的元素将被设置为{@code null}。
     *
     * <p>与{@link #toArray()}方法一样，此方法充当基于数组和基于集合的API之间的桥梁。
     * 此外，此方法允许精确控制输出数组的运行时类型，并且在某些情况下，可用于节省分配成本。
     *
     * <p>假设{@code x}是一个已知只包含字符串的队列。
     * 以下代码可用于将队列内容转储到新分配的{@code String}数组中：
     *
     *  <pre> {@code String[] y = x.toArray(new String[0]);}</pre>
     *
     * 请注意，{@code toArray(new Object[0])}在功能上与
     * {@code toArray()}相同。
     *
     * @param a 用于存储队列元素的数组，如果它足够大的话；否则，将为此目的分配一个相同运行时类型的新数组
     * @return 包含此队列中所有元素的数组
     * @throws ArrayStoreException 如果指定数组的运行时类型不是此队列中每个元素的运行时类型的超类型
     * @throws NullPointerException 如果指定的数组为null
     */
    @SuppressWarnings("unchecked")
    public <T> T[] toArray(T[] a) {
        fullyLock();
        try {
            int size = count.get();
            if (a.length < size)
                a = (T[])java.lang.reflect.Array.newInstance
                    (a.getClass().getComponentType(), size);

            int k = 0;
            for (Node<E> p = head.next; p != null; p = p.next)
                a[k++] = (T)p.item;
            if (a.length > k)
                a[k] = null;
            return a;
        } finally {
            fullyUnlock();
        }
    }

    public String toString() {
        fullyLock();
        try {
            Node<E> p = head.next;
            if (p == null)
                return "[]";

            StringBuilder sb = new StringBuilder();
            sb.append('[');
            for (;;) {
                E e = p.item;
                sb.append(e == this ? "(this Collection)" : e);
                p = p.next;
                if (p == null)
                    return sb.append(']').toString();
                sb.append(',').append(' ');
            }
        } finally {
            fullyUnlock();
        }
    }

    /**
     * 原子地移除此队列中的所有元素。
     * 此调用返回后，队列将为空。
     */
    public void clear() {
        fullyLock();
        try {
            for (Node<E> p, h = head; (p = h.next) != null; h = p) {
                h.next = h;
                p.item = null;
            }
            head = last;
            // assert head.item == null && head.next == null;
            if (count.getAndSet(0) == capacity)
                notFull.signal();
        } finally {
            fullyUnlock();
        }
    }

    /**
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     * @throws IllegalArgumentException      {@inheritDoc}
     */
    public int drainTo(Collection<? super E> c) {
        return drainTo(c, Integer.MAX_VALUE);
    }

    /**
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws ClassCastException            {@inheritDoc}
     * @throws NullPointerException          {@inheritDoc}
     * @throws IllegalArgumentException      {@inheritDoc}
     */
    public int drainTo(Collection<? super E> c, int maxElements) {
        if (c == null)
            throw new NullPointerException();
        if (c == this)
            throw new IllegalArgumentException();
        if (maxElements <= 0)
            return 0;
        boolean signalNotFull = false;
        final ReentrantLock takeLock = this.takeLock;
        takeLock.lock();
        try {
            int n = Math.min(maxElements, count.get());
            // count.get provides visibility to first n Nodes
            Node<E> h = head;
            int i = 0;
            try {
                while (i < n) {
                    Node<E> p = h.next;
                    c.add(p.item);
                    p.item = null;
                    h.next = h;
                    h = p;
                    ++i;
                }
                return n;
            } finally {
                // Restore invariants even if c.add() threw
                if (i > 0) {
                    // assert h.item == null;
                    head = h;
                    signalNotFull = (count.getAndAdd(-i) == capacity);
                }
            }
        } finally {
            takeLock.unlock();
            if (signalNotFull)
                signalNotFull();
        }
    }

    /**
     * 返回一个按正确顺序遍历队列元素的迭代器。
     * 元素将按从头到尾的顺序返回。
     *
     * <p>返回的迭代器是
     * <a href="package-summary.html#Weakly"><i>弱一致性的</i></a>。
     *
     * @return 按正确顺序遍历队列元素的迭代器
     */
    public Iterator<E> iterator() {
        return new Itr();
    }

    private class Itr implements Iterator<E> {
        /**
         * 基本的弱一致性迭代器。
         * 在任何时候都持有下一个要提供的元素，这样即使与take等操作发生竞争并失败，
         * 只要hasNext()返回true，我们仍然能够返回该元素。
         */

        private Node<E> current;
        private Node<E> lastRet;
        private E currentElement;

        Itr() {
            fullyLock();
            try {
                current = head.next;
                if (current != null)
                    currentElement = current.item;
            } finally {
                fullyUnlock();
            }
        }

        public boolean hasNext() {
            return current != null;
        }

        /**
         * 返回p的下一个有效后继节点，如果没有则返回null。
         *
         * 与其他遍历方法不同，迭代器需要同时处理：
         * - 已出队的节点 (p.next == p)
         * - (可能多个)内部被移除的节点 (p.item == null)
         */
        private Node<E> nextNode(Node<E> p) {
            for (;;) {
                Node<E> s = p.next;
                if (s == p)
                    return head.next;
                if (s == null || s.item != null)
                    return s;
                p = s;
            }
        }

        public E next() {
            fullyLock();
            try {
                if (current == null)
                    throw new NoSuchElementException();
                E x = currentElement;
                lastRet = current;
                current = nextNode(current);
                currentElement = (current == null) ? null : current.item;
                return x;
            } finally {
                fullyUnlock();
            }
        }

        public void remove() {
            if (lastRet == null)
                throw new IllegalStateException();
            fullyLock();
            try {
                Node<E> node = lastRet;
                lastRet = null;
                for (Node<E> trail = head, p = trail.next;
                     p != null;
                     trail = p, p = p.next) {
                    if (p == node) {
                        unlink(p, trail);
                        break;
                    }
                }
            } finally {
                fullyUnlock();
            }
        }
    }

    /** Spliterators.IteratorSpliterator的一个定制变体 */
    static final class LBQSpliterator<E> implements Spliterator<E> {
        static final int MAX_BATCH = 1 << 25;  // max batch array size;
        final LinkedBlockingQueue<E> queue;
        Node<E> current;    // current node; null until initialized
        int batch;          // batch size for splits
        boolean exhausted;  // true when no more nodes
        long est;           // size estimate
        LBQSpliterator(LinkedBlockingQueue<E> queue) {
            this.queue = queue;
            this.est = queue.size();
        }

        public long estimateSize() { return est; }

        public Spliterator<E> trySplit() {
            Node<E> h;
            final LinkedBlockingQueue<E> q = this.queue;
            int b = batch;
            int n = (b <= 0) ? 1 : (b >= MAX_BATCH) ? MAX_BATCH : b + 1;
            if (!exhausted &&
                ((h = current) != null || (h = q.head.next) != null) &&
                h.next != null) {
                Object[] a = new Object[n];
                int i = 0;
                Node<E> p = current;
                q.fullyLock();
                try {
                    if (p != null || (p = q.head.next) != null) {
                        do {
                            if ((a[i] = p.item) != null)
                                ++i;
                        } while ((p = p.next) != null && i < n);
                    }
                } finally {
                    q.fullyUnlock();
                }
                if ((current = p) == null) {
                    est = 0L;
                    exhausted = true;
                }
                else if ((est -= i) < 0L)
                    est = 0L;
                if (i > 0) {
                    batch = i;
                    return Spliterators.spliterator
                        (a, 0, i, Spliterator.ORDERED | Spliterator.NONNULL |
                         Spliterator.CONCURRENT);
                }
            }
            return null;
        }

        public void forEachRemaining(Consumer<? super E> action) {
            if (action == null) throw new NullPointerException();
            final LinkedBlockingQueue<E> q = this.queue;
            if (!exhausted) {
                exhausted = true;
                Node<E> p = current;
                do {
                    E e = null;
                    q.fullyLock();
                    try {
                        if (p == null)
                            p = q.head.next;
                        while (p != null) {
                            e = p.item;
                            p = p.next;
                            if (e != null)
                                break;
                        }
                    } finally {
                        q.fullyUnlock();
                    }
                    if (e != null)
                        action.accept(e);
                } while (p != null);
            }
        }

        public boolean tryAdvance(Consumer<? super E> action) {
            if (action == null) throw new NullPointerException();
            final LinkedBlockingQueue<E> q = this.queue;
            if (!exhausted) {
                E e = null;
                q.fullyLock();
                try {
                    if (current == null)
                        current = q.head.next;
                    while (current != null) {
                        e = current.item;
                        current = current.next;
                        if (e != null)
                            break;
                    }
                } finally {
                    q.fullyUnlock();
                }
                if (current == null)
                    exhausted = true;
                if (e != null) {
                    action.accept(e);
                    return true;
                }
            }
            return false;
        }

        public int characteristics() {
            return Spliterator.ORDERED | Spliterator.NONNULL |
                Spliterator.CONCURRENT;
        }
    }

    /**
     * 返回此队列元素上的 {@link Spliterator}。
     *
     * <p>返回的spliterator是
     * <a href="package-summary.html#Weakly"><i>弱一致性的</i></a>。
     *
     * <p>{@code Spliterator}报告 {@link Spliterator#CONCURRENT}、{@link Spliterator#ORDERED}和{@link Spliterator#NONNULL}特性。
     *
     * @implNote
     * {@code Spliterator}实现了{@code trySplit}以允许有限的并行性。
     *
     * @return 此队列元素上的{@code Spliterator}
     * @since 1.8
     */
    public Spliterator<E> spliterator() {
        return new LBQSpliterator<E>(this);
    }

    /**
     * 将此队列保存到流中（即，序列化它）。
     *
     * @param s 流
     * @throws java.io.IOException 如果发生I/O错误
     * @serialData 首先输出容量(int)，然后按正确顺序输出所有元素（每个元素都是{@code Object}），最后输出null作为结束标志
     */
    private void writeObject(java.io.ObjectOutputStream s)
        throws java.io.IOException {

        fullyLock();
        try {
            // Write out any hidden stuff, plus capacity
            s.defaultWriteObject();

            // Write out all elements in the proper order.
            for (Node<E> p = head.next; p != null; p = p.next)
                s.writeObject(p.item);

            // Use trailing null as sentinel
            s.writeObject(null);
        } finally {
            fullyUnlock();
        }
    }

    /**
     * 从流中重建此队列（即，反序列化它）。
     * @param s 流
     * @throws ClassNotFoundException 如果无法找到序列化对象的类
     * @throws java.io.IOException 如果发生I/O错误
     */
    private void readObject(java.io.ObjectInputStream s)
        throws java.io.IOException, ClassNotFoundException {
        // Read in capacity, and any hidden stuff
        s.defaultReadObject();

        count.set(0);
        last = head = new Node<E>(null);

        // Read in all elements and place in queue
        for (;;) {
            @SuppressWarnings("unchecked")
            E item = (E)s.readObject();
            if (item == null)
                break;
            add(item);
        }
    }
}
