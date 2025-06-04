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
import java.util.concurrent.locks.AbstractQueuedSynchronizer;

/**
 * 一个计数信号量。从概念上讲，信号量维护了一组许可证。
 * 每次 {@link #acquire} 在必要时阻塞，直到有许可证可用，然后获取该许可证。
 * 每次 {@link #release} 添加一个许可证，可能会释放一个被阻塞的获取者。
 * 然而，实际上并没有使用真正的许可证对象；{@code Semaphore} 只是维护可用数量的计数并据此行动。
 *
 * <p>信号量通常用于限制可以访问某些（物理或逻辑）资源的线程数量。
 * 例如，这里有一个使用信号量控制对项目池访问的类：
 *  <pre> {@code
 * class Pool {
 *   private static final int MAX_AVAILABLE = 100;
 *   private final Semaphore available = new Semaphore(MAX_AVAILABLE, true);
 *
 *   public Object getItem() throws InterruptedException {
 *     available.acquire();
 *     return getNextAvailableItem();
 *   }
 *
 *   public void putItem(Object x) {
 *     if (markAsUnused(x))
 *       available.release();
 *   }
 *
 *   // 这不是一个特别高效的数据结构；仅用于演示
 *
 *   protected Object[] items = ... 无论什么类型的项目被管理
 *   protected boolean[] used = new boolean[MAX_AVAILABLE];
 *
 *   protected synchronized Object getNextAvailableItem() {
 *     for (int i = 0; i < MAX_AVAILABLE; ++i) {
 *       if (!used[i]) {
 *          used[i] = true;
 *          return items[i];
 *       }
 *     }
 *     return null; // 不会到达这里
 *   }
 *
 *   protected synchronized boolean markAsUnused(Object item) {
 *     for (int i = 0; i < MAX_AVAILABLE; ++i) {
 *       if (item == items[i]) {
 *          if (used[i]) {
 *            used[i] = false;
 *            return true;
 *          } else
 *            return false;
 *       }
 *     }
 *     return false;
 *   }
 * }}</pre>
 *
 * <p>在获取一个项目之前，每个线程必须从信号量获取一个许可证，保证有一个项目可供使用。
 * 当线程使用完该项目后，它被返回到池中，并且一个许可证被返回给信号量，允许另一个线程获取该项目。
 * 注意当调用 {@link #acquire} 时不持有同步锁，因为这会阻止一个项目被返回到池中。
 * 信号量封装了限制访问池所需的同步，与维护池本身一致性所需的任何同步分开。
 *
 * <p>初始化为1的信号量，并且使用方式使其最多只有一个许可证可用，可以作为互斥锁使用。
 * 这通常被称为<em>二元信号量</em>，因为它只有两种状态：一个许可证可用，或零个许可证可用。
 * 当以这种方式使用时，二元信号量具有这样的特性（与许多 {@link java.util.concurrent.locks.Lock}实现不同），
 * 即"锁"可以被除拥有者以外的线程释放（因为信号量没有所有权的概念）。
 * 这在某些特殊情况下可能很有用，比如死锁恢复。
 *
 * <p>此类的构造函数可选择接受一个<em>公平性</em>参数。
 * 当设置为false时，该类不保证线程获取许可证的顺序。
 * 特别是，允许<em>插队</em>，即一个调用 {@link #acquire} 的线程可以在一个已经等待的线程之前被分配许可证 - 从逻辑上讲，新线程将自己放在等待线程队列的头部。
 * 当公平性设置为true时，信号量保证调用任何 {@link #acquire() acquire} 方法的线程按照这些方法的调用处理顺序被选择获得许可证（先进先出；FIFO）。
 * 注意，FIFO排序必然适用于这些方法内的特定内部执行点。
 * 因此，一个线程可能会在另一个线程之前调用 {@code acquire}，但在另一个线程之后到达排序点，并且在方法返回时也是如此。
 * 还要注意，不受时间限制的 {@link #tryAcquire() tryAcquire} 方法不遵守公平性设置，但会获取任何可用的许可证。
 *
 * <p>通常，用于控制资源访问的信号量应初始化为公平的，以确保没有线程会被饿死而无法访问资源。
 * 当将信号量用于其他类型的同步控制时，非公平排序的吞吐量优势通常超过了公平性考虑。
 *
 * <p>此类还提供了方便的方法来一次 {@link #acquire(int) acquire} 和 {@link #release(int) release}多个许可证。
 * 注意，当在未设置公平性为true的情况下使用这些方法时，存在无限期推迟的风险增加。
 *
 * <p>内存一致性影响：线程在调用"释放"方法（如 {@code release()}）之前的操作
 * <a href="package-summary.html#MemoryVisibility"><i>happen-before</i></a>
 * 另一个线程中成功的"获取"方法（如 {@code acquire()}）之后的操作。
 *
 * @since 1.5
 * @author Doug Lea
 */
public class Semaphore implements java.io.Serializable {
    private static final long serialVersionUID = -3222578661600680210L;
    /** 所有机制都通过 AbstractQueuedSynchronizer 子类实现 */
    private final Sync sync;

    /**
     * 信号量的同步实现。
     * 使用AQS状态来表示许可证。
     * 子类化为公平和非公平版本。
     */
    abstract static class Sync extends AbstractQueuedSynchronizer {
        private static final long serialVersionUID = 1192457210091910933L;

        Sync(int permits) {
            setState(permits);
        }

        final int getPermits() {
            return getState();
        }

        final int nonfairTryAcquireShared(int acquires) {
            for (;;) {
                int available = getState();
                int remaining = available - acquires;
                /**
                 * TODO:
                 *  条件分析:
                 *      1.remaining < 0 ，判断许可证是否剩余。
                 *          1.1 如果为true，表示没有足够的许可证可用，将会返回负数值，然后从{@link #acquireSharedInterruptibly}方法中进入{@link #doAcquireSharedInterruptibly}方法进行下一步执行。
                 *          1.2 如果为false，表示有足够的许可证可用。然后执行条件2中的方法compareAndSetState(available, remaining)进一步判断
                 *      2.compareAndSetState(available, remaining)，cas操作改变状态。
                 *          2.1 如果为true，表示许可证获取成功，返回剩余的许可证数量。
                 *          2.2 如果为false，表示许可证获取失败，可能是因为其他线程已经修改了状态，此时重新自旋进行尝试。
                 *
                 */
                if (remaining < 0 ||
                    compareAndSetState(available, remaining))
                    return remaining;
            }
        }

        protected final boolean tryReleaseShared(int releases) {
            for (;;) {
                int current = getState();
                int next = current + releases;
                if (next < current) // overflow
                    throw new Error("Maximum permit count exceeded");
                /**
                 * TODO:
                 *  1.如果CAS改变状态成功，返回true，表示许可证释放成功。
                 *  2.如果CAS改变状态失败，表示许可证释放失败，可能是因为其他线程已经修改了状态，此时重新自旋进行尝试。
                 *    因为释放许可证的线程一定都会返回true，则返回到{@link #releaseShared}方法中时，一定都会执行{@link #doReleaseShared()}方法唤醒后继线程。
                 */
                if (compareAndSetState(current, next))
                    return true;
            }
        }

        final void reducePermits(int reductions) {
            for (;;) {
                int current = getState();
                int next = current - reductions;
                if (next > current) // underflow
                    throw new Error("Permit count underflow");
                if (compareAndSetState(current, next))
                    return;
            }
        }

        final int drainPermits() {
            for (;;) {
                int current = getState();
                if (current == 0 || compareAndSetState(current, 0))
                    return current;
            }
        }
    }

    /**
     * 非公平版本
     */
    static final class NonfairSync extends Sync {
        private static final long serialVersionUID = -2694183684443567898L;

        NonfairSync(int permits) {
            // permits 即 state
            super(permits);
        }

        protected int tryAcquireShared(int acquires) {
            return nonfairTryAcquireShared(acquires);
        }
    }

    /**
     * 公平版本
     */
    static final class FairSync extends Sync {
        private static final long serialVersionUID = 2014338818796000944L;

        FairSync(int permits) {
            super(permits);
        }

        protected int tryAcquireShared(int acquires) {
            for (;;) {
                if (hasQueuedPredecessors())
                    return -1;
                int available = getState();
                int remaining = available - acquires;
                if (remaining < 0 ||
                    compareAndSetState(available, remaining))
                    return remaining;
            }
        }
    }

    /**
     * 创建一个具有给定许可数量和非公平设置的 {@code Semaphore}。
     *
     * @param permits 初始可用的许可数量。
     *                该值可以为负数，此时必须先发生释放操作，然后才能授予任何获取操作。
     */
    public Semaphore(int permits) {
        sync = new NonfairSync(permits);
    }

    /**
     * 创建一个具有给定许可数量和给定公平性设置的 {@code Semaphore}。
     *
     * @param permits 初始可用的许可数量。
     *                该值可能为负数，此时必须先发生释放操作，然后才能授予任何获取操作。
     * @param fair {@code true} 如果此信号量将保证在竞争下按照先进先出顺序授予许可，否则为 {@code false}
     */
    public Semaphore(int permits, boolean fair) {
        sync = fair ? new FairSync(permits) : new NonfairSync(permits);
    }

    /**
     * 从该信号量获取一个许可，阻塞直到有许可可用，
     * 或者线程被{@linkplain Thread#interrupt 中断}。
     *
     * <p>如果有许可可用，则获取一个许可并立即返回，将可用许可的数量减一。
     *
     * <p>如果没有许可可用，则当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下两种情况之一：
     * <ul>
     * <li>某个其他线程为此信号量调用{@link #release}方法，且当前线程是下一个被分配许可的线程；或
     * <li>某个其他线程{@linkplain Thread#interrupt 中断}当前线程。
     * </ul>
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或
     * <li>在等待许可时被{@linkplain Thread#interrupt 中断}，
     * </ul>
     * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
     *
     * @throws InterruptedException 如果当前线程被中断
     */
    public void acquire() throws InterruptedException {
        sync.acquireSharedInterruptibly(1);
    }

    /**
     * 从该信号量获取一个许可，阻塞直到有许可可用。
     *
     * <p>如果有许可可用，则获取一个许可并立即返回，将可用许可的数量减一。
     *
     * <p>如果没有许可可用，则当前线程将被禁用以进行线程调度，并处于休眠状态，直到某个其他线程为此信号量调用
     * {@link #release}方法，且当前线程是下一个被分配许可的线程。
     *
     * <p>如果当前线程在等待许可时被{@linkplain Thread#interrupt 中断}，它将继续等待，
     * 但获得许可的时间可能会与没有发生中断时获得许可的时间相比有所变化。
     * 当线程从此方法返回时，其中断状态将被设置。
     */
    public void acquireUninterruptibly() {
        sync.acquireShared(1);
    }

    /**
     * 从该信号量获取一个许可，但仅当调用时有许可可用。
     *
     * <p>如果有许可可用，则获取一个许可并立即返回，
     * 返回值为 {@code true}，将可用许可的数量减一。
     *
     * <p>如果没有许可可用，则此方法将立即返回值 {@code false}。
     *
     * <p>即使此信号量已被设置为使用公平排序策略，
     * 对 {@code tryAcquire()} 的调用 <em>将会</em>在有许可可用时立即获取许可，
     * 无论其他线程当前是否正在等待。
     * 这种"插队"行为在某些情况下可能很有用，尽管它破坏了公平性。
     * 如果你想遵守公平性设置，请使用
     * {@link #tryAcquire(long, TimeUnit) tryAcquire(0, TimeUnit.SECONDS) }，
     * 它几乎等效（它还能检测中断）。
     *
     * @return {@code true} 如果获取了许可，否则为 {@code false}
     */
    public boolean tryAcquire() {
        return sync.nonfairTryAcquireShared(1) >= 0;
    }

    /**
     * 如果在给定的等待时间内有许可证可用且当前线程未被{@linkplain Thread#interrupt 中断}，则从该信号量获取一个许可证。
     *
     * <p>如果有许可证可用，则获取一个许可证并立即返回，返回值为 {@code true}，将可用许可证的数量减一。
     *
     * <p>如果没有许可证可用，则当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下三种情况之一：
     * <ul>
     * <li>某个其他线程为此信号量调用 {@link #release} 方法，且当前线程是下一个被分配许可证的线程；或
     * <li>某个其他线程 {@linkplain Thread#interrupt 中断}当前线程；或
     * <li>指定的等待时间已过。
     * </ul>
     *
     * <p>如果获取了许可证，则返回值 {@code true}。
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或
     * <li>在等待获取许可证时被 {@linkplain Thread#interrupt 中断}，
     * </ul>
     * 则抛出 {@link InterruptedException}，并清除当前线程的中断状态。
     *
     * <p>如果指定的等待时间已过，则返回值 {@code false}。
     * 如果时间小于或等于零，则该方法根本不会等待。
     *
     * @param timeout 等待许可证的最长时间
     * @param unit {@code timeout} 参数的时间单位
     * @return {@code true} 如果获取了许可证，{@code false}如果在获取许可证之前等待时间已过
     * @throws InterruptedException 如果当前线程被中断
     */
    public boolean tryAcquire(long timeout, TimeUnit unit)
        throws InterruptedException {
        return sync.tryAcquireSharedNanos(1, unit.toNanos(timeout));
    }

    /**
     * 释放一个许可证，将其返回给信号量。
     *
     * <p>释放一个许可证，使可用许可证的数量增加一个。
     * 如果有线程正在尝试获取许可证，那么会选择一个线程并给予刚刚释放的许可证。该线程将被（重新）启用以进行线程调度。
     *
     * <p>线程释放许可证并不要求必须通过调用 {@link #acquire}获取过该许可证。
     * 信号量的正确使用是通过应用程序中的编程约定来确立的。
     */
    public void release() {
        sync.releaseShared(1);
    }

    /**
     * 从该信号量获取给定数量的许可证，阻塞直到所有许可证都可用，
     * 或者线程被{@linkplain Thread#interrupt 中断}。
     *
     * <p>如果许可证可用，则获取给定数量的许可证，并立即返回，将可用许可证的数量减少指定的数量。
     *
     * <p>如果可用许可证不足，则当前线程会被禁用以进行线程调度，并处于休眠状态，直到发生以下两种情况之一：
     * <ul>
     * <li>某个其他线程为此信号量调用{@link #release() release}方法之一，
     * 当前线程是下一个被分配许可证的线程，且可用许可证数量满足此请求；或
     * <li>某个其他线程{@linkplain Thread#interrupt 中断}当前线程。
     * </ul>
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或
     * <li>在等待许可证时被{@linkplain Thread#interrupt 中断}，
     * </ul>
     * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
     * 原本要分配给该线程的许可证将改为分配给其他尝试获取许可证的线程，
     * 就像通过调用{@link #release()}使许可证变得可用一样。
     *
     * @param permits 要获取的许可证数量
     * @throws InterruptedException 如果当前线程被中断
     * @throws IllegalArgumentException 如果{@code permits}为负数
     */
    public void acquire(int permits) throws InterruptedException {
        if (permits < 0) throw new IllegalArgumentException();
        sync.acquireSharedInterruptibly(permits);
    }

    /**
     * 从该信号量获取给定数量的许可证，阻塞直到所有许可证都可用。
     *
     * <p>如果许可证可用，则获取给定数量的许可证，并立即返回，将可用许可证的数量减少指定的数量。
     *
     * <p>如果可用许可证不足，则当前线程会被禁用以进行线程调度，并处于休眠状态，
     * 直到某个其他线程为此信号量调用{@link #release() release}方法之一，
     * 当前线程是下一个被分配许可证的线程，且可用许可证数量满足此请求。
     *
     * <p>如果当前线程在等待许可证时被{@linkplain Thread#interrupt 中断}，
     * 它将继续等待，其在队列中的位置不受影响。当线程确实从此方法返回时，其中断状态将被设置。
     *
     * @param permits 要获取的许可证数量
     * @throws IllegalArgumentException 如果{@code permits}为负数
     */
    public void acquireUninterruptibly(int permits) {
        if (permits < 0) throw new IllegalArgumentException();
        sync.acquireShared(permits);
    }

    /**
     * 从该信号量获取给定数量的许可证，但仅当调用时所有许可证都可用。
     *
     * <p>如果许可证可用，则获取给定数量的许可证并立即返回，返回值为 {@code true}，将可用许可证的数量减少指定的数量。
     *
     * <p>如果可用许可证不足，则此方法将立即返回值 {@code false}，且可用许可证数量不变。
     *
     * <p>即使此信号量已被设置为使用公平排序策略，
     * 对 {@code tryAcquire} 的调用 <em>将会</em>在有许可证可用时立即获取许可证，无论其他线程当前是否正在等待。
     * 这种&quot;插队&quot; 行为在某些情况下可能很有用，尽管它破坏了公平性。
     * 如果你想遵守公平性设置，则使用 {@link #tryAcquire(int, long, TimeUnit)
     * tryAcquire(permits, 0, TimeUnit.SECONDS) }，
     * 它几乎等效（它还能检测中断）。
     *
     * @param permits 要获取的许可证数量
     * @return {@code true} 如果获取了许可证，{@code false} 如果未获取
     * @throws IllegalArgumentException 如果 {@code permits} 为负数
     */
    public boolean tryAcquire(int permits) {
        if (permits < 0) throw new IllegalArgumentException();
        return sync.nonfairTryAcquireShared(permits) >= 0;
    }

    /**
     * 如果在给定的等待时间内所有许可证都变得可用，且当前线程未被{@linkplain Thread#interrupt 中断}，则从该信号量获取给定数量的许可证。
     *
     * <p>如果许可证可用，则获取给定数量的许可证，并立即返回，返回值为 {@code true}，将可用许可证的数量减少指定的数量。
     *
     * <p>如果可用许可证不足，则当前线程会被禁用以进行线程调度，并处于休眠状态，直到发生以下三种情况之一：
     * <ul>
     * <li>某个其他线程为此信号量调用 {@link #release() release}方法之一，
     * 当前线程是下一个被分配许可证的线程，且可用许可证数量满足此请求；或
     * <li>某个其他线程 {@linkplain Thread#interrupt 中断}当前线程；或
     * <li>指定的等待时间已过。
     * </ul>
     *
     * <p>如果获取了许可证，则返回值 {@code true}。
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或
     * <li>在等待获取许可证时被 {@linkplain Thread#interrupt 中断}，
     * </ul>
     * 则抛出 {@link InterruptedException}，并清除当前线程的中断状态。
     * 原本要分配给该线程的许可证将改为分配给其他尝试获取许可证的线程，
     * 就像通过调用 {@link #release()} 使许可证变得可用一样。
     *
     * <p>如果指定的等待时间已过，则返回值 {@code false}。
     * 如果时间小于或等于零，则该方法根本不会等待。
     * 原本要分配给该线程的许可证将改为分配给其他尝试获取许可证的线程，
     * 就像通过调用 {@link #release()} 使许可证变得可用一样。
     *
     * @param permits 要获取的许可证数量
     * @param timeout 等待许可证的最长时间
     * @param unit {@code timeout} 参数的时间单位
     * @return {@code true} 如果获取了所有许可证，{@code false}如果在获取所有许可证之前等待时间已过
     * @throws InterruptedException 如果当前线程被中断
     * @throws IllegalArgumentException 如果 {@code permits} 为负数
     */
    public boolean tryAcquire(int permits, long timeout, TimeUnit unit)
        throws InterruptedException {
        if (permits < 0) throw new IllegalArgumentException();
        return sync.tryAcquireSharedNanos(permits, unit.toNanos(timeout));
    }

    /**
     * 释放给定数量的许可证，将它们返回给信号量。
     *
     * <p>释放给定数量的许可证，使可用许可证的数量增加相应的数量。
     * 如果有线程正在尝试获取许可证，则会选择一个线程，并给予刚刚释放的许可证。
     * 如果可用许可证的数量满足该线程的请求，则该线程会被（重新）启用以进行线程调度；
     * 否则，线程将等待直到有足够的许可证可用。
     * 如果在满足这个线程的请求后仍有许可证可用，那么这些许可证将依次分配给其他尝试获取许可证的线程。
     *
     * <p>线程释放许可证并不要求必须通过调用 {@link Semaphore#acquire acquire}获取过该许可证。
     * 信号量的正确使用是通过应用程序中的编程约定来确立的。
     *
     * @param permits 要释放的许可证数量
     * @throws IllegalArgumentException 如果 {@code permits} 为负数
     */
    public void release(int permits) {
        if (permits < 0) throw new IllegalArgumentException();
        sync.releaseShared(permits);
    }

    /**
     * 返回此信号量当前可用的许可证数量。
     *
     * <p>此方法通常用于调试和测试目的。
     *
     * @return 此信号量中可用的许可证数量
     */
    public int availablePermits() {
        return sync.getPermits();
    }

    /**
     * 获取并返回所有立即可用的许可证。
     *
     * @return 获取的许可证数量
     */
    public int drainPermits() {
        return sync.drainPermits();
    }

    /**
     * 将可用许可证的数量减少指定的减少量。
     * 这个方法对于使用信号量跟踪变得不可用的资源的子类很有用。
     * 这个方法与{@code acquire}的区别在于它不会阻塞等待许可证变得可用。
     *
     * @param reduction 要移除的许可证数量
     * @throws IllegalArgumentException 如果{@code reduction}为负数
     */
    protected void reducePermits(int reduction) {
        if (reduction < 0) throw new IllegalArgumentException();
        sync.reducePermits(reduction);
    }

    /**
     * 如果此信号量的公平性被设置为 true，则返回 {@code true}。
     *
     * @return {@code true} 如果此信号量的公平性被设置为 true
     */
    public boolean isFair() {
        return sync instanceof FairSync;
    }

    /**
     * 查询是否有线程正在等待获取。
     * 注意，由于取消可能随时发生，{@code true}的返回值并不保证任何其他线程将最终获取到。
     * 此方法主要用于监控系统状态。
     *
     * @return {@code true} 如果可能有其他线程正在等待获取锁
     */
    public final boolean hasQueuedThreads() {
        return sync.hasQueuedThreads();
    }

    /**
     * 返回等待获取的线程数量的估计值。
     * 该值只是一个估计，因为在此方法遍历内部数据结构时，线程数量可能会动态变化。
     * 此方法设计用于监控系统状态，而不是用于同步控制。
     *
     * @return 估计的等待此锁的线程数量
     */
    public final int getQueueLength() {
        return sync.getQueueLength();
    }

    /**
     * 返回一个包含可能正在等待获取的线程的集合。
     * 由于在构造此结果时实际线程集可能会动态变化，因此返回的集合只是一个尽力而为的估计。
     * 返回集合中的元素没有特定的顺序。
     * 此方法设计用于便于构建提供更广泛监控功能的子类。
     *
     * @return 线程集合
     */
    protected Collection<Thread> getQueuedThreads() {
        return sync.getQueuedThreads();
    }

    /**
     * 返回标识此信号量及其状态的字符串。
     * 状态（在方括号内）包括字符串 {@code "Permits ="}，后跟许可证的数量。
     *
     * @return 标识此信号量及其状态的字符串
     */
    public String toString() {
        return super.toString() + "[Permits = " + sync.getPermits() + "]";
    }
}
