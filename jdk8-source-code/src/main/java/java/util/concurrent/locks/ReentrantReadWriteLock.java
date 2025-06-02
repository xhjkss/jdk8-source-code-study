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

package java.util.concurrent.locks;
import java.util.concurrent.TimeUnit;
import java.util.Collection;

/**
 * {@link ReadWriteLock}的一个实现，支持类似于{@link ReentrantLock}的语义。
 * <p>这个类具有以下特性：
 *
 * <ul>
 * <li><b>获取顺序</b>
 *
 * <p>这个类不强制读取器或写入器优先的锁访问顺序。但是，它支持可选的
 * <em>公平性</em>策略。
 *
 * <dl>
 * <dt><b><i>非公平模式（默认）</i></b>
 * <dd>当构造为非公平（默认）时，读锁和写锁的进入顺序是不确定的，
 * 受可重入约束的影响。持续争用的非公平锁可能会无限期地推迟一个
 * 或多个读取器或写入器线程，但通常会比公平锁有更高的吞吐量。
 *
 * <dt><b><i>公平模式</i></b>
 * <dd>当构造为公平时，线程使用大致按到达顺序的策略来争用进入权。
 * 当当前持有的锁被释放时，要么等待时间最长的单个写入器线程将被分配写锁，
 * 要么如果有一组读取器线程等待时间比所有等待的写入器线程更长，
 * 那么该组将被分配读锁。
 *
 * <p>试图获取公平读锁（非重入地）的线程如果写锁被持有，或者有一个等待的写入器线程，将会阻塞。
 * 该线程直到最老的当前等待的写入器线程已经获取并释放了写锁之后，才能获得读锁。
 * 当然，如果一个等待的写入器放弃了等待，使得一个或多个读取器线程成为队列中等待时间最长的，且写锁是空闲的，那么这些读取器将被分配读锁。
 *
 * <p>试图获取公平写锁（非重入地）的线程将会阻塞，除非读锁和写锁都是空闲的（这意味着没有等待的线程）。
 * （注意，非阻塞的{@link ReadLock#tryLock()}和{@link WriteLock#tryLock()}方法不遵守这种公平设置，且会立即获取锁，如果可能的话，不管是否有等待的线程。）
 * <p>
 * </dl>
 *
 * <li><b>可重入性</b>
 *
 * <p>这个锁允许读取器和写入器以{@link ReentrantLock}的方式重新获取读锁或写锁。
 * 在写入线程释放所有写锁之前，非重入读取器是不允许的。
 *
 * <p>此外，写入器可以获取读锁，但反之则不行。在其他应用中，当写锁在调用或回调到在读锁下执行读取的方法时，可重入性可能很有用。
 * 如果读取器试图获取写锁，它将永远不会成功。
 *
 * <li><b>锁降级</b>
 * <p>可重入性也允许从写锁降级为读锁，方法是先获取写锁，然后获取读锁，最后释放写锁。
 * 然而，从读锁升级到写锁是<b>不可能的</b>。
 *
 * <li><b>锁获取的中断</b>
 * <p>读锁和写锁都支持在锁获取期间的中断。
 *
 * <li><b>{@link Condition}支持</b>
 * <p>写锁提供了一个{@link Condition}实现，其行为方式与{@link ReentrantLock#newCondition}为{@link ReentrantLock}提供的{@link Condition}实现对于写锁的行为方式相同。
 * 这个{@link Condition}当然只能与写锁一起使用。
 *
 * <p>读锁不支持{@link Condition}，而且
 * {@code readLock().newCondition()}会抛出
 * {@code UnsupportedOperationException}。
 *
 * <li><b>监控</b>
 * <p>这个类支持确定锁是否被持有或争用的方法。这些方法是为监控系统状态而设计的，而不是为同步控制。
 * </ul>
 *
 * <p>这个类的序列化行为与内置锁相同：反序列化后的锁处于未锁定状态，无论其在序列化时的状态如何。
 *
 * <p><b>示例用法</b>。以下是一个代码示例，展示了如何在更新缓存后执行锁降级（当以非嵌套方式处理多个锁时，异常处理特别棘手）：
 *
 * <pre> {@code
 * class CachedData {
 *   Object data;
 *   volatile boolean cacheValid;
 *   final ReentrantReadWriteLock rwl = new ReentrantReadWriteLock();
 *
 *   void processCachedData() {
 *     rwl.readLock().lock();
 *     if (!cacheValid) {
 *       // 在获取写锁之前必须释放读锁
 *       rwl.readLock().unlock();
 *       rwl.writeLock().lock();
 *       try {
 *         // 重新检查状态，因为另一个线程可能在我们之前
 *         // 获取了写锁并改变了状态
 *         if (!cacheValid) {
 *           data = ...
 *           cacheValid = true;
 *         }
 *         // 通过在释放写锁之前获取读锁来降级
 *         rwl.readLock().lock();
 *       } finally {
 *         rwl.writeLock().unlock(); // 解锁写锁，仍然持有读锁
 *       }
 *     }
 *
 *     try {
 *       use(data);
 *     } finally {
 *       rwl.readLock().unlock();
 *     }
 *   }
 * }}</pre>
 *
 * ReentrantReadWriteLock可以用于提高某些类型Collections的某些用途的并发性。
 * 这通常只在集合预计很大、被读取线程访问比写入线程多、并且涉及的操作开销超过同步开销时才有价值。
 * 例如，这里是一个使用TreeMap的类，预计该TreeMap很大且被并发访问。
 *
 *  <pre> {@code
 * class RWDictionary {
 *   private final Map<String, Data> m = new TreeMap<String, Data>();
 *   private final ReentrantReadWriteLock rwl = new ReentrantReadWriteLock();
 *   private final Lock r = rwl.readLock();
 *   private final Lock w = rwl.writeLock();
 *
 *   public Data get(String key) {
 *     r.lock();
 *     try { return m.get(key); }
 *     finally { r.unlock(); }
 *   }
 *   public String[] allKeys() {
 *     r.lock();
 *     try { return m.keySet().toArray(); }
 *     finally { r.unlock(); }
 *   }
 *   public Data put(String key, Data value) {
 *     w.lock();
 *     try { return m.put(key, value); }
 *     finally { w.unlock(); }
 *   }
 *   public void clear() {
 *     w.lock();
 *     try { m.clear(); }
 *     finally { w.unlock(); }
 *   }
 * }}</pre>
 *
 * <h3>实现说明</h3>
 *
 * <p>此锁最多支持65535个递归写锁和65535个读锁。尝试超过这些限制会导致锁定方法抛出{@link Error}。
 *
 * @since 1.5
 * @author Doug Lea
 *
 *
 * TODO:
 *  参考链接:https://www.cnblogs.com/frankiedyz/p/15655865.html
 *  读写锁的升降级规则总结:
 *      1.ReentrantReadWriteLock不支持锁升级，因为可能有其他线程同时持有读锁，而读写锁之间是互斥的，因此升级为写锁存在冲突
 *      2.ReentrantReadWriteLock支持锁降级，因为如果该线程持有写锁时，一定没有其他线程持有读锁或写锁，因此降级为读锁不存在冲突
 *  公平锁和非公平锁:
 *      1.公平锁：无论是读线程还是写线程，在申请锁时都会检查是否有其他线程在同步队列中等待。如果有，则让步
 *      2.非公平锁：如果是读线程，在申请锁时会判断是否有写线程在同步队列中等待。如果有，则让步。不过这是为了防止写线程饿死，与公平策略无关；如果是写线程，则直接竞争锁资源，不会关心有无别的线程正在等待
 *  读锁与写锁:
 *      1.获取锁:
 *          1.1 写锁是互斥资源，获取写锁的逻辑主要在tryAcquire方法
 *          1.2 读锁是共享资源，获取读锁的逻辑主要在tryAcquireShared方法
 *      2.释放锁:
 *          2.1 写锁是互斥资源，释放写锁的逻辑主要在tryRelease方法
 *          2.2 读锁是共享资源，释放读锁的逻辑主要在tryReleaseShared方法
 */
public class ReentrantReadWriteLock
        implements ReadWriteLock, java.io.Serializable {
    private static final long serialVersionUID = -6992448646407690164L;
    /** 供读锁的内部类 */
    private final ReentrantReadWriteLock.ReadLock readerLock;
    /** 供写锁的内部类 */
    private final ReentrantReadWriteLock.WriteLock writerLock;
    /** 执行所有同步机制 */
    final Sync sync;

    /**
     * 创建一个具有默认（非公平）排序属性的新的{@code ReentrantReadWriteLock}。
     */
    public ReentrantReadWriteLock() {
        this(false);
    }

    /**
     * 创建一个具有给定公平性策略的新{@code ReentrantReadWriteLock}。
     *
     * @param fair {@code true} 表示此锁应该使用公平的排序策略
     */
    public ReentrantReadWriteLock(boolean fair) {
        sync = fair ? new FairSync() : new NonfairSync();
        readerLock = new ReadLock(this);
        writerLock = new WriteLock(this);
    }

    public ReentrantReadWriteLock.WriteLock writeLock() { return writerLock; }
    public ReentrantReadWriteLock.ReadLock  readLock()  { return readerLock; }

    /**
     * ReentrantReadWriteLock的同步实现。
     * 子类分为公平和非公平版本。
     */
    abstract static class Sync extends AbstractQueuedSynchronizer {
        private static final long serialVersionUID = 6317671515068378041L;

        /*
         * 读写计数提取常量和函数。
         * 锁状态在逻辑上被分为两个无符号短整型：
         * 低位部分表示独占（写入者）锁的持有计数，
         * 高位部分表示共享（读取者）持有计数。
         */

        // SHARED_SHIFT表示AQS中的state（int型，32位）的高16位，作为读状态，低16位作为写状态
        static final int SHARED_SHIFT   = 16;
        // SHARED_UNIT二级制为2^16，读锁加1，state加SHARED_UNIT
        static final int SHARED_UNIT    = (1 << SHARED_SHIFT);
        // MAX_COUNT就是写或读资源的最大数量，为2^16-1
        static final int MAX_COUNT      = (1 << SHARED_SHIFT) - 1;
        // 使用sharedCount方法获取读状态，使用exclusiveCount方法获取获取写状态
        static final int EXCLUSIVE_MASK = (1 << SHARED_SHIFT) - 1;

        /** 返回 count 中表示的共享持有数量  */
        static int sharedCount(int c)    { return c >>> SHARED_SHIFT; }
        /** 返回 count 中表示的独占持有数量  */
        static int exclusiveCount(int c) { return c & EXCLUSIVE_MASK; }

        /**
         * 用于每线程读持有计数的计数器。
         * 作为ThreadLocal维护；缓存在cachedHoldCounter中
         *
         * TODO:一句话总结，用于记录当前线程重入读锁的次数，主要只针对读锁，记录各个线程的读锁重入次数
         */
        static final class HoldCounter {
            int count = 0;
            // 这里使用线程的id而非直接引用，是为了方便GC
            final long tid = getThreadId(Thread.currentThread());
        }

        /**
         * ThreadLocal子类。
         * 为了反序列化机制的考虑，最简单的方式是显式定义。
         *
         * TODO:一句话总结，ThreadLocal子类，用于线程保存各自的HoldCounter对象
         */
        static final class ThreadLocalHoldCounter
            extends ThreadLocal<HoldCounter> {
            public HoldCounter initialValue() {
                return new HoldCounter();
            }
        }

        /**
         * 当前线程持有的可重入读锁数量。
         * 仅在构造函数和readObject中初始化。
         * 当线程的读持有计数降至0时被移除。
         *
         * TODO:一句话总结，线程局部变量readHolds，用于保存当前线程重入读锁的次数。如果该线程的读锁数减为0，则将该变量从线程局部域中移除
         */
        private transient ThreadLocalHoldCounter readHolds;

        /**
         * 最后一个成功获取readLock的线程的持有计数。
         * 这在常见情况下节省了ThreadLocal查找，即下一个释放锁的线程就是最后一个获取锁的线程。
         * 这个字段不是volatile的，因为它仅用作启发式优化，让线程可以缓存此值更好。
         *
         * <p>它可以比缓存读取持有计数的线程存活时间更长，但通过不保留对Thread的引用来避免垃圾保留问题。
         *
         * <p>通过良性数据竞争访问；依赖于内存模型的final字段和禁止"无中生有"值的保证。
         *
         * TODO:
         *  1.该变量cachedHoldCounter，用于保存最近获取到读锁的线程的重入次数
         *  2.设计该变量的目的：
         *      将其作为一个缓存，加快代码执行速度。
         *      因为获取、释放读锁的线程往往都是最近获取读锁的那个线程，虽然每个线程的重入次数都会使用readHolds来保存，但使用readHolds变量会涉及到ThreadLocal内部的查找（lookup），这是存在一定开销的。
         *      有了cachedHoldCounter这个缓存后，就不用每次都在ThreadLocal内部查找，加快了代码执行速度。
         */
        private transient HoldCounter cachedHoldCounter;

        /**
         * firstReader 是第一个获取读锁的线程。
         * firstReaderHoldCount 是 firstReader 的持有计数。
         *
         * <p>更准确地说，firstReader 是最近一个将共享计数从 0 变为 1 的线程，
         * 并且此后没有释放读锁；如果没有这样的线程，则为 null。
         *
         * <p>除非线程在不放弃其读锁的情况下终止，否则不会导致垃圾保留问题，
         * 因为 tryReleaseShared 会将其设置为 null。
         *
         * <p>通过良性数据竞争访问；依赖于内存模型对引用的"无中生有"保证。
         *
         * <p>这使得对无竞争读锁的读取持有跟踪变得非常廉价。
         */
        private transient Thread firstReader = null;
        private transient int firstReaderHoldCount;

        Sync() {
            readHolds = new ThreadLocalHoldCounter();
            setState(getState()); // ensures visibility of readHolds
        }

        /*
         * 获取和释放锁对于公平锁和非公平锁使用相同的代码，
         * 但在队列非空时，它们在是否/如何允许"闯入"(barging)方面有所不同。
         */

        /**
         * 返回当前线程在尝试获取读锁，并且在其他条件都满足的情况下，
         * 是否应该因为超越其他等待线程的策略而被阻塞。
         */
        abstract boolean readerShouldBlock();

        /**
         * 返回当前线程在尝试获取写锁，并且在其他条件都满足的情况下，
         * 是否应该因为超越其他等待线程的策略而被阻塞。
         */
        abstract boolean writerShouldBlock();

        /*
         * 注意，tryRelease 和 tryAcquire 可能会被Conditions 调用。
         * 因此，它们的参数可能同时包含读锁和写锁，这些锁可能在条件等待期间全部释放，并在 tryAcquire 中重新建立。
         */

        // TODO:用于释放写锁
        protected final boolean tryRelease(int releases) {
            // 如果当前线程没有持有写锁就调用该方法，说明是非法调用，直接抛出异常
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            // 计算新的锁状态
            int nextc = getState() - releases;
            // 判断新的锁状态是否等于0，如果等于0，说明写锁的重入次数已经归零，直接更新锁相关信息，完全释放锁
            boolean free = exclusiveCount(nextc) == 0;
            if (free)
                // TODO:完全释放锁时，一定要先执行setExclusiveOwnerThread，再执行setState，这样才能保证线程安全。
                setExclusiveOwnerThread(null);
            setState(nextc);
            return free;
        }

        // TODO:用于获取写锁
        protected final boolean tryAcquire(int acquires) {
            /**
             * 执行步骤：
             * 1. 如果读锁计数非零或写锁计数非零且拥有者是不同的线程，则获取失败。
             * 2. 如果计数将达到饱和，则失败。（这只可能发生在计数已经非零的情况下。）
             * 3. 否则，如果该线程是重入获取或者队列策略允许它获取锁，则该线程有资格获取锁。
             *    如果可以获取锁，则更新状态并设置拥有者。
             */

            // 获取当前线程
            Thread current = Thread.currentThread();
            // 获取当前锁状态
            int c = getState();
            // 获取锁状态对应的写锁状态
            int w = exclusiveCount(c);
            /**
             * TODO:
             *  条件 c != 0分析:
             *      1.如果为true，说明当前锁状态非零，存在线程获取了锁，但不知道是读锁还是写锁。
             *      2.如果为false，说明当前锁状态为零，说明没有线程获取锁。
             */
            if (c != 0) {
                /**
                 * TODO:
                 *  条件1 w == 0 分析如下:
                 *      1.1 如果为true，说明写锁状态为零，当前锁是读锁。
                 *          由于当前线程获取的是写锁，直接返回false。
                 *          该条件为true，不会判断条件2 进行锁拥有者判断，说明不支持锁升级，由读锁升级为写锁。
                 *      2.2 如果为false，说明写锁状态非零，当前锁是写锁。
                 *          需要判断条件2 current != getExclusiveOwnerThread() 根据当前线程是否是锁拥有者，进行下一步处理
                 *  条件2 current != getExclusiveOwnerThread() 分析如下:
                 *      2.1 如果为true，说明当前线程不是写锁的拥有者，由于写锁互斥，当前线程获取失败，直接返回false。
                 *      2.2 如果为false，说明当前线程是写锁的拥有者，接下来进行锁重入处理。
                 */
                if (w == 0 || current != getExclusiveOwnerThread())
                    return false;
                // TODO:执行到这里时，说明当前线程是写锁的拥有者，如果计算的重入次数超过阈值上限，则抛出异常
                if (w + exclusiveCount(acquires) > MAX_COUNT)
                    throw new Error("Maximum lock count exceeded");
                // 更新锁状态
                setState(c + acquires);
                return true;
            }
            /**
             * TODO:
             *  执行到这里时，说明当前锁状态为零，当前线程可以获取写锁
             *  {@link #writerShouldBlock()}中包含了公平性策略的逻辑，根据Sync的子类FairSync或NonfairSync的实现返回不同的值。
             *  条件1 writerShouldBlock() 分析如下:
             *      1.1 如果为true，则说明Sync的实际类型是FairSync，是公平锁。
             *          这也说明了当前线程不应该获取锁，因为同步队列中有其他线程在等待。
             *      1.2 如果为false，则不能判断Sync的实际类型是哪一种。
             *          如果Sync是FairSync，则说明同步队列中没有其他线程在等待，当前线程会执行条件2的CAS操作尝试获取锁。
             *          如果Sync是NonfairSync，该方法返回值为false，不管同步队列是否其他线程等待，当前线程会执行条件2的CAS操作尝试获取锁。
             *   条件2 !compareAndSetState(c, c + acquires) ，该操作是CAS设置锁状态，分析如下:
             *      2.1 如果为true，说明CAS操作失败，当前线程竞争锁失败，方法体返回false。
             *      2.2 如果为false，说明CAS操作成功，当前线程获取锁成功，之后设置独占线程为当前线程。
             */
            if (writerShouldBlock() ||
                !compareAndSetState(c, c + acquires))
                return false;
            setExclusiveOwnerThread(current);
            return true;
        }

        // TODO:用于释放读锁
        protected final boolean tryReleaseShared(int unused) {
            // 获取当前线程
            Thread current = Thread.currentThread();
            // 判断当前线程是否是第一个获取读锁的线程
            if (firstReader == current) {
                // assert firstReaderHoldCount > 0;
                if (firstReaderHoldCount == 1)
                    firstReader = null;
                else
                    firstReaderHoldCount--;
            } else {
                // TODO:执行到这里时，说明当前线程不是第一个获取读锁的线程
                HoldCounter rh = cachedHoldCounter;
                if (rh == null || rh.tid != getThreadId(current))
                    rh = readHolds.get();
                int count = rh.count;
                if (count <= 1) {
                    // TODO:count - 1 <= 0，说明已经完全释放读锁，需要及时从readHolds中移除当前线程的读锁持有计数，切断rh与readHolds的联系，但不会影响rh的使用
                    readHolds.remove();
                    // 异常处理
                    if (count <= 0)
                        throw unmatchedUnlockException();
                }
                --rh.count;
            }
            // 自旋尝试更新锁状态
            for (;;) {
                int c = getState();
                int nextc = c - SHARED_UNIT;
                if (compareAndSetState(c, nextc))
                    /**
                     * 释放读锁对读线程没有影响， 但如果现在读锁和写锁都空闲的话， 它可能会允许等待的写线程继续执行。
                     *
                     * TODO:
                     *  nextc == 0 分析如下:
                     *      1.如果为true，说明读锁和写锁都空闲了，接下来可以唤醒等待的其他线程。
                     *      2.如果为false，说明读锁仍然被其他线程持有，当前线程不需要唤醒其他线程。
                     */
                    return nextc == 0;
            }
        }

        private IllegalMonitorStateException unmatchedUnlockException() {
            return new IllegalMonitorStateException(
                "attempt to unlock read lock, not locked by current thread");
        }

        // TODO:用于获取读锁
        protected final int tryAcquireShared(int unused) {
            /*
             * 执行步骤：
             * 1. 如果写锁被另一个线程持有，则失败。
             * 2. 否则，该线程有资格获取锁（相对于状态而言），所以检查是否应该因队列策略而阻塞。
             *    如果不需要阻塞，则尝试通过CAS操作状态和更新计数来授予锁。
             *    注意，此步骤不检查可重入获取，这被推迟到完整版本中，以避免在更典型的非可重入情况下必须检查持有计数。
             * 3. 如果步骤2失败，要么是因为线程明显不符合条件，要么是CAS失败，要么是计数饱和，则链接到带有完整重试循环的版本。
             */

            // 获取当前线程
            Thread current = Thread.currentThread();
            // 获取当前锁状态
            int c = getState();
            /**
             * TODO:
             *  条件1 exclusiveCount(c) != 0 分析如下:
             *      1.1 如果为true，说明当前写锁状态非零，存在线程获取了写锁。
             *          接下来继续判断条件2 getExclusiveOwnerThread() != current，判断持有写锁的线程是不是当前线程，根据不同情况进行相关处理。
             *          &&与操作的继续判断逻辑，说明支持锁降级，由写锁降级为读锁。
             *      1.2 如果为false，说明当前写锁状态为零，当前线程可以尝试获取读锁。
             *  条件2 getExclusiveOwnerThread() != current 分析如下:
             *      2.1 如果为true，说明当前线程不是写锁的拥有者。
             *          因为写锁是线程互斥的，所以当前线程无法获取读锁，直接返回-1。
             *      2.2 如果为false，说明当前线程是写锁的拥有者，接下来进行锁降级处理。
             */
            if (exclusiveCount(c) != 0 &&
                getExclusiveOwnerThread() != current)
                return -1;
            // 获取读锁的共享计数
            int r = sharedCount(c);
            /**
             * TODO:
             *  条件1 !readerShouldBlock() 分析如下:
             *       {@link #readerShouldBlock()}中包含了公平性策略的逻辑，根据Sync的子类FairSync或NonfairSync的实现返回不同的值。
             *       1.1 如果Sync是FairSync，readerShouldBlock方法会先判断同步队列中是否有其他线程在等待
             *           如果同步队列存在其他线程等待，readerShouldBlock返回true，当前线程不应该获取读锁。
             *           如果同步队列不存在其他线程等待，readerShouldBlock返回false，当前线程接下来可以尝试获取读锁。
             *       1.2 如果Sync是NonfairSync，readerShouldBlock方法根据情况返回true或false。
             *           因为其中包含了防止写线程饿死的启发式逻辑，详见{@link #apparentlyFirstQueuedIsExclusive()}。
             *  条件2 r < MAX_COUNT，只是为了防止读锁重入次数超过上限。
             *  条件3 compareAndSetState(c, c + SHARED_UNIT)，CAS操作将读锁状态加一，分析如下:
             *      3.1 如果为true，说明CAS操作成功，当前线程获取读锁成功，接下if代码块的内容就是原子操作，具体分析见代码块里面的内容。
             *      3.2 如果为false，说明CAS操作失败，当前线程获取读锁失败。
             */
            if (!readerShouldBlock() &&
                r < MAX_COUNT &&
                compareAndSetState(c, c + SHARED_UNIT)) {
                /**
                 * TODO:
                 *  条件1 r == 0 分析如下:
                 *      1.1 如果为true，CAS操作前，锁状态为0，说明当前线程是第一个获取读锁的线程。
                 *          线程需要设置firstReader和firstReaderHoldCount，该操作只有第一个获取读锁的线程才会执行，保证了原子性操作，线程安全。
                 *      1.2 如果为false，CAS操作前，锁状态非0，说明当前线程不是第一个获取读锁的线程。
                 *          接下来，进行其他条件判断处理操作。
                 *  条件2 firstReader == current 分析如下:
                 *      2.1 如果为true，说明当前线程是第一个获取读锁的线程。
                 *          线程操作firstReaderHoldCount加1，表示当前线程重入读锁的次数，该操作只有第一个获取读锁的线程才会执行，保证了原子性操作，线程安全。
                 *      2.2 如果为false，说明当前线程不是第一个获取读锁的线程。
                 *          接下来，进行其他条件判断处理操作。
                 *  else分支代码内容分析见代码块里面的内容。
                 */
                if (r == 0) {
                    firstReader = current;
                    firstReaderHoldCount = 1;
                } else if (firstReader == current) {
                    firstReaderHoldCount++;
                } else {
                    /**
                     * TODO:
                     *  执行到这里时，说明当前线程不是首个获取读锁的线程，需要将读锁计数器信息记录到readHolds中。
                     *  在代码块中，线程都只会操作自己对应的读锁计数器，不能操作其他线程的读锁计数器，保证了线程安全。
                     */
                    // 获取最近获取读锁的线程的计数器
                    HoldCounter rh = cachedHoldCounter;
                    /**
                     * TODO:
                     *  通常当前获取读锁的线程就是最近获取到读锁的线程，所以直接用缓存cachedHoldCounter进行优化。
                     *  条件1 rh == null 析如下:
                     *      1.1 如果为true，则cachedHoldCounter变量为null，说明cachedHoldCounter还未初始化，说明当前线程是第二个获取读锁的线程，仅次于firstReader获取读锁。
                     *          当前线程需要调用readHolds.get()方法初始化并获取自己的读锁计数器。
                     *      1.2 如果为false，则说明cachedHoldCounter变量不为null，说明cachedHoldCounter已经初始化过，在此之前已经发生了两个线程的获取读锁操作。
                     *          接下来判断条件2 rh.tid != getThreadId(current)，根据当前线程是否是最近获取读锁的线程，进行下一步处理。
                     *  条件2 rh.tid != getThreadId(current) 分析如下:
                     *      2.1 如果为true，说明当前线程不是最近获取读锁的线程。
                     *          当前线程需要调用readHolds.get()方法获取自己的读锁计数器。
                     *      2.2 如果为false，说明当前线程是最近获取读锁的线程。
                     */
                    if (rh == null || rh.tid != getThreadId(current))
                        cachedHoldCounter = rh = readHolds.get();
                    /**
                     * TODO:
                     *  执行到这里的前置条件是cachedHoldCounter != null && rh.tid == getThreadId(current)，说明当前线程是最近获取读锁的线程。
                     *  这个条件分支的目的是处理以下场景：
                     *      最近获取读锁的线程（当前线程）之前可能已经释放了所有的读锁（rh.count == 0），在{@link #tryReleaseShared(int)}方法中，线程会执行readHolds.remove()，导致readHolds里面没有关于该线程的读锁计数器信息。
                     *      但现在这个线程又重新获取读锁，而readHolds并没有关于该线程的读锁计数器信息，这里需要重新设置该线程的读锁计数器。
                     */
                    else if (rh.count == 0)
                        readHolds.set(rh);
                    rh.count++;
                }
                return 1;
            }
            // 执行兜底方法
            return fullTryAcquireShared(current);
        }

        /**
         * 完整版本的读取锁获取过程，处理CAS失败以及在tryAcquireShared中未处理的可重入读取。
         */
        final int fullTryAcquireShared(Thread current) {
            /**
             * 这段代码部分上与tryAcquireShared中的代码重复，但总体上更简单，因为它不会使tryAcquireShared因重试和延迟读取持有计数之间的交互而变得复杂。
             */
            HoldCounter rh = null;
            // 自旋兜底
            for (;;) {
                // 获取当前锁状态
                int c = getState();
                // 判断当前锁状态的写锁状态是否非零
                if (exclusiveCount(c) != 0) {
                    /**
                     * TODO:
                     *  执行到这里时，说明有线程持有写锁，这里需要判断当前线程是不是持有写锁的线程。
                     *      1.如果是当前线程持有写锁，则说明当前线程在执行锁降级操作。
                     *      2.如果不是当前线程持有写锁，则获取不了读锁，返回-1，表示获取失败。
                     */
                    if (getExclusiveOwnerThread() != current)
                        return -1;
                    // 否则我们持有独占锁；在此阻塞会导致死锁。

                    // TODO:执行该else if分支时，说明当锁状态为0时，当前线程可以尝试获取读锁，条件readerShouldBlock()包含公平与非公平处理机制。
                } else if (readerShouldBlock()) {
                    // TODO:如果当前线程就是firstReader，那么它一定是重入读，这里不会让它失败，而是重新loop直到公平性判断不阻塞为止
                    if (firstReader == current) {
                        // assert firstReaderHoldCount > 0;
                    } else {
                        /**
                         * TODO:
                         *  执行到这里的前置条件:
                         *      1.readerShouldBlock()返回值为true，说明当前线程此时应该阻塞，不应该获取读锁。
                         *      2.当前线程不是firstReader
                         */
                        if (rh == null) {
                            rh = cachedHoldCounter;
                            if (rh == null || rh.tid != getThreadId(current)) {
                                rh = readHolds.get();
                                /**
                                 * TODO:
                                 *  1.执行到这里的目的是为了获取当前线程的读锁计数器，将其赋值给rh变量。
                                 *  2.下面的if分支是为了处理当前线程的读锁计数器为0的情况，分析如下:
                                 *      2.1 由于readerShouldBlock()返回值为true，说明当前线程应该阻塞，不应该获取读锁。
                                 *      2.2 当前线程的读锁计数器为0，说明当前线程之前没有获取过读锁，获取的计数器rh是刚从readHolds中初始化生成的，而此时rh目前用不着，为了避免内存泄漏，这里将其从readHolds中移除。
                                 *          注意!!!从readHolds中移除rh并不会实际删除rh，只是切断rh与readHolds的联系。
                                 */
                                if (rh.count == 0)
                                    readHolds.remove();
                            }
                        }
                        // TODO:当前线程既不持有读锁（不是重入读），并且被公平性判断为应该阻塞，那么就获取失败
                        if (rh.count == 0)
                            return -1;
                    }
                }
                /**
                 * TODO:
                 *  执行到这里的前置条件:
                 *      1.当前锁状态为0，说明没有线程获取锁。
                 *      2.readerShouldBlock()返回值为false，说明当前线程不应该阻塞，可以尝试获取读锁。
                 */
                // 如果读锁共享计数已经饱和，则获取失败
                if (sharedCount(c) == MAX_COUNT)
                    throw new Error("Maximum lock count exceeded");
                /**
                 * TODO:
                 *  下面部分的逻辑与{@link #tryAcquireShared(int)}方法中的逻辑相同，都是CAS操作尝试获取读锁。
                 *  区别:
                 *      1.{@link #tryAcquireShared(int)}方法中执行一次
                 *      2.该方法会在CAS失败时进行自旋重试，直到获取成功。
                 */
                if (compareAndSetState(c, c + SHARED_UNIT)) {
                    if (sharedCount(c) == 0) {
                        firstReader = current;
                        firstReaderHoldCount = 1;
                    } else if (firstReader == current) {
                        firstReaderHoldCount++;
                    } else {
                        if (rh == null)
                            rh = cachedHoldCounter;
                        if (rh == null || rh.tid != getThreadId(current))
                            rh = readHolds.get();
                        else if (rh.count == 0)
                            readHolds.set(rh);
                        rh.count++;
                        cachedHoldCounter = rh; // cache for release
                    }
                    return 1;
                }
            }
        }

        /**
         * 执行写锁的tryLock，在两种模式下都启用闯入(barging)。
         * 这在效果上与tryAcquire相同，只是不调用writerShouldBlock方法。
         */
        final boolean tryWriteLock() {
            Thread current = Thread.currentThread();
            int c = getState();
            if (c != 0) {
                int w = exclusiveCount(c);
                if (w == 0 || current != getExclusiveOwnerThread())
                    return false;
                if (w == MAX_COUNT)
                    throw new Error("Maximum lock count exceeded");
            }
            // TODO:相比于tryAcquire方法，这里缺少对公平性判断（writerShouldBlock），其他逻辑大致相同
            if (!compareAndSetState(c, c + 1))
                return false;
            setExclusiveOwnerThread(current);
            return true;
        }

        /**
         * 执行读锁的tryLock，在两种模式下都启用闯入(barging)。
         * 这在效果上与tryAcquireShared相同，只是不调用readerShouldBlock方法。
         */
        final boolean tryReadLock() {
            Thread current = Thread.currentThread();
            for (;;) {
                int c = getState();
                if (exclusiveCount(c) != 0 &&
                    getExclusiveOwnerThread() != current)
                    return false;
                int r = sharedCount(c);
                if (r == MAX_COUNT)
                    throw new Error("Maximum lock count exceeded");
                if (compareAndSetState(c, c + SHARED_UNIT)) {
                    if (r == 0) {
                        firstReader = current;
                        firstReaderHoldCount = 1;
                    } else if (firstReader == current) {
                        firstReaderHoldCount++;
                    } else {
                        HoldCounter rh = cachedHoldCounter;
                        if (rh == null || rh.tid != getThreadId(current))
                            cachedHoldCounter = rh = readHolds.get();
                        else if (rh.count == 0)
                            readHolds.set(rh);
                        rh.count++;
                    }
                    return true;
                }
            }
        }

        protected final boolean isHeldExclusively() {
            // While we must in general read state before owner,
            // we don't need to do so to check if current thread is owner
            return getExclusiveOwnerThread() == Thread.currentThread();
        }

        // Methods relayed to outer class

        final ConditionObject newCondition() {
            return new ConditionObject();
        }

        final Thread getOwner() {
            // Must read state before owner to ensure memory consistency
            return ((exclusiveCount(getState()) == 0) ?
                    null :
                    getExclusiveOwnerThread());
        }

        final int getReadLockCount() {
            return sharedCount(getState());
        }

        final boolean isWriteLocked() {
            return exclusiveCount(getState()) != 0;
        }

        final int getWriteHoldCount() {
            return isHeldExclusively() ? exclusiveCount(getState()) : 0;
        }

        final int getReadHoldCount() {
            if (getReadLockCount() == 0)
                return 0;

            Thread current = Thread.currentThread();
            if (firstReader == current)
                return firstReaderHoldCount;

            HoldCounter rh = cachedHoldCounter;
            if (rh != null && rh.tid == getThreadId(current))
                return rh.count;

            int count = readHolds.get().count;
            if (count == 0) readHolds.remove();
            return count;
        }

        /**
         * 从流中重构实例（即反序列化它）。
         */
        private void readObject(java.io.ObjectInputStream s)
            throws java.io.IOException, ClassNotFoundException {
            s.defaultReadObject();
            readHolds = new ThreadLocalHoldCounter();
            setState(0); // reset to unlocked state
        }

        final int getCount() { return getState(); }
    }

    /**
     * Sync的非公平版本
     */
    static final class NonfairSync extends Sync {
        private static final long serialVersionUID = -8159625535654395037L;
        final boolean writerShouldBlock() {
            return false; // writers can always barge
        }
        final boolean readerShouldBlock() {
            /* 作为一种避免写入者无限期饥饿的启发式方法，
             * 如果队列的头部(如果存在)看起来是一个等待的写入者线程，则阻塞。
             * 这只是一种概率效应，因为如果有一个等待的写入者在其他已启用的，但尚未从队列中排出的读取者之后，新的读取者将不会被阻塞。
             */
            return apparentlyFirstQueuedIsExclusive();
        }
    }

    /**
     * Sync的公平版本
     */
    static final class FairSync extends Sync {
        private static final long serialVersionUID = -2274990926593161451L;
        final boolean writerShouldBlock() {
            return hasQueuedPredecessors();
        }
        final boolean readerShouldBlock() {
            return hasQueuedPredecessors();
        }
    }

    /**
     * 由方法 {@link ReentrantReadWriteLock#readLock} 返回的锁。
     */
    public static class ReadLock implements Lock, java.io.Serializable {
        private static final long serialVersionUID = -5992448646407690164L;
        private final Sync sync;

        /**
         * 供子类使用的构造函数
         *
         * @param lock 外部锁对象
         * @throws NullPointerException 如果锁为null
         */
        protected ReadLock(ReentrantReadWriteLock lock) {
            sync = lock.sync;
        }

        /**
         * 获取读锁。
         *
         * <p>如果写锁没有被其他线程持有，则获取读锁并立即返回。
         *
         * <p>如果写锁被其他线程持有，那么当前线程会在线程调度时被禁用，
         * 并处于休眠状态，直到读锁被获取为止。
         */
        public void lock() {
            sync.acquireShared(1);
        }

        /**
         * 获取读锁，除非当前线程被{@linkplain Thread#interrupt 中断}。
         *
         * <p>如果写锁没有被其他线程持有，则获取读锁并立即返回。
         *
         * <p>如果写锁被其他线程持有，则当前线程会在线程调度时被禁用，
         * 并处于休眠状态，直到发生以下两种情况之一：
         *
         * <ul>
         *
         * <li>读锁被当前线程获取；或
         *
         * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程。
         *
         * </ul>
         *
         * <p>如果当前线程：
         *
         * <ul>
         *
         * <li>在进入此方法时已设置中断状态；或
         *
         * <li>在获取读锁的过程中被{@linkplain Thread#interrupt 中断}，
         *
         * </ul>
         *
         * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
         *
         * <p>在此实现中，由于此方法是显式的中断点，因此优先响应中断，而非正常或可重入的锁获取。
         *
         * @throws InterruptedException 如果当前线程被中断
         */
        public void lockInterruptibly() throws InterruptedException {
            sync.acquireSharedInterruptibly(1);
        }

        /**
         * 仅在调用时写锁没有被其他线程持有的情况下获取读锁。
         *
         * <p>如果写锁没有被其他线程持有，则获取读锁并立即返回值{@code true}。
         * 即使这个锁已被设置为使用公平排序策略，调用{@code tryLock()}也<em>会</em>在读锁可用时立即获取它，而不管是否有其他线程正在等待读锁。
         * 这种"闯入"行为在某些情况下可能很有用，尽管它破坏了公平性。
         * 如果你想遵守这个锁的公平性设置，那么请使用{@link #tryLock(long, TimeUnit) tryLock(0, TimeUnit.SECONDS)}，它几乎等效（它还会检测中断）。
         *
         * <p>如果写锁被其他线程持有，则此方法将立即返回值{@code false}。
         *
         * @return {@code true} 如果获取了读锁
         */
        public boolean tryLock() {
            return sync.tryReadLock();
        }

        /**
         * 在指定的等待时间内，如果写锁没有被其他线程持有且当前线程没有被{@linkplain Thread#interrupt 中断}，则获取读锁。
         *
         * <p>如果写锁没有被其他线程持有，则获取读锁并立即返回值{@code true}。
         * 如果这个锁被设置为使用公平排序策略，则当有其他线程正在等待该锁时，即使锁可用也<em>不会</em>被获取。
         * 这与{@link #tryLock()}方法形成对比。
         * 如果你想要一个允许在公平锁上闯入(barging)的定时{@code tryLock}，可以将定时和非定时形式结合起来：
         *
         *  <pre> {@code
         * if (lock.tryLock() ||
         *     lock.tryLock(timeout, unit)) {
         *   ...
         * }}</pre>
         *
         * <p>如果写锁被其他线程持有，则当前线程会在线程调度时被禁用，并处于休眠状态，直到发生以下三种情况之一：
         *
         * <ul>
         *
         * <li>读锁被当前线程获取；或
         *
         * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程；或
         *
         * <li>指定的等待时间已过。
         *
         * </ul>
         *
         * <p>如果读锁被获取，则返回值{@code true}。
         *
         * <p>如果当前线程：
         *
         * <ul>
         *
         * <li>在进入此方法时已设置中断状态；或
         *
         * <li>在获取读锁的过程中被{@linkplain Thread#interrupt 中断}，
         *
         * </ul> 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
         *
         * <p>如果指定的等待时间已过，则返回值{@code false}。如果时间小于或等于零，该方法将完全不等待。
         *
         * <p>在此实现中，由于此方法是显式的中断点，因此优先响应中断，而非正常或可重入的锁获取，且优先于报告等待时间的流逝。
         *
         * @param timeout 等待读锁的时间
         * @param unit 超时参数的时间单位
         * @return {@code true} 如果获取了读锁
         * @throws InterruptedException 如果当前线程被中断
         * @throws NullPointerException 如果时间单位为null
         */
        public boolean tryLock(long timeout, TimeUnit unit)
                throws InterruptedException {
            return sync.tryAcquireSharedNanos(1, unit.toNanos(timeout));
        }

        /**
         * 尝试释放此锁。
         *
         * <p>如果读取器的数量现在为零，则锁将变为可用，以供写锁获取尝试使用。
         */
        public void unlock() {
            sync.releaseShared(1);
        }

        /**
         * 抛出 {@code UnsupportedOperationException} ，因为{@code ReadLocks} 不支持条件变量。
         *
         * @throws UnsupportedOperationException 总是抛出
         */
        public Condition newCondition() {
            throw new UnsupportedOperationException();
        }

        /**
         * 返回一个识别此锁以及其锁状态的字符串。
         * 状态（在方括号中）包括字符串 {@code "Read locks ="}，后跟持有的读锁数量。
         *
         * @return 识别此锁及其锁状态的字符串
         */
        public String toString() {
            int r = sync.getReadLockCount();
            return super.toString() +
                "[Read locks = " + r + "]";
        }
    }

    /**
     * 由方法 {@link ReentrantReadWriteLock#writeLock} 返回的锁。
     */
    public static class WriteLock implements Lock, java.io.Serializable {
        private static final long serialVersionUID = -4992448646407690164L;
        private final Sync sync;

        /**
         * 供子类使用的构造函数
         *
         * @param lock 外部锁对象
         * @throws NullPointerException 如果锁为null
         */
        protected WriteLock(ReentrantReadWriteLock lock) {
            sync = lock.sync;
        }

        /**
         * 获取写锁。
         *
         * <p>如果读锁和写锁都没有被其他线程持有，则获取写锁并立即返回，将写锁持有计数设置为一。
         *
         * <p>如果当前线程已经持有写锁，则持有计数加一，方法立即返回。
         *
         * <p>如果锁被另一个线程持有，则当前线程会在线程调度时被禁用，并处于休眠状态，直到写锁被获取，此时写锁持有计数设置为一。
         */
        public void lock() {
            sync.acquire(1);
        }

        /**
         * 获取写锁，除非当前线程被{@linkplain Thread#interrupt 中断}。
         *
         * <p>如果读锁和写锁都没有被其他线程持有，则获取写锁并立即返回，将写锁持有计数设置为一。
         *
         * <p>如果当前线程已经持有这个锁，则持有计数加一，方法立即返回。
         *
         * <p>如果锁被另一个线程持有，则当前线程会在线程调度时被禁用，并处于休眠状态，直到发生以下两种情况之一：
         *
         * <ul>
         *
         * <li>写锁被当前线程获取；或
         *
         * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程。
         *
         * </ul>
         *
         * <p>如果写锁被当前线程获取，则锁持有计数设置为一。
         *
         * <p>如果当前线程：
         *
         * <ul>
         *
         * <li>在进入此方法时已设置中断状态；或
         *
         * <li>在获取写锁的过程中被{@linkplain Thread#interrupt 中断}，
         *
         * </ul>
         *
         * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
         *
         * <p>在此实现中，由于此方法是显式的中断点，因此优先响应中断，而非正常或可重入的锁获取。
         *
         * @throws InterruptedException 如果当前线程被中断
         */
        public void lockInterruptibly() throws InterruptedException {
            sync.acquireInterruptibly(1);
        }

        /**
         * 仅当调用时写锁没有被其他线程持有的情况下获取写锁。
         *
         * <p>如果读锁和写锁都没有被其他线程持有，则获取写锁并立即返回值{@code true}，将写锁持有计数设置为一。
         * 即使此锁已被设置为使用公平排序策略，调用{@code tryLock()} <em>也会</em>在锁可用时立即获取锁，不管是否有其他线程正在等待写锁。
         * 这种"闯入"行为在某些情况下可能很有用，即使它破坏了公平性。
         * 如果你想遵守此锁的公平性设置，则使用{@link #tryLock(long, TimeUnit) tryLock(0, TimeUnit.SECONDS)}几乎等效（它还会检测中断）。
         *
         * <p>如果当前线程已经持有此锁，则持有计数增加一，并且方法返回{@code true}。
         *
         * <p>如果锁被另一个线程持有，则此方法将立即返回值{@code false}。
         *
         * @return {@code true} 如果锁是空闲的并且被当前线程获取，或者写锁已经被当前线程持有；否则{@code false}。
         */
        public boolean tryLock( ) {
            return sync.tryWriteLock();
        }

        /**
         * 如果写锁没有在指定的等待时间内被另一个线程持有，且当前线程没有被{@linkplain Thread#interrupt 中断}，则获取写锁。
         *
         * <p>如果读锁和写锁都没有被其他线程持有，则获取写锁并立即返回值{@code true}，将写锁持有计数设置为一。
         * 如果此锁已被设置为使用公平排序策略，则当有其他线程正在等待写锁时，即使锁可用也<em>不会</em>被获取。
         * 这与{@link #tryLock()}方法形成对比。
         * 如果你想要一个允许在公平锁上闯入(barging)的定时{@code tryLock}，可以将定时和非定时形式结合起来：
         *
         *  <pre> {@code
         * if (lock.tryLock() ||
         *     lock.tryLock(timeout, unit)) {
         *   ...
         * }}</pre>
         *
         * <p>如果当前线程已经持有这个锁，则持有计数增加一，并且方法返回{@code true}。
         *
         * <p>如果锁被另一个线程持有，则当前线程会在线程调度时被禁用，并处于休眠状态，直到发生以下三种情况之一：
         *
         * <ul>
         *
         * <li>写锁被当前线程获取；或
         *
         * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程；或
         *
         * <li>指定的等待时间已过
         *
         * </ul>
         *
         * <p>如果写锁被获取，则返回值{@code true}，写锁持有计数设置为一。
         *
         * <p>如果当前线程：
         *
         * <ul>
         *
         * <li>在进入此方法时已设置中断状态；或
         *
         * <li>在获取写锁的过程中被{@linkplain Thread#interrupt 中断}，
         *
         * </ul>
         *
         * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
         *
         * <p>如果指定的等待时间已过，则返回值{@code false}。如果时间小于或等于零，该方法将完全不等待。
         *
         * <p>在此实现中，由于此方法是显式的中断点，因此优先响应中断，而非正常或可重入的锁获取，且优先于报告等待时间的流逝。
         *
         * @param timeout 等待写锁的时间
         * @param unit 超时参数的时间单位
         *
         * @return {@code true} 如果锁是空闲的并且被当前线程获取，或者写锁已经被当前线程持有；{@code false} 如果在锁可以被获取之前等待时间已过。
         *
         * @throws InterruptedException 如果当前线程被中断
         * @throws NullPointerException 如果时间单位为null
         */
        public boolean tryLock(long timeout, TimeUnit unit)
                throws InterruptedException {
            return sync.tryAcquireNanos(1, unit.toNanos(timeout));
        }

        /**
         * 尝试释放此锁。
         *
         * <p>如果当前线程是此锁的持有者，则持有计数递减。如果持有计数现在为零，则释放锁。
         * 如果当前线程不是此锁的持有者，则抛出{@link IllegalMonitorStateException}。
         *
         * @throws IllegalMonitorStateException 如果当前线程未持有此锁
         */
        public void unlock() {
            sync.release(1);
        }

        /**
         * 返回一个用于此{@link Lock}实例的{@link Condition}实例。
         * <p>当与内置的监视器锁一起使用时，返回的{@link Condition}实例支持与{@link Object}监视器方法
         * ({@link Object#wait() wait}, {@link Object#notify notify}, 和{@link Object#notifyAll notifyAll})
         * 相同的用法。
         *
         * <ul>
         *
         * <li>如果在调用任何{@link Condition}方法时未持有此写锁，则会抛出{@link IllegalMonitorStateException}。
         * （读锁独立于写锁持有，所以不会被检查或影响。
         * 然而，当当前线程也获取了读锁时调用条件等待方法本质上总是一个错误，因为可能解除其阻塞的其他线程将无法获取写锁。）
         *
         * <li>当调用条件{@linkplain Condition#await() 等待}方法时，写锁被释放，并且在它们返回之前，写锁被重新获取，锁持有计数恢复到调用该方法时的状态。
         *
         * <li>如果线程在等待时被{@linkplain Thread#interrupt 中断}，则等待将终止，会抛出{@link InterruptedException}，并且线程的中断状态将被清除。
         *
         * <li>等待的线程按FIFO顺序被唤醒。
         *
         * <li>从等待方法返回的线程重新获取锁的顺序与线程最初获取锁的顺序相同，在默认情况下这个顺序是不特定的，
         * 但对于<em>公平</em>锁，会优先考虑等待时间最长的线程。
         *
         * </ul>
         *
         * @return Condition对象
         */
        public Condition newCondition() {
            return sync.newCondition();
        }

        /**
         * 返回一个识别此锁以及其锁状态的字符串。
         * 状态（在方括号中）包括字符串 {@code "Unlocked"}（未锁定）
         * 或字符串 {@code "Locked by"}（被锁定）
         * 后跟拥有线程的{@linkplain Thread#getName 名称}。
         *
         * @return 识别此锁及其锁状态的字符串
         */
        public String toString() {
            Thread o = sync.getOwner();
            return super.toString() + ((o == null) ?
                                       "[Unlocked]" :
                                       "[Locked by thread " + o.getName() + "]");
        }

        /**
         * 查询此写锁是否被当前线程持有。
         * 效果与{@link ReentrantReadWriteLock#isWriteLockedByCurrentThread}相同。
         *
         * @return {@code true}如果当前线程持有此锁，否则为{@code false}
         * @since 1.6
         */
        public boolean isHeldByCurrentThread() {
            return sync.isHeldExclusively();
        }

        /**
         * 查询当前线程对这个写锁的持有次数。
         * 线程对锁的每次加锁动作如果没有对应的解锁动作，就会形成一次持有。
         * 效果与{@link ReentrantReadWriteLock#getWriteHoldCount}相同。
         *
         * @return 当前线程对该锁的持有次数，如果当前线程未持有该锁则返回零
         * @since 1.6
         */
        public int getHoldCount() {
            return sync.getWriteHoldCount();
        }
    }

    // Instrumentation and status

    /**
     * 返回{@code true}如果此锁设置了公平性为真。
     *
     * @return {@code true}如果此锁设置了公平性为真
     */
    public final boolean isFair() {
        return sync instanceof FairSync;
    }

    /**
     * 返回当前拥有写锁的线程，如果没有线程拥有则返回{@code null}。
     * 当这个方法被一个不是锁拥有者的线程调用时，返回值反映了当前锁状态的最佳估计。
     * 例如，即使有线程正在尝试获取锁但尚未成功，拥有者可能会暂时为{@code null}。
     * 这个方法设计用于帮助构建提供更广泛锁监控功能的子类。
     *
     * @return 锁的拥有者，如果没有被拥有则返回 {@code null}
     */
    protected Thread getOwner() {
        return sync.getOwner();
    }

    /**
     * 查询此锁持有的读锁数量。
     * 此方法设计用于监控系统状态，而非用于同步控制。
     * @return 持有的读锁数量
     */
    public int getReadLockCount() {
        return sync.getReadLockCount();
    }

    /**
     * 查询写锁是否被任何线程持有。此方法设计用于监控系统状态，而非用于同步控制。
     *
     * @return {@code true} 如果任何线程持有写锁，否则 {@code false}
     */
    public boolean isWriteLocked() {
        return sync.isWriteLocked();
    }

    /**
     * 查询写锁是否被当前线程持有。
     *
     * @return {@code true} 如果当前线程持有写锁，否则为 {@code false}
     */
    public boolean isWriteLockedByCurrentThread() {
        return sync.isHeldExclusively();
    }

    /**
     * 查询当前线程对这个锁的可重入写持有数量。
     * 写线程对每个未被匹配的解锁操作的锁定操作都有一个持有。
     *
     * @return 当前线程对写锁的持有数量，如果当前线程未持有写锁则返回零
     */
    public int getWriteHoldCount() {
        return sync.getWriteHoldCount();
    }

    /**
     * 查询当前线程对这个锁的可重入读持有数量。
     * 读取线程对每个未被匹配的解锁操作的锁定操作都有一个持有。
     *
     * @return 当前线程对读锁的持有数量，如果当前线程未持有读锁则返回零
     * @since 1.6
     */
    public int getReadHoldCount() {
        return sync.getReadHoldCount();
    }

    /**
     * 返回一个包含可能正在等待获取写锁的线程的集合。
     * 因为在构造此结果时实际的线程集可能会动态变化，
     * 所以返回的集合只是一个最佳估计。返回的集合中的元素没有特定的顺序。
     * 此方法设计用于帮助构建提供更广泛的锁监控功能的子类。
     *
     * @return 线程的集合
     */
    protected Collection<Thread> getQueuedWriterThreads() {
        return sync.getExclusiveQueuedThreads();
    }

    /**
     * 返回一个包含可能正在等待获取读锁的线程的集合。
     * 因为在构造此结果时实际的线程集可能会动态变化，
     * 所以返回的集合只是一个最佳估计。返回的集合中的元素没有特定的顺序。
     * 此方法设计用于帮助构建提供更广泛的锁监控功能的子类。
     *
     * @return 线程的集合
     */
    protected Collection<Thread> getQueuedReaderThreads() {
        return sync.getSharedQueuedThreads();
    }

    /**
     * 查询是否有任何线程正在等待获取读锁或写锁。
     * 注意，由于取消可能随时发生，
     * 返回值为 {@code true} 并不能保证任何其他线程将来一定会获取锁。
     * 此方法主要设计用于监控系统状态。
     *
     * @return {@code true} 如果可能有其他线程正在等待获取锁
     */
    public final boolean hasQueuedThreads() {
        return sync.hasQueuedThreads();
    }

    /**
     * 查询给定线程是否正在等待获取读锁或写锁。
     * 注意，由于取消可能随时发生，返回值为 {@code true}并不保证该线程将来一定会获取锁。
     * 此方法主要设计用于监控系统状态。
     *
     * @param thread 线程
     * @return {@code true} 如果给定线程正在队列中等待此锁
     * @throws NullPointerException 如果线程为null
     */
    public final boolean hasQueuedThread(Thread thread) {
        return sync.isQueued(thread);
    }

    /**
     * 返回一个等待获取读锁或写锁的线程数量的估计值。
     * 该值只是一个估计，因为在此方法遍历内部数据结构时，线程数量可能会动态变化。
     * 此方法设计用于监控系统状态，而非用于同步控制。
     *
     * @return 等待此锁的线程的估计数量
     */
    public final int getQueueLength() {
        return sync.getQueueLength();
    }

    /**
     * 返回一个包含可能正在等待获取读锁或写锁的线程的集合。
     * 因为在构造此结果时实际的线程集可能会动态变化，
     * 所以返回的集合只是一个最佳估计。返回的集合中的元素没有特定的顺序。
     * 此方法设计用于帮助构建提供更广泛的锁监控功能的子类。
     *
     * @return 线程的集合
     */
    protected Collection<Thread> getQueuedThreads() {
        return sync.getQueuedThreads();
    }

    /**
     * 查询是否有任何线程正在等待与写锁相关联的给定条件。
     * 请注意，由于超时和中断可能随时发生，{@code true} 的返回值并不保证未来的 {@code signal} 将唤醒任何线程。
     * 此方法主要设计用于监控系统状态。
     *
     * @param condition 条件
     * @return {@code true} 如果有任何等待的线程
     * @throws IllegalMonitorStateException 如果未持有此锁
     * @throws IllegalArgumentException 如果给定的条件未与此锁关联
     * @throws NullPointerException 如果条件为 null
     */
    public boolean hasWaiters(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.hasWaiters((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回等待与写锁相关联的给定条件的线程数量的估计值。
     * 请注意，由于超时和中断可能随时发生，此估计值仅作为实际等待者数量的上限。
     * 此方法设计用于监控系统状态，而非用于同步控制。
     *
     * @param condition 条件
     * @return 等待线程的估计数量
     * @throws IllegalMonitorStateException 如果未持有此锁
     * @throws IllegalArgumentException 如果给定的条件未与此锁关联
     * @throws NullPointerException 如果条件为 null
     */
    public int getWaitQueueLength(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.getWaitQueueLength((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回一个包含可能正在等待与写锁相关联的给定条件的线程的集合。
     * 因为在构造此结果时实际的线程集可能会动态变化，所以返回的集合只是一个最佳估计。
     * 返回的集合中的元素没有特定的顺序。
     * 此方法设计用于帮助构建提供更广泛的条件监控功能的子类。
     *
     * @param condition 条件
     * @return 线程的集合
     * @throws IllegalMonitorStateException 如果未持有此锁
     * @throws IllegalArgumentException 如果给定的条件未与此锁关联
     * @throws NullPointerException 如果条件为 null
     */
    protected Collection<Thread> getWaitingThreads(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.getWaitingThreads((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回一个识别此锁以及其锁状态的字符串。
     * 状态（在方括号中）包括字符串 {@code "Write locks ="}，后跟可重入持有的写锁数量，以及字符串{@code "Read locks ="} 后跟持有的读锁数量。
     *
     * @return 识别此锁及其锁状态的字符串
     */
    public String toString() {
        int c = sync.getCount();
        int w = Sync.exclusiveCount(c);
        int r = Sync.sharedCount(c);

        return super.toString() +
            "[Write locks = " + w + ", Read locks = " + r + "]";
    }

    /**
     * 返回给定线程的线程id。我们必须直接访问此id
     * 而不是通过Thread.getId()方法，因为getId()
     * 不是final的，且已知它可能被重写，
     * 导致无法保证唯一映射。
     */
    static final long getThreadId(Thread thread) {
        return UNSAFE.getLongVolatile(thread, TID_OFFSET);
    }

    // Unsafe mechanics
    private static final sun.misc.Unsafe UNSAFE;
    private static final long TID_OFFSET;
    static {
        try {
            UNSAFE = sun.misc.Unsafe.getUnsafe();
            Class<?> tk = Thread.class;
            TID_OFFSET = UNSAFE.objectFieldOffset
                (tk.getDeclaredField("tid"));
        } catch (Exception e) {
            throw new Error(e);
        }
    }

}
