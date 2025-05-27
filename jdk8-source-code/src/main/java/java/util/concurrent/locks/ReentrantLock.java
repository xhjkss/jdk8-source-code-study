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
 * 一个可重入的互斥{@link Lock}，
 * 具有与使用{@code synchronized}方法和语句访问的隐式监视器锁相同的基本行为和语义，但具有扩展功能。
 *
 * <p>一个{@code ReentrantLock}被最后成功锁定但尚未解锁它的线程<em>拥有</em>。
 * 当锁未被其他线程拥有时，调用{@code lock}的线程将返回并成功获取锁。
 * 如果当前线程已经拥有该锁，该方法将立即返回。
 * 这可以通过方法{@link #isHeldByCurrentThread}和{@link #getHoldCount}来检查。
 *
 * <p>此类的构造函数接受一个可选的<em>公平性</em>参数。当设置为{@code true}时，
 * 在争用情况下，锁倾向于授予访问权给等待时间最长的线程。
 * 否则，此锁不保证任何特定的访问顺序。
 * 使用公平锁的多线程程序可能会显示出较低的整体吞吐量（即，速度较慢；通常慢很多）
 * 相比默认设置，但获取锁的时间方差较小，并且保证不会出现饥饿现象。
 * 然而请注意，锁的公平性并不保证线程调度的公平性。
 * 因此，使用公平锁的多个线程中的一个可能会连续多次获得锁，而其他活动线程没有进展且当前未持有锁。
 * 另外请注意，不计时的{@link #tryLock()}方法不遵守公平性设置。
 * 如果锁可用，它将成功，即使其他线程正在等待。
 *
 * <p>建议的做法是<em>始终</em>立即在{@code lock}调用之后跟随一个{@code try}块，
 * 通常采用如下前置/后置结构：
 *
 *  <pre> {@code
 * class X {
 *   private final ReentrantLock lock = new ReentrantLock();
 *   // ...
 *
 *   public void m() {
 *     lock.lock();  // 阻塞直到条件满足
 *     try {
 *       // ... 方法体
 *     } finally {
 *       lock.unlock()
 *     }
 *   }
 * }}</pre>
 *
 * <p>除了实现{@link Lock}接口外，此类还定义了许多{@code public}和{@code protected}方法用于检查锁的状态。其中一些方法只对检测和监控有用。
 *
 * <p>此类的序列化行为与内置锁相同：
 * 反序列化的锁处于未锁定状态，无论其序列化时的状态如何。
 *
 * <p>此锁支持同一线程最多进行2147483647次递归锁定。
 * 尝试超过此限制将导致锁定方法抛出{@link Error}。
 *
 * @since 1.5
 * @author Doug Lea
 */
public class ReentrantLock implements Lock, java.io.Serializable {
    private static final long serialVersionUID = 7373984872572414699L;
    /** 提供所有实现机制的同步器 */
    private final Sync sync;

    /**
     * 这个锁的同步控制基础。下面分为公平和非公平版本的子类。
     * 使用AQS状态来表示对锁的持有次数。
     */
    abstract static class Sync extends AbstractQueuedSynchronizer {
        private static final long serialVersionUID = -5179523762034025860L;

        /**
         * 执行 {@link Lock#lock}。
         * 子类化的主要原因是为了允许非公平版本的快速路径。
         */
        abstract void lock();

        /**
         * 执行非公平的tryLock。
         * tryAcquire在子类中实现，但是trylock方法都需要非公平的尝试。
         */
        final boolean nonfairTryAcquire(int acquires) {
            final Thread current = Thread.currentThread();
            int c = getState();
            // 如果还没有获得锁
            if (c == 0) {
                // 尝试用 cas 获得, 这里体现了非公平性: 不去检查 AQS 队列
                if (compareAndSetState(0, acquires)) {
                    setExclusiveOwnerThread(current);
                    return true;
                }
            }
            // 如果已经获得了锁, 线程还是当前线程, 表示发生了锁重入
            else if (current == getExclusiveOwnerThread()) {
                int nextc = c + acquires;
                if (nextc < 0) // overflow
                    throw new Error("Maximum lock count exceeded");
                setState(nextc);
                return true;
            }
            // 获取失败, 回到调用处
            return false;
        }

        // 方法返回当前锁是不是没有被线程持有
        protected final boolean tryRelease(int releases) {
            // 减少可重入次数
            int c = getState() - releases;
            // 当前线程不是持有锁的线程，抛出异常
            if (Thread.currentThread() != getExclusiveOwnerThread())
                throw new IllegalMonitorStateException();
            boolean free = false;
            // 如果持有线程全部释放，将当前独占锁所有线程设置为null，并更新state
            if (c == 0) {
                free = true;
                setExclusiveOwnerThread(null);
            }
            setState(c);
            return free;
        }

        protected final boolean isHeldExclusively() {
            // 虽然通常我们必须在读取owner之前先读取state，但检查当前线程是否为owner时不需要这样做
            return getExclusiveOwnerThread() == Thread.currentThread();
        }

        final ConditionObject newCondition() {
            return new ConditionObject();
        }

        // 从外部类中转发的方法

        final Thread getOwner() {
            return getState() == 0 ? null : getExclusiveOwnerThread();
        }

        final int getHoldCount() {
            return isHeldExclusively() ? getState() : 0;
        }

        final boolean isLocked() {
            return getState() != 0;
        }

        /**
         * 从流中重构实例（即，反序列化它）。
         */
        private void readObject(java.io.ObjectInputStream s)
            throws java.io.IOException, ClassNotFoundException {
            s.defaultReadObject();
            setState(0); // 重置为未锁定状态
        }
    }

    /**
     * 非公平锁的同步对象
     */
    static final class NonfairSync extends Sync {
        private static final long serialVersionUID = 7316153563782823691L;

        /**
         * 执行锁定。尝试立即抢占，如果失败则回退到普通的获取方式。
         */
        final void lock() {
            // 首先用 cas 尝试（仅尝试一次）将 state 从 0 改为 1, 如果成功表示获得了独占锁
            if (compareAndSetState(0, 1))
                setExclusiveOwnerThread(Thread.currentThread());
            else
                // 如果尝试失败，进入acquire方法，可能会再次自旋尝试获取锁，如果失败则进入AQS同步队列
                acquire(1);
        }

        // 重写AQS默认暴露的tryAcquire方法
        protected final boolean tryAcquire(int acquires) {
            return nonfairTryAcquire(acquires);
        }
    }

    /**
     * 公平锁的同步对象
     */
    static final class FairSync extends Sync {
        private static final long serialVersionUID = -3000897897090466540L;

        final void lock() {
            acquire(1);
        }

        /**
         * tryAcquire的公平版本。
         * 除非是递归调用、没有等待者或者是第一个等待者，否则不授予访问权。
         */
        protected final boolean tryAcquire(int acquires) {
            final Thread current = Thread.currentThread();
            int c = getState();
            if (c == 0) {
                // TODO:与非公平版本的区别在于这里检查同步队列中是否有等待者，这里调用了hasQueuedPredecessors()方法进行检查
                if (!hasQueuedPredecessors() &&
                    compareAndSetState(0, acquires)) {
                    setExclusiveOwnerThread(current);
                    return true;
                }
            }
            else if (current == getExclusiveOwnerThread()) {
                int nextc = c + acquires;
                if (nextc < 0)
                    throw new Error("Maximum lock count exceeded");
                setState(nextc);
                return true;
            }
            return false;
        }
    }

    /**
     * 创建一个 {@code ReentrantLock} 实例。
     * 这等同于使用 {@code ReentrantLock(false)}。
     */
    public ReentrantLock() {
        sync = new NonfairSync();
    }

    /**
     * 创建一个具有给定公平性策略的 {@code ReentrantLock} 实例。
     *
     * @param fair {@code true} 如果此锁应使用公平排序策略
     */
    public ReentrantLock(boolean fair) {
        sync = fair ? new FairSync() : new NonfairSync();
    }

    /**
     * 获取锁。
     *
     * <p>如果锁未被其他线程持有，则获取锁并立即返回，将锁持有计数设置为一。
     *
     * <p>如果当前线程已经持有锁，则将锁持有计数加一，并立即返回。
     *
     * <p>如果锁被其他线程持有，则当前线程会在线程调度中被禁用，并处于休眠状态，直到锁被获取，此时锁持有计数被设置为一。
     */
    public void lock() {
        sync.lock();
    }

    /**
     * 获取锁，除非当前线程是{@linkplain Thread#interrupt 被中断的}。
     *
     * <p>如果锁未被其他线程持有，则获取锁并立即返回，将锁持有计数设置为一。
     *
     * <p>如果当前线程已经持有锁，则将锁持有计数加一，并立即返回。
     *
     * <p>如果锁被其他线程持有，则当前线程会在线程调度中被禁用，并处于休眠状态，直到发生以下两种情况之一：
     *
     * <ul>
     *
     * <li>锁被当前线程获取；或
     *
     * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程。
     *
     * </ul>
     *
     * <p>如果锁被当前线程获取，则锁持有计数被设置为一。
     *
     * <p>如果当前线程：
     *
     * <ul>
     *
     * <li>在进入此方法时已设置了中断状态；或
     *
     * <li>在获取锁时{@linkplain Thread#interrupt 被中断}，
     *
     * </ul>
     *
     * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
     *
     * <p>在此实现中，由于此方法是显式的中断点，优先响应中断，而非正常或重入式地获取锁。
     *
     * @throws InterruptedException 如果当前线程被中断
     */
    public void lockInterruptibly() throws InterruptedException {
        sync.acquireInterruptibly(1);
    }

    /**
     * 仅当在调用时该锁未被另一线程持有的情况下获取该锁。
     *
     * <p>如果该锁未被另一线程持有，则获取该锁并立即返回值{@code true}，将锁持有计数设置为一。
     * 即使该锁已被设置为使用公平排序策略，对{@code tryLock()}的调用<em>仍将</em>在锁可用时立即获取锁，无论是否有其他线程当前正在等待该锁。
     * 这种"闯入"行为在某些情况下可能很有用，尽管它破坏了公平性。
     * 如果你想遵守此锁的公平性设置，那么使用{@link #tryLock(long, TimeUnit) tryLock(0, TimeUnit.SECONDS)}，它几乎等效（它还能检测中断）。
     *
     * <p>如果当前线程已经持有此锁，则持有计数将加一，并且该方法返回{@code true}。
     *
     * <p>如果该锁被另一个线程持有，则此方法将立即返回值{@code false}。
     *
     * @return {@code true} 如果该锁是空闲的并被当前线程获取，或者该锁已经被当前线程持有；否则{@code false}
     */
    public boolean tryLock() {
        return sync.nonfairTryAcquire(1);
    }

    /**
     * 如果锁未被另一线程持有且当前线程未被{@linkplain Thread#interrupt 中断}，则在给定的等待时间内获取锁。
     *
     * <p>如果锁未被另一线程持有，则获取锁并立即返回值 {@code true}，将锁持有计数设置为一。
     * 如果此锁被设置为使用公平排序策略，则当有其他线程正在等待锁时，即使锁可用也<em>不会</em>被获取。
     * 这与 {@link #tryLock()} 方法形成对比。
     * 如果你想要一个允许在公平锁上"闯入"的带超时的 {@code tryLock}，可以将带超时和不带超时的形式结合起来：
     *
     *  <pre> {@code
     * if (lock.tryLock() ||
     *     lock.tryLock(timeout, unit)) {
     *   ...
     * }}</pre>
     *
     * <p>如果当前线程已经持有此锁，则持有计数加一并返回 {@code true}。
     *
     * <p>如果锁被另一线程持有，则当前线程在线程调度中被禁用并处于休眠状态，直到发生以下三种情况之一：
     *
     * <ul>
     *
     * <li>锁被当前线程获取；或
     *
     * <li>其他线程 {@linkplain Thread#interrupt 中断}当前线程；或
     *
     * <li>指定的等待时间已过
     *
     * </ul>
     *
     * <p>如果获取了锁，则返回值 {@code true}，且锁持有计数被设置为一。
     *
     * <p>如果当前线程：
     *
     * <ul>
     *
     * <li>在进入此方法时已设置了中断状态；或
     *
     * <li>在获取锁时 {@linkplain Thread#interrupt 被中断}，
     *
     * </ul>
     * 则抛出 {@link InterruptedException}，并清除当前线程的中断状态。
     *
     * <p>如果指定的等待时间已过，则返回值 {@code false}。
     * 如果时间小于或等于零，则该方法根本不会等待。
     *
     * <p>在此实现中，由于此方法是显式的中断点，优先响应中断，而非正常或重入式地获取锁，且优先于报告等待时间已过。
     *
     * @param timeout 等待锁的时间
     * @param unit timeout 参数的时间单位
     * @return {@code true} 如果锁是空闲的并被当前线程获取，或者锁已经被当前线程持有；{@code false} 如果在能够获取锁之前等待时间已过
     * @throws InterruptedException 如果当前线程被中断
     * @throws NullPointerException 如果时间单位为空
     */
    public boolean tryLock(long timeout, TimeUnit unit)
            throws InterruptedException {
        return sync.tryAcquireNanos(1, unit.toNanos(timeout));
    }

    /**
     * 尝试释放此锁。
     *
     * <p>如果当前线程是此锁的持有者，则持有计数会递减。如果持有计数现在为零，则锁会被释放。
     * 如果当前线程不是此锁的持有者，则会抛出{@link IllegalMonitorStateException}异常。
     *
     * @throws IllegalMonitorStateException 如果当前线程未持有此锁
     */
    public void unlock() {
        sync.release(1);
    }

    /**
     * 返回用于此 {@link Lock} 实例的 {@link Condition} 实例。
     *
     * <p>返回的 {@link Condition} 实例支持与 {@link Object} 监视器方法
     * ({@link Object#wait() wait}, {@link Object#notify notify}, 和 {@link Object#notifyAll notifyAll})
     * 与内置监视器锁一起使用时相同的用法。
     *
     * <ul>
     *
     * <li>如果在调用任何 {@link Condition} 的 {@linkplain Condition#await() 等待}或 {@linkplain Condition#signal 通知} 方法时，
     * 此锁未被持有，则会抛出{@link IllegalMonitorStateException}。
     *
     * <li>当调用条件的 {@linkplain Condition#await() 等待} 方法时，锁被释放，
     * 而在它们返回之前，锁被重新获取并且锁持有计数被恢复为调用该方法时的值。
     *
     * <li>如果线程在等待时被 {@linkplain Thread#interrupt 中断}，
     * 则等待将终止，抛出 {@link InterruptedException}，并且线程的中断状态将被清除。
     *
     * <li>等待线程按照 FIFO 顺序接收信号通知。
     *
     * <li>线程从等待方法返回时重新获取锁的顺序与线程最初获取锁的顺序相同，
     * 在默认情况下没有指定，但对于<em>公平</em>锁，会优先考虑等待时间最长的线程。
     *
     * </ul>
     *
     * @return Condition 对象
     */
    public Condition newCondition() {
        return sync.newCondition();
    }

    /**
     * 查询当前线程对此锁的持有次数。
     *
     * <p>线程对锁的每次锁定操作（未配对解锁操作）都算作一次持有。
     *
     * <p>持有计数信息通常仅用于测试和调试目的。例如，如果某段代码在已持有锁的情况下不应该被进入，我们可以断言这一事实：
     *
     *  <pre> {@code
     * class X {
     *   ReentrantLock lock = new ReentrantLock();
     *   // ...
     *   public void m() {
     *     assert lock.getHoldCount() == 0;
     *     lock.lock();
     *     try {
     *       // ... 方法体
     *     } finally {
     *       lock.unlock();
     *     }
     *   }
     * }}</pre>
     *
     * @return 当前线程对此锁的持有次数，如果当前线程未持有此锁，则为零
     */
    public int getHoldCount() {
        return sync.getHoldCount();
    }

    /**
     * 查询当前线程是否持有此锁。
     *
     * <p>类似于内置监视器锁的 {@link Thread#holdsLock(Object)} 方法，此方法通常用于调试和测试。
     * 例如，对于一个应该只在持有锁的情况下才能调用的方法，可以断言这一点：
     *
     *  <pre> {@code
     * class X {
     *   ReentrantLock lock = new ReentrantLock();
     *   // ...
     *
     *   public void m() {
     *       assert lock.isHeldByCurrentThread();
     *       // ... 方法体
     *   }
     * }}</pre>
     *
     * <p>它也可以用来确保可重入锁以非重入方式使用，例如：
     *
     *  <pre> {@code
     * class X {
     *   ReentrantLock lock = new ReentrantLock();
     *   // ...
     *
     *   public void m() {
     *       assert !lock.isHeldByCurrentThread();
     *       lock.lock();
     *       try {
     *           // ... 方法体
     *       } finally {
     *           lock.unlock();
     *       }
     *   }
     * }}</pre>
     *
     * @return 如果当前线程持有此锁则返回 {@code true}，否则返回 {@code false}
     */
    public boolean isHeldByCurrentThread() {
        return sync.isHeldExclusively();
    }

    /**
     * 查询此锁是否被任何线程持有。此方法设计用于监控系统状态，而不是用于同步控制。
     *
     * @return 如果任何线程持有此锁则返回 {@code true}，否则返回 {@code false}
     */
    public boolean isLocked() {
        return sync.isLocked();
    }

    /**
     * 如果此锁的公平性设置为 true，则返回 {@code true}。
     *
     * @return 如果此锁的公平性设置为 true，则返回 {@code true}
     */
    public final boolean isFair() {
        return sync instanceof FairSync;
    }

    /**
     * 返回当前拥有此锁的线程，如果没有线程拥有则返回{@code null}。
     * 当此方法由一个不是锁拥有者的线程调用时，返回值反映了当前锁状态的尽力而为近似。
     * 例如，即使有线程正在尝试获取锁但尚未成功，拥有者可能暂时为{@code null}。
     * 此方法设计用于帮助构造提供更广泛的锁监控功能的子类。
     *
     * @return 锁的拥有者，如果没有被拥有则返回 {@code null}
     */
    protected Thread getOwner() {
        return sync.getOwner();
    }

    /**
     * 查询是否有线程正在等待获取此锁。
     * 注意，由于取消操作可能随时发生，返回 {@code true}并不保证任何其他线程将来一定会获取到此锁。
     * 此方法主要设计用于监控系统状态。
     *
     * @return {@code true} 如果可能有其他线程正在等待获取锁
     */
    public final boolean hasQueuedThreads() {
        return sync.hasQueuedThreads();
    }

    /**
     * 查询给定线程是否正在等待获取此锁。
     * 注意，由于取消操作可能随时发生，返回 {@code true}并不保证这个线程将来一定会获取到此锁。
     * 此方法主要设计用于监控系统状态。
     *
     * @param thread 线程
     * @return {@code true} 如果给定线程正在队列中等待此锁
     * @throws NullPointerException 如果线程为空
     */
    public final boolean hasQueuedThread(Thread thread) {
        return sync.isQueued(thread);
    }

    /**
     * 返回等待获取此锁的线程数的估计值。
     * 该值只是一个估计，因为在此方法遍历内部数据结构时线程数可能会动态变化。
     * 此方法设计用于监控系统状态，而不是用于同步控制。
     *
     * @return 等待此锁的线程估计数量
     */
    public final int getQueueLength() {
        return sync.getQueueLength();
    }

    /**
     * 返回一个包含可能正在等待获取此锁的线程的集合。
     * 由于在构造此结果时实际的线程集合可能会动态变化，返回的集合只是一个尽力而为的估计。
     * 返回集合中的元素没有特定的顺序。
     * 此方法设计用于帮助构造提供更广泛的监控功能的子类。
     *
     * @return 线程的集合
     */
    protected Collection<Thread> getQueuedThreads() {
        return sync.getQueuedThreads();
    }

    /**
     * 查询是否有任何线程正在等待与此锁关联的给定条件。
     * 注意，由于超时和中断可能随时发生，返回 {@code true}并不能保证未来的 {@code signal} 调用会唤醒任何线程。
     * 此方法主要设计用于监控系统状态。
     *
     * @param condition 条件对象
     * @return {@code true} 如果有任何等待线程
     * @throws IllegalMonitorStateException 如果当前线程未持有此锁
     * @throws IllegalArgumentException 如果给定的条件与此锁不关联
     * @throws NullPointerException 如果条件为空
     */
    public boolean hasWaiters(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.hasWaiters((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回与此锁关联的给定条件上等待的线程数量的估计值。
     * 注意，由于超时和中断可能随时发生，此估计值仅作为实际等待者数量的上限。
     * 此方法设计用于监控系统状态，而不是用于同步控制。
     *
     * @param condition 条件对象
     * @return 估计的等待线程数
     * @throws IllegalMonitorStateException 如果当前线程未持有此锁
     * @throws IllegalArgumentException 如果给定的条件与此锁不关联
     * @throws NullPointerException 如果条件为空
     */
    public int getWaitQueueLength(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.getWaitQueueLength((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回一个包含那些可能正在等待与此锁关联的给定条件的线程的集合。
     * 由于在构造此结果时实际的线程集合可能会动态变化，返回的集合只是一个尽力而为的估计。
     * 返回集合中的元素没有特定的顺序。此方法设计用于帮助构造提供更广泛的条件监控功能的子类。
     *
     * @param condition 条件对象
     * @return 线程的集合
     * @throws IllegalMonitorStateException 如果当前线程未持有此锁
     * @throws IllegalArgumentException 如果给定的条件与此锁不关联
     * @throws NullPointerException 如果条件为空
     */
    protected Collection<Thread> getWaitingThreads(Condition condition) {
        if (condition == null)
            throw new NullPointerException();
        if (!(condition instanceof AbstractQueuedSynchronizer.ConditionObject))
            throw new IllegalArgumentException("not owner");
        return sync.getWaitingThreads((AbstractQueuedSynchronizer.ConditionObject)condition);
    }

    /**
     * 返回标识此锁以及其锁状态的字符串。
     * 状态信息在方括号中，包括字符串 {@code "Unlocked"}或者字符串 {@code "Locked by"} 后跟持有锁的线程的 {@linkplain Thread#getName 名称}。
     *
     * @return 标识此锁以及其锁状态的字符串
     */
    public String toString() {
        Thread o = sync.getOwner();
        return super.toString() + ((o == null) ?
                                   "[Unlocked]" :
                                   "[Locked by thread " + o.getName() + "]");
    }
}
