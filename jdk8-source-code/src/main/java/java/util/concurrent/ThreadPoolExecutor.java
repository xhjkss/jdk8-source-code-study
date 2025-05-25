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

import java.security.AccessControlContext;
import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.concurrent.locks.AbstractQueuedSynchronizer;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.*;

/**
 * 一个使用可能有几个池化线程之一来执行每个提交任务的{@link ExecutorService}，通常使用{@link Executors}工厂方法来配置。
 *
 * <p>线程池解决两个不同的问题：它们通常在执行大量异步任务时提供更好的性能，
 * 因为减少了每个任务的调用开销，并且它们提供了一种限制和管理资源的方式，
 * 包括执行任务集合时消耗的线程。每个{@code ThreadPoolExecutor}还维护一些基本统计信息，如已完成任务的数量。
 *
 * <p>为了在广泛的上下文中有用，此类提供了许多可调参数和扩展钩子。
 * 然而，程序员被敦促使用更方便的{@link Executors}工厂方法
 * {@link Executors#newCachedThreadPool}（无界线程池，具有自动线程回收）、
 * {@link Executors#newFixedThreadPool}（固定大小线程池）和{@link Executors#newSingleThreadExecutor}（单个后台线程），
 * 它们为最常见的使用场景预配置设置。否则，在手动配置和调整此类时使用以下指南：
 *
 * <dl>
 *
 * <dt>核心和最大池大小</dt>
 *
 * <dd>{@code ThreadPoolExecutor}将根据
 * corePoolSize（见{@link #getCorePoolSize}）和 maximumPoolSize（见{@link #getMaximumPoolSize}）
 * 设置的界限自动调整池大小（见{@link #getPoolSize}）。
 *
 * 当在方法{@link #execute(Runnable)}中提交新任务，
 * 且运行的线程少于corePoolSize时，将创建新线程来处理请求，即使其他工作线程空闲。
 * 如果运行的线程多于corePoolSize但少于maximumPoolSize，只有当队列已满时才会创建新线程。
 * 通过设置corePoolSize和maximumPoolSize相同，你创建了一个固定大小的线程池。
 * 通过将maximumPoolSize设置为实质上无界的值，如{@code Integer.MAX_VALUE}，你允许池适应任意数量的并发任务。
 * 通常，核心和最大池大小仅在构造时设置，但它们也可以使用{@link #setCorePoolSize}和{@link #setMaximumPoolSize}动态更改。</dd>
 *
 * <dt>按需构造</dt>
 *
 * <dd>默认情况下，即使核心线程最初也只在新任务到达时才创建和启动，但这可以使用方法
 * {@link #prestartCoreThread}或{@link #prestartAllCoreThreads}动态覆盖。
 * 如果你构造池时队列非空，可能希望预启动线程。</dd>
 *
 * <dt>创建新线程</dt>
 *
 * <dd>新线程使用{@link ThreadFactory}创建。
 * 如果没有另外指定，将使用{@link Executors#defaultThreadFactory}，
 * 它创建的线程都在同一个{@link ThreadGroup}中，具有相同的{@code NORM_PRIORITY}优先级和非守护程序状态。
 * 通过提供不同的ThreadFactory，你可以改变线程的名称、线程组、优先级、守护程序状态等。
 * 如果{@code ThreadFactory}在被要求创建线程时通过从{@code newThread}返回null而失败，执行器将继续，但可能无法执行任何任务。
 * 线程应该拥有"modifyThread" {@code RuntimePermission}。
 * 如果工作线程或使用池的其他线程不具备此权限，服务可能降级：
 * 配置更改可能不会及时生效，关闭池可能保持在可能终止但未完成的状态。</dd>
 *
 * <dt>保持活动时间</dt>
 *
 * <dd>如果池当前有超过corePoolSize的线程，
 * 如果多余线程已空闲超过keepAliveTime（见{@link #getKeepAliveTime(TimeUnit)}），多余线程将被终止。
 * 这提供了一种在池不被积极使用时减少资源消耗的方法。如果池后来变得更活跃，将构造新线程。
 * 此参数也可以使用方法{@link #setKeepAliveTime(long, TimeUnit)}动态更改。
 * 使用{@code Long.MAX_VALUE} {@link TimeUnit#NANOSECONDS}值可以有效禁止空闲线程在关闭前终止。
 * 默认情况下，保持活动策略仅在有超过corePoolSize的线程时适用。
 * 但方法{@link #allowCoreThreadTimeOut(boolean)}可用于将此超时策略也应用于核心线程，只要keepAliveTime值非零。</dd>
 *
 * <dt>队列</dt>
 *
 * <dd>任何{@link BlockingQueue}都可用于传输和保存提交的任务。此队列的使用与池大小相互作用：
 *
 * <ul>
 *
 * <li>如果运行的线程少于corePoolSize，执行器总是偏好添加新线程，而不是排队。</li>
 *
 * <li>如果运行的线程等于或多于corePoolSize，执行器总是偏好将请求排队，而不是添加新线程。</li>
 *
 * <li>如果请求不能排队，将创建新线程，除非这会超过maximumPoolSize，在这种情况下，任务将被拒绝。</li>
 *
 * </ul>
 *
 * 队列有三种一般策略：
 * <ol>
 *
 * <li><em>直接交接。</em>
 * 工作队列的一个好的默认选择是{@link SynchronousQueue}，它不持有任务，而是将任务直接交给线程。
 * 在这里，如果没有立即可用的线程来运行任务，尝试排队的任务将失败，因此将构造新线程。
 * 此政策避免了在处理可能有内部依赖关系的请求集时出现锁定。
 * 直接交接通常需要无界的maximumPoolSizes以避免拒绝新提交的任务。
 * 反过来，这允许了当命令继续以平均比处理速度更快的速度到达时可能出现无界线程增长。</li>
 *
 * <li><em>无界队列。</em>
 * 使用无界队列（例如，没有预定义容量的{@link LinkedBlockingQueue}）将导致新任务在所有corePoolSize线程都忙时在队列中等待。
 * 因此，不会创建超过corePoolSize的线程。（因此maximumPoolSize的值不产生任何影响。）
 * 当每个任务完全独立于其他任务时，这可能是适当的，因此任务不能影响彼此的执行；例如，在网页服务器中。
 * 虽然这种排队风格在平滑临时请求突发时很有用，但当命令继续以平均比处理速度更快的速度到达时，可能导致无界工作队列增长。</li>
 *
 * <li><em>有界队列。</em>
 * 有界队列（例如，一个{@link ArrayBlockingQueue}）在与有限的maximumPoolSizes一起使用时有助于防止资源耗尽，但可能更难以调整和控制。
 * 队列大小和最大池大小可能相互权衡：
 * 使用大队列和小池可以最小化CPU使用率、操作系统资源和上下文切换开销，但可能导致人为低吞吐量。
 * 如果任务频繁阻塞（例如，如果它们是I/O绑定的），系统可能能够安排比你允许的更多线程的时间。
 * 使用小队列通常需要更大的池大小，这会使CPU更忙，但可能遇到不可接受的调度开销，也会降低吞吐量。</li>
 *
 * </ol>
 *
 * </dd>
 *
 * <dt>拒绝的任务</dt>
 *
 * <dd>在方法{@link #execute(Runnable)}中提交的新任务会在执行器已关闭时被<em>拒绝</em>，
 * 以及当执行器使用有限界限同时用于最大线程数和工作队列容量，且已饱和时。
 * 在任一情况下，{@code execute}方法调用其
 * {@link RejectedExecutionHandler}的
 * {@link RejectedExecutionHandler#rejectedExecution(Runnable, ThreadPoolExecutor)}方法。
 * 提供了四个预定义的处理策略：
 *
 * <ol>
 *
 * <li>在默认的{@link ThreadPoolExecutor.AbortPolicy}中，处理程序在拒绝时抛出运行时{@link RejectedExecutionException}。</li>
 *
 * <li>在{@link ThreadPoolExecutor.CallerRunsPolicy}中，调用{@code execute}的线程本身运行任务。
 * 这提供了一个简单的反馈控制机制，将减慢提交新任务的速度。</li>
 *
 * <li>在{@link ThreadPoolExecutor.DiscardPolicy}中，不能执行的任务简单地被丢弃。</li>
 *
 * <li>在{@link ThreadPoolExecutor.DiscardOldestPolicy}中，
 * 如果执行器未关闭，工作队列头部的任务被丢弃，然后重试执行（可能再次失败，导致重复此过程）。</li>
 *
 * </ol>
 *
 * 可以定义和使用其他类型的{@link RejectedExecutionHandler}类。
 * 这样做需要一些谨慎，特别是当策略设计为仅在特定容量或排队策略下工作时。</dd>
 *
 * <dt>钩子方法</dt>
 *
 * <dd>此类提供了{@code protected}可重写的
 * {@link #beforeExecute(Thread, Runnable)}和
 * {@link #afterExecute(Runnable, Throwable)}方法，
 * 它们在每个任务执行前后被调用。
 * 这些可用于操作执行环境；例如，重新初始化ThreadLocals、收集统计信息或添加日志条目。
 * 此外，方法{@link #terminated}可以被重写以执行一旦执行器完全终止需要完成的任何特殊处理。
 *
 * <p>如果钩子或回调方法抛出异常，内部工作线程可能会失败并突然终止。</dd>
 *
 * <dt>队列维护</dt>
 *
 * <dd>方法{@link #getQueue()}允许访问工作队列用于监视和调试目的。
 * 不强烈建议将此方法用于任何其他目的。
 * 提供了两个方法，{@link #remove(Runnable)}和{@link #purge}，
 * 在大量排队任务被取消时协助存储回收。</dd>
 *
 * <dt>最终化</dt>
 *
 * <dd>在程序中不再引用<em>并且</em>没有剩余线程的池将自动{@code shutdown}。
 * 如果你希望确保未引用的池被回收，即使用户忘记调用{@link #shutdown}，
 * 那么你必须安排未使用的线程最终死亡，通过设置适当的保持活动时间，
 * 使用零核心线程的下限和/或设置{@link #allowCoreThreadTimeOut(boolean)}。</dd>
 *
 * </dl>
 *
 * <p><b>扩展示例</b>。此类的大多数扩展重写一个或多个受保护的钩子方法。
 * 例如，这里是一个添加简单暂停/恢复功能的子类：
 *
 *  <pre> {@code
 * class PausableThreadPoolExecutor extends ThreadPoolExecutor {
 *   private boolean isPaused;
 *   private ReentrantLock pauseLock = new ReentrantLock();
 *   private Condition unpaused = pauseLock.newCondition();
 *
 *   public PausableThreadPoolExecutor(...) { super(...); }
 *
 *   protected void beforeExecute(Thread t, Runnable r) {
 *     super.beforeExecute(t, r);
 *     pauseLock.lock();
 *     try {
 *       while (isPaused) unpaused.await();
 *     } catch (InterruptedException ie) {
 *       t.interrupt();
 *     } finally {
 *       pauseLock.unlock();
 *     }
 *   }
 *
 *   public void pause() {
 *     pauseLock.lock();
 *     try {
 *       isPaused = true;
 *     } finally {
 *       pauseLock.unlock();
 *     }
 *   }
 *
 *   public void resume() {
 *     pauseLock.lock();
 *     try {
 *       isPaused = false;
 *       unpaused.signalAll();
 *     } finally {
 *       pauseLock.unlock();
 *     }
 *   }
 * }}</pre>
 *
 * @since 1.5
 * @author Doug Lea
 */
public class ThreadPoolExecutor extends AbstractExecutorService {
    /**
     * 主要的池控制状态变量ctl是一个原子整数，它包含了两个概念字段
     *   workerCount，表示有效线程数量
     *   runState，表示运行状态，如运行中、关闭中等
     *
     * 为了将它们打包到一个int中，我们将workerCount限制为
     * (2^29)-1（大约5亿）个线程，而不是原本可表示的(2^31)-1（20亿）。
     * 如果将来这成为问题，可以将变量改为AtomicLong，并调整下面的移位/掩码常量。
     * 但在需要之前，使用int会使代码更快更简单。
     *
     * workerCount是已被允许启动且未被允许停止的工作线程数量。
     * 这个值可能与实际存活的线程数量暂时不同，
     * 例如，当ThreadFactory在被要求创建线程时失败，以及当退出线程在终止前仍在执行收尾工作时。
     * 用户可见的池大小被报告为workers集合的当前大小。
     *
     * runState提供主要的生命周期控制，具有以下值：
     *
     *   RUNNING:  接受新任务并处理队列中的任务
     *   SHUTDOWN: 不接受新任务，但处理队列中的任务
     *   STOP:     不接受新任务，不处理队列中的任务，并中断正在进行的任务
     *   TIDYING:  所有任务已终止，workerCount为零，线程转换到TIDYING状态将运行terminated()钩子方法
     *   TERMINATED: terminated()已完成
     *
     * 这些值的数值顺序很重要，以允许有序比较。
     * runState随时间单调增加，但不必经过每个状态。转换如下：
     *
     * RUNNING -> SHUTDOWN
     *    调用shutdown()时，可能在finalize()中隐式调用
     * (RUNNING或SHUTDOWN) -> STOP
     *    调用shutdownNow()时
     * SHUTDOWN -> TIDYING
     *    当队列和池都为空时
     * STOP -> TIDYING
     *    当池为空时
     * TIDYING -> TERMINATED
     *    当terminated()钩子方法完成时
     *
     * 在awaitTermination()中等待的线程将在状态达到TERMINATED时返回。
     *
     * 检测从SHUTDOWN到TIDYING的转换比你想象的要复杂，
     * 因为在SHUTDOWN状态下，队列可能在非空后变为空，反之亦然，
     * 但我们只能在看到队列为空后，并且看到workerCount为0（有时需要重新检查——见下文）时才能终止。
     */
    private final AtomicInteger ctl = new AtomicInteger(ctlOf(RUNNING, 0));
    private static final int COUNT_BITS = Integer.SIZE - 3;
    private static final int CAPACITY   = (1 << COUNT_BITS) - 1;

    // runState is stored in the high-order bits
    private static final int RUNNING    = -1 << COUNT_BITS;
    private static final int SHUTDOWN   =  0 << COUNT_BITS;
    private static final int STOP       =  1 << COUNT_BITS;
    private static final int TIDYING    =  2 << COUNT_BITS;
    private static final int TERMINATED =  3 << COUNT_BITS;

    // Packing and unpacking ctl
    private static int runStateOf(int c)     { return c & ~CAPACITY; }
    private static int workerCountOf(int c)  { return c & CAPACITY; }
    private static int ctlOf(int rs, int wc) { return rs | wc; }

    /*
     * Bit field accessors that don't require unpacking ctl.
     * These depend on the bit layout and on workerCount being never negative.
     */

    private static boolean runStateLessThan(int c, int s) {
        return c < s;
    }

    private static boolean runStateAtLeast(int c, int s) {
        return c >= s;
    }

    private static boolean isRunning(int c) {
        return c < SHUTDOWN;
    }

    /**
     * 尝试使用CAS操作递增ctl的workerCount字段。
     */
    private boolean compareAndIncrementWorkerCount(int expect) {
        return ctl.compareAndSet(expect, expect + 1);
    }

    /**
     * 尝试使用CAS操作递减ctl的workerCount字段。
     */
    private boolean compareAndDecrementWorkerCount(int expect) {
        return ctl.compareAndSet(expect, expect - 1);
    }

    /**
     * 递减ctl的workerCount字段。
     * 这只在线程突然终止时调用（参见processWorkerExit）。
     * 其他的递减操作在getTask方法内执行。
     */
    private void decrementWorkerCount() {
        do {} while (! compareAndDecrementWorkerCount(ctl.get()));
    }

    /**
     * 用于保存任务并将其移交给工作线程的队列。
     * 我们不要求workQueue.poll()返回null就一定意味着workQueue.isEmpty()，
     * 所以只依赖isEmpty来判断队列是否为空（例如，当决定是否从SHUTDOWN转换到TIDYING状态时，我们必须这样做）。
     * 这适应了特殊用途的队列，如DelayQueues，
     * 对于这类队列，poll()可能返回null，即使稍后当延迟到期时可能返回非null值。
     */
    private final BlockingQueue<Runnable> workQueue;

    /**
     * 用于访问 workers 集合和相关簿记的锁。
     * 虽然我们可以使用某种并发集合，但事实证明使用锁通常更可取。
     * 原因之一是它序列化了 interruptIdleWorkers 操作，避免了不必要的中断风暴，特别是在关闭期间。
     * 否则，退出的线程会并发地中断那些尚未被中断的线程。
     * 它还简化了一些相关的统计簿记工作，如 largestPoolSize 等。
     * 我们还在 shutdown 和 shutdownNow 方法中持有 mainLock，
     * 以确保 workers 集合在单独检查中断权限和实际执行中断时是稳定的。
     */
    private final ReentrantLock mainLock = new ReentrantLock();

    /**
     * 包含池中所有工作线程的集合。仅在持有mainLock时访问。
     */
    private final HashSet<Worker> workers = new HashSet<Worker>();

    /**
     * 支持awaitTermination的等待条件
     */
    private final Condition termination = mainLock.newCondition();

    /**
     * 跟踪已达到的最大池大小。仅在持有mainLock时访问。
     */
    private int largestPoolSize;

    /**
     * 已完成任务的计数器。仅在工作线程终止时更新。
     * 只能在持有mainLock的情况下访问。
     */
    private long completedTaskCount;

    /*
     * 所有用户控制参数都被声明为volatile，以便持续的操作都基于最新的值，
     * 但不需要加锁，因为没有内部不变量依赖于它们相对于其他操作同步变化。
     */

    /**
     * 用于创建新线程的工厂。所有线程都使用此工厂创建（通过addWorker方法）。
     * 所有调用者必须做好addWorker失败的准备，这可能反映了系统或用户对线程数量的限制策略。
     * 尽管这不被视为错误，但创建线程失败可能导致新任务被拒绝或现有任务滞留在队列中。
     *
     * 我们更进一步，即使在面对诸如OutOfMemoryError等错误时也保持池的不变性，这类错误可能在尝试创建线程时抛出。
     * 由于在Thread.start中需要分配本地栈，这类错误相当常见，用户会希望执行干净的池关闭来清理资源。
     * 清理代码执行时可能会有足够的内存可用，而不会遇到另一个OutOfMemoryError。
     */
    private volatile ThreadFactory threadFactory;

    /**
     * 当在execute方法中线程池饱和或关闭时调用的处理器。
     */
    private volatile RejectedExecutionHandler handler;

    /**
     * 空闲线程等待工作的超时时间（以纳秒为单位）。
     * 当线程数量超过corePoolSize或者设置了allowCoreThreadTimeOut时，线程会使用这个超时时间。
     * 否则，线程将永远等待新的工作。
     */
    private volatile long keepAliveTime;

    /**
     * 如果为false（默认值），核心线程即使空闲也保持存活状态。
     * 如果为true，核心线程在等待工作时使用keepAliveTime来超时。
     */
    private volatile boolean allowCoreThreadTimeOut;

    /**
     * 核心池大小是要保持活动状态的工作线程的最小数量（并且不允许超时等），
     * 除非设置了allowCoreThreadTimeOut，在这种情况下，最小值为零。
     */
    private volatile int corePoolSize;

    /**
     * 最大池大小。注意，实际最大值在内部受CAPACITY限制。
     */
    private volatile int maximumPoolSize;

    /**
     * 默认的拒绝执行处理器
     */
    private static final RejectedExecutionHandler defaultHandler =
        new AbortPolicy();

    /**
     * shutdown和shutdownNow调用者所需的权限。
     * 我们额外要求（参见checkShutdownAccess）调用者有权限实际中断工作线程集中的线程
     * （由Thread.interrupt控制，它依赖于ThreadGroup.checkAccess，而后者依赖于SecurityManager.checkAccess）。
     * 只有在这些检查通过时才会尝试关闭操作。
     *
     * 所有对Thread.interrupt的实际调用（参见interruptIdleWorkers和interruptWorkers）
     * 都会忽略SecurityExceptions，这意味着尝试中断会静默失败。
     * 在关闭的情况下，除非SecurityManager有不一致的策略，
     * 有时允许访问线程，有时不允许，否则它们不应该失败。
     * 在这种情况下，无法实际中断线程可能会禁用或延迟完全终止。
     * interruptIdleWorkers的其他用途是建议性的，实际中断失败只会延迟对配置更改的响应，因此不会被异常处理。
     */
    private static final RuntimePermission shutdownPerm =
        new RuntimePermission("modifyThread");

    /* The context to be used when executing the finalizer, or null. */
    private final AccessControlContext acc;

    /**
     * Worker 类主要维护运行任务的线程的中断控制状态，以及其他一些小型簿记工作。
     * 这个类机会性地扩展了 AbstractQueuedSynchronizer，以简化获取和释放围绕每个任务执行的锁。
     * 这可以防止那些本意是唤醒等待任务的工作线程的中断，转而中断正在运行的任务。
     * 我们实现了一个简单的非可重入互斥锁，而不使用ReentrantLock，
     * 因为我们不希望工作任务能够在调用池控制方法（如 setCorePoolSize）时重新获取锁。
     * 此外，为了在线程实际开始运行任务之前抑制中断，我们将锁状态初始化为负值，并在启动时（在 runWorker 中）清除它。
     */
    private final class Worker
        extends AbstractQueuedSynchronizer
        implements Runnable
    {
        /**
         * 这个类永远不会被序列化，但我们提供了一个 serialVersionUID 以抑制javac警告。
         */
        private static final long serialVersionUID = 6138294804551838833L;

        /** 这个worker运行的线程。如果工厂创建失败则为null。 */
        final Thread thread;
        /** 要运行的初始任务。可能为null。 */
        Runnable firstTask;
        /** 每个线程的任务计数器 */
        volatile long completedTasks;

        /**
         * 创建具有给定第一个任务和从ThreadFactory获取的线程的Worker。
         * @param firstTask 第一个任务（如果没有则为null）
         */
        Worker(Runnable firstTask) {
            setState(-1); // inhibit interrupts until runWorker
            this.firstTask = firstTask;
            this.thread = getThreadFactory().newThread(this);
        }

        /** Delegates main run loop to outer runWorker  */
        public void run() {
            runWorker(this);
        }

        // Lock methods
        //
        // The value 0 represents the unlocked state.
        // The value 1 represents the locked state.

        protected boolean isHeldExclusively() {
            return getState() != 0;
        }

        protected boolean tryAcquire(int unused) {
            if (compareAndSetState(0, 1)) {
                setExclusiveOwnerThread(Thread.currentThread());
                return true;
            }
            return false;
        }

        protected boolean tryRelease(int unused) {
            setExclusiveOwnerThread(null);
            setState(0);
            return true;
        }

        public void lock()        { acquire(1); }
        public boolean tryLock()  { return tryAcquire(1); }
        public void unlock()      { release(1); }
        public boolean isLocked() { return isHeldExclusively(); }

        void interruptIfStarted() {
            Thread t;
            if (getState() >= 0 && (t = thread) != null && !t.isInterrupted()) {
                try {
                    t.interrupt();
                } catch (SecurityException ignore) {
                }
            }
        }
    }

    /*
     * Methods for setting control state
     */

    /**
     * 将运行状态转换为给定的目标状态，或者如果当前状态已经达到或超过目标状态，则保持不变。
     *
     * @param targetState 期望的状态，可以是SHUTDOWN或STOP
     *                    (但不能是TIDYING或TERMINATED -- 对于这些状态应使用tryTerminate方法)
     */
    private void advanceRunState(int targetState) {
        for (;;) {
            int c = ctl.get();
            if (runStateAtLeast(c, targetState) ||
                ctl.compareAndSet(c, ctlOf(targetState, workerCountOf(c))))
                break;
        }
    }

    /**
     * 如果满足以下任一条件，则转换到TERMINATED状态：(SHUTDOWN状态且池和队列都为空)或(STOP状态且池为空)。
     * 如果符合终止条件但workerCount不为零，则中断一个空闲工作线程以确保关闭信号能够传播。
     * 在任何可能使终止成为可能的操作之后都必须调用此方法 -- 例如在关闭期间减少工作线程数量或从队列中移除任务。
     * 该方法是非私有的，以允许ScheduledThreadPoolExecutor访问。
     */
    final void tryTerminate() {
        for (;;) {
            int c = ctl.get();
            if (isRunning(c) ||
                runStateAtLeast(c, TIDYING) ||
                (runStateOf(c) == SHUTDOWN && ! workQueue.isEmpty()))
                return;
            if (workerCountOf(c) != 0) { // Eligible to terminate
                interruptIdleWorkers(ONLY_ONE);
                return;
            }

            final ReentrantLock mainLock = this.mainLock;
            mainLock.lock();
            try {
                if (ctl.compareAndSet(c, ctlOf(TIDYING, 0))) {
                    try {
                        terminated();
                    } finally {
                        ctl.set(ctlOf(TERMINATED, 0));
                        termination.signalAll();
                    }
                    return;
                }
            } finally {
                mainLock.unlock();
            }
            // else retry on failed CAS
        }
    }

    /*
     * Methods for controlling interrupts to worker threads.
     */

    /**
     * 如果存在安全管理器，则确保调用者有权关闭线程（参见shutdownPerm）。
     * 如果这个检查通过，还要额外确保调用者被允许中断每个工作线程。
     * 即使第一次检查通过，如果SecurityManager特殊对待某些线程，这一点也可能不成立。
     */
    private void checkShutdownAccess() {
        SecurityManager security = System.getSecurityManager();
        if (security != null) {
            security.checkPermission(shutdownPerm);
            final ReentrantLock mainLock = this.mainLock;
            mainLock.lock();
            try {
                for (Worker w : workers)
                    security.checkAccess(w.thread);
            } finally {
                mainLock.unlock();
            }
        }
    }

    /**
     * 中断所有线程，即使是活动线程。忽略SecurityExceptions（在这种情况下，某些线程可能保持未中断状态）。
     */
    private void interruptWorkers() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            for (Worker w : workers)
                w.interruptIfStarted();
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 中断可能正在等待任务的线程（通过未被锁定来表示），使它们可以检查终止或配置更改。
     * 忽略SecurityException（在这种情况下，某些线程可能保持未被中断状态）。
     *
     * @param onlyOne 如果为true，最多中断一个工作线程。
     *                这个方法仅在tryTerminate方法中被调用，此时终止条件已满足但仍有其他工作线程。
     *                在这种情况下，最多中断一个等待的工作线程以传播关闭信号，以防所有线程当前都在等待。
     *                中断任何一个任意线程确保自关闭开始后新到达的工作线程最终也会退出。
     *                为了保证最终终止，只中断一个空闲工作线程就足够了，
     *                但shutdown()方法会中断所有空闲工作线程，使冗余的工作线程立即退出，而不是等待一个滞后的任务完成。
     */
    private void interruptIdleWorkers(boolean onlyOne) {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            for (Worker w : workers) {
                Thread t = w.thread;
                if (!t.isInterrupted() && w.tryLock()) {
                    try {
                        t.interrupt();
                    } catch (SecurityException ignore) {
                    } finally {
                        w.unlock();
                    }
                }
                if (onlyOne)
                    break;
            }
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * interruptIdleWorkers的常用形式，避免需要记住布尔参数的含义。
     */
    private void interruptIdleWorkers() {
        interruptIdleWorkers(false);
    }

    private static final boolean ONLY_ONE = true;

    /*
     * 杂项工具(Misc utilities), 其中大多数也导出到
     * ScheduledThreadPoolExecutor
     */

    /**
     * 为给定的命令调用被拒绝执行处理器。
     * 包级别保护，供ScheduledThreadPoolExecutor使用。
     */
    final void reject(Runnable command) {
        handler.rejectedExecution(command, this);
    }

    /**
     * 在调用shutdown后执行运行状态转换时执行任何进一步的清理工作。
     * 这里是一个空操作，但被ScheduledThreadPoolExecutor用来取消延迟任务。
     */
    void onShutdown() {
    }

    /**
     * ScheduledThreadPoolExecutor需要的状态检查，用于在关闭期间启用运行任务。
     *
     * @param shutdownOK 如果为true，则当状态为SHUTDOWN时应返回true
     */
    final boolean isRunningOrShutdown(boolean shutdownOK) {
        int rs = runStateOf(ctl.get());
        return rs == RUNNING || (rs == SHUTDOWN && shutdownOK);
    }

    /**
     * 将任务队列排空到一个新列表中，通常使用drainTo方法。
     * 但如果队列是DelayQueue或任何其他类型的队列，
     * 对于这些队列来说poll或drainTo可能无法移除某些元素，则会逐个删除它们。
     */
    private List<Runnable> drainQueue() {
        BlockingQueue<Runnable> q = workQueue;
        ArrayList<Runnable> taskList = new ArrayList<Runnable>();
        q.drainTo(taskList);
        if (!q.isEmpty()) {
            for (Runnable r : q.toArray(new Runnable[0])) {
                if (q.remove(r))
                    taskList.add(r);
            }
        }
        return taskList;
    }

    /*
     * 用于创建、运行和清理工作线程的方法
     */

    /**
     * 检查是否可以根据当前池状态和给定边界（核心或最大值）添加新工作线程。
     * 如果可以，则相应调整工作线程计数，并且如果可能，创建并启动一个新工作线程，以firstTask作为其第一个任务。
     * 如果线程池已停止或符合关闭条件，此方法返回false。
     * 如果线程工厂在被要求创建线程时失败，也返回false。
     * 如果线程创建失败，无论是因为线程工厂返回null，
     * 还是由于异常（通常是Thread.start()中的OutOfMemoryError），我们都会干净地回滚。
     *
     * @param firstTask 新线程应首先运行的任务（如果没有则为null）。
     * 创建工作线程时附带初始任务（在execute()方法中）可以在以下情况下绕过队列排队：
     * 当线程数少于corePoolSize时（在这种情况下，我们总是启动一个线程），
     * 或者当队列已满时（在这种情况下，我们必须绕过队列）。
     * 初始空闲线程通常通过prestartCoreThread创建或用于替换其他正在终止的工作线程。
     *
     * @param core 如果为true，则使用corePoolSize作为边界，否则使用maximumPoolSize。
     *             （这里使用布尔指示符而不是值，是为了确保在检查其他池状态后读取新鲜值）。
     * @return 如果成功则返回true
     */
    private boolean addWorker(Runnable firstTask, boolean core) {
        retry:
        for (;;) {
            int c = ctl.get();
            int rs = runStateOf(c);

            // Check if queue empty only if necessary.
            if (rs >= SHUTDOWN &&
                ! (rs == SHUTDOWN &&
                   firstTask == null &&
                   ! workQueue.isEmpty()))
                return false;

            for (;;) {
                int wc = workerCountOf(c);
                if (wc >= CAPACITY ||
                    wc >= (core ? corePoolSize : maximumPoolSize))
                    return false;
                if (compareAndIncrementWorkerCount(c))
                    break retry;
                c = ctl.get();  // Re-read ctl
                if (runStateOf(c) != rs)
                    continue retry;
                // else CAS failed due to workerCount change; retry inner loop
            }
        }

        boolean workerStarted = false;
        boolean workerAdded = false;
        Worker w = null;
        try {
            w = new Worker(firstTask);
            final Thread t = w.thread;
            if (t != null) {
                final ReentrantLock mainLock = this.mainLock;
                mainLock.lock();
                try {
                    // Recheck while holding lock.
                    // Back out on ThreadFactory failure or if
                    // shut down before lock acquired.
                    int rs = runStateOf(ctl.get());

                    if (rs < SHUTDOWN ||
                        (rs == SHUTDOWN && firstTask == null)) {
                        if (t.isAlive()) // precheck that t is startable
                            throw new IllegalThreadStateException();
                        workers.add(w);
                        int s = workers.size();
                        if (s > largestPoolSize)
                            largestPoolSize = s;
                        workerAdded = true;
                    }
                } finally {
                    mainLock.unlock();
                }
                if (workerAdded) {
                    t.start();
                    workerStarted = true;
                }
            }
        } finally {
            if (! workerStarted)
                addWorkerFailed(w);
        }
        return workerStarted;
    }

    /**
     * 回滚工作线程创建。
     * - 如果worker存在，将其从workers集合中移除
     * - 减少工作线程计数
     * - 重新检查终止条件，因为这个worker的存在可能阻止了线程池的终止
     */
    private void addWorkerFailed(Worker w) {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            if (w != null)
                workers.remove(w);
            decrementWorkerCount();
            tryTerminate();
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 对一个垂死的工作线程执行清理和簿记工作。仅从工作线程调用。
     * 除非设置了completedAbruptly，否则假设workerCount已经被调整以考虑退出情况。
     * 该方法从工作线程集合中删除线程，并且可能终止池或替换工作线程，
     * 如果工作线程是因为用户任务异常而退出，或者如果运行的线程少于corePoolSize，或者队列非空但没有工作线程。
     *
     * @param w 工作线程
     * @param completedAbruptly 如果工作线程由于用户异常而死亡则为true
     */
    private void processWorkerExit(Worker w, boolean completedAbruptly) {
        if (completedAbruptly) // If abrupt, then workerCount wasn't adjusted
            decrementWorkerCount();

        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            completedTaskCount += w.completedTasks;
            workers.remove(w);
        } finally {
            mainLock.unlock();
        }

        tryTerminate();

        int c = ctl.get();
        if (runStateLessThan(c, STOP)) {
            if (!completedAbruptly) {
                int min = allowCoreThreadTimeOut ? 0 : corePoolSize;
                if (min == 0 && ! workQueue.isEmpty())
                    min = 1;
                if (workerCountOf(c) >= min)
                    return; // replacement not needed
            }
            addWorker(null, false);
        }
    }

    /**
     * 根据当前配置设置执行阻塞或定时等待任务，如果这个工作线程
     * 必须因为以下任一原因退出，则返回null：
     * 1. 工作线程数超过了maximumPoolSize（由于调用了setMaximumPoolSize）。
     * 2. 线程池已停止。
     * 3. 线程池已关闭且队列为空。
     * 4. 此工作线程等待任务超时，并且超时的工作线程需要终止
     *    （即，{@code allowCoreThreadTimeOut || workerCount > corePoolSize}）
     *    在定时等待前后都是如此，并且如果队列非空，此工作线程不是池中的最后一个线程。
     *
     * @return 任务，或者如果工作线程必须退出则为null，在这种情况下workerCount会递减
     */
    private Runnable getTask() {
        boolean timedOut = false; // Did the last poll() time out?

        for (;;) {
            int c = ctl.get();
            int rs = runStateOf(c);

            // Check if queue empty only if necessary.
            if (rs >= SHUTDOWN && (rs >= STOP || workQueue.isEmpty())) {
                decrementWorkerCount();
                return null;
            }

            int wc = workerCountOf(c);

            // Are workers subject to culling?
            boolean timed = allowCoreThreadTimeOut || wc > corePoolSize;

            if ((wc > maximumPoolSize || (timed && timedOut))
                && (wc > 1 || workQueue.isEmpty())) {
                if (compareAndDecrementWorkerCount(c))
                    return null;
                continue;
            }

            try {
                Runnable r = timed ?
                    workQueue.poll(keepAliveTime, TimeUnit.NANOSECONDS) :
                    workQueue.take();
                if (r != null)
                    return r;
                timedOut = true;
            } catch (InterruptedException retry) {
                timedOut = false;
            }
        }
    }

    /**
     * 工作线程主循环。重复从队列获取任务并执行它们，同时处理多个问题：
     *
     * 1. 我们可能以一个初始任务开始，在这种情况下我们不需要获取第一个任务。
     * 否则，只要线程池在运行，我们就从getTask获取任务。
     * 如果返回null，则工作线程由于池状态或配置参数的变化而退出。
     * 其他退出是由于外部代码的异常抛出，此时completedAbruptly为true，
     * 这通常导致processWorkerExit方法替换这个线程。
     *
     * 2. 在运行任何任务之前，先获取锁以防止任务执行期间其他线程池中断，
     * 然后我们确保除非线程池正在停止，否则该线程的中断标志没有被设置。
     *
     * 3. 每个任务运行前都会调用beforeExecute，它可能抛出异常，
     * 这种情况下我们会导致线程死亡（以completedAbruptly为true结束循环）而不处理任务。
     *
     * 4. 假设beforeExecute正常完成，我们运行任务，收集任何抛出的异常以发送给afterExecute。
     * 我们分别处理RuntimeException、Error（规范保证我们能捕获这两种异常）和任意Throwables。
     * 因为我们不能在Runnable.run内重新抛出Throwables，
     * 所以我们在传出时将它们包装在Error中（传给线程的UncaughtExceptionHandler）。
     * 任何抛出的异常也会保守地导致线程死亡。
     *
     * 5. 在task.run完成后，我们调用afterExecute，它也可能抛出异常，这也会导致线程死亡。
     * 根据JLS第14.20节，即使task.run抛出异常，这个异常也将是有效的。
     *
     * 异常机制的最终效果是afterExecute和线程的UncaughtExceptionHandler拥有我们能提供的关于用户代码遇到的问题的最准确信息。
     *
     * @param w 工作线程
     */
    final void runWorker(Worker w) {
        Thread wt = Thread.currentThread();
        Runnable task = w.firstTask;
        w.firstTask = null;
        w.unlock(); // allow interrupts
        boolean completedAbruptly = true;
        try {
            while (task != null || (task = getTask()) != null) {
                w.lock();
                // If pool is stopping, ensure thread is interrupted;
                // if not, ensure thread is not interrupted.  This
                // requires a recheck in second case to deal with
                // shutdownNow race while clearing interrupt
                if ((runStateAtLeast(ctl.get(), STOP) ||
                     (Thread.interrupted() &&
                      runStateAtLeast(ctl.get(), STOP))) &&
                    !wt.isInterrupted())
                    wt.interrupt();
                try {
                    beforeExecute(wt, task);
                    Throwable thrown = null;
                    try {
                        task.run();
                    } catch (RuntimeException x) {
                        thrown = x; throw x;
                    } catch (Error x) {
                        thrown = x; throw x;
                    } catch (Throwable x) {
                        thrown = x; throw new Error(x);
                    } finally {
                        afterExecute(task, thrown);
                    }
                } finally {
                    task = null;
                    w.completedTasks++;
                    w.unlock();
                }
            }
            completedAbruptly = false;
        } finally {
            processWorkerExit(w, completedAbruptly);
        }
    }

    // Public constructors and methods

    /**
     * 使用给定的初始参数和默认的线程工厂及拒绝执行处理器创建一个新的{@code ThreadPoolExecutor}。
     * 使用{@link Executors}工厂方法而不是这个通用构造函数可能更方便。
     *
     * @param corePoolSize 即使它们处于空闲状态，池中要保留的线程数，除非设置了{@code allowCoreThreadTimeOut}
     * @param maximumPoolSize 池中允许的最大线程数
     * @param keepAliveTime 当线程数大于核心线程数时，这是多余的空闲线程在终止前等待新任务的最长时间
     * @param unit {@code keepAliveTime}参数的时间单位
     * @param workQueue 在任务执行前用于保存任务的队列。
     *                  此队列将仅保存由{@code execute}方法提交的{@code Runnable}任务。
     * @throws IllegalArgumentException 如果出现以下情况之一：<br>
     *                                  {@code corePoolSize < 0}<br>
     *                                  {@code keepAliveTime < 0}<br>
     *                                  {@code maximumPoolSize <= 0}<br>
     *                                  {@code maximumPoolSize < corePoolSize}
     * @throws NullPointerException 如果{@code workQueue}为null
     */
    public ThreadPoolExecutor(int corePoolSize,
                              int maximumPoolSize,
                              long keepAliveTime,
                              TimeUnit unit,
                              BlockingQueue<Runnable> workQueue) {
        this(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue,
             Executors.defaultThreadFactory(), defaultHandler);
    }

    /**
     * 使用给定的初始参数和默认的拒绝执行处理器创建一个新的{@code ThreadPoolExecutor}。
     *
     * @param corePoolSize 即使它们处于空闲状态，池中要保留的线程数，除非设置了{@code allowCoreThreadTimeOut}
     * @param maximumPoolSize 池中允许的最大线程数
     * @param keepAliveTime 当线程数大于核心线程数时，这是多余的空闲线程在终止前等待新任务的最长时间
     * @param unit {@code keepAliveTime}参数的时间单位
     * @param workQueue 在任务执行前用于保存任务的队列。
     *                  此队列将仅保存由{@code execute}方法提交的{@code Runnable}任务。
     * @param threadFactory 当执行器创建新线程时使用的工厂
     * @throws IllegalArgumentException 如果出现以下情况之一：<br>
     *                                  {@code corePoolSize < 0}<br>
     *                                  {@code keepAliveTime < 0}<br>
     *                                  {@code maximumPoolSize <= 0}<br>
     *                                  {@code maximumPoolSize < corePoolSize}
     * @throws NullPointerException 如果{@code workQueue}或{@code threadFactory}为null
     */
    public ThreadPoolExecutor(int corePoolSize,
                              int maximumPoolSize,
                              long keepAliveTime,
                              TimeUnit unit,
                              BlockingQueue<Runnable> workQueue,
                              ThreadFactory threadFactory) {
        this(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue,
             threadFactory, defaultHandler);
    }

    /**
     * 使用给定的初始参数和默认线程工厂创建一个新的{@code ThreadPoolExecutor}。
     *
     * @param corePoolSize 即使它们处于空闲状态，池中要保留的线程数，除非设置了{@code allowCoreThreadTimeOut}
     * @param maximumPoolSize 池中允许的最大线程数
     * @param keepAliveTime 当线程数大于核心线程数时，这是多余的空闲线程在终止前等待新任务的最长时间
     * @param unit {@code keepAliveTime}参数的时间单位
     * @param workQueue 在任务执行前用于保存任务的队列。
     *                  此队列将仅保存由{@code execute}方法提交的{@code Runnable}任务。
     * @param handler 当由于达到线程边界和队列容量而阻塞执行时使用的处理器
     * @throws IllegalArgumentException 如果出现以下情况之一：<br>
     *                                  {@code corePoolSize < 0}<br>
     *                                  {@code keepAliveTime < 0}<br>
     *                                  {@code maximumPoolSize <= 0}<br>
     *                                  {@code maximumPoolSize < corePoolSize}
     * @throws NullPointerException 如果{@code workQueue}或{@code handler}为null
     */
    public ThreadPoolExecutor(int corePoolSize,
                              int maximumPoolSize,
                              long keepAliveTime,
                              TimeUnit unit,
                              BlockingQueue<Runnable> workQueue,
                              RejectedExecutionHandler handler) {
        this(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue,
             Executors.defaultThreadFactory(), handler);
    }

    /**
     * 使用给定的初始参数创建一个新的{@code ThreadPoolExecutor}。
     *
     * @param corePoolSize 即使它们处于空闲状态，池中要保留的线程数，除非设置了{@code allowCoreThreadTimeOut}
     * @param maximumPoolSize 池中允许的最大线程数
     * @param keepAliveTime 当线程数大于核心线程数时，这是多余的空闲线程在终止前等待新任务的最长时间
     * @param unit {@code keepAliveTime}参数的时间单位
     * @param workQueue 在任务执行前用于保存任务的队列。
     *                  此队列将仅保存由{@code execute}方法提交的{@code Runnable}任务。
     * @param threadFactory 当执行器创建新线程时使用的工厂
     * @param handler 当由于达到线程边界和队列容量而阻塞执行时使用的处理器
     * @throws IllegalArgumentException 如果出现以下情况之一：<br>
     *                                  {@code corePoolSize < 0}<br>
     *                                  {@code keepAliveTime < 0}<br>
     *                                  {@code maximumPoolSize <= 0}<br>
     *                                  {@code maximumPoolSize < corePoolSize}
     * @throws NullPointerException 如果{@code workQueue}或{@code threadFactory}或{@code handler}为null
     */
    public ThreadPoolExecutor(int corePoolSize,
                              int maximumPoolSize,
                              long keepAliveTime,
                              TimeUnit unit,
                              BlockingQueue<Runnable> workQueue,
                              ThreadFactory threadFactory,
                              RejectedExecutionHandler handler) {
        if (corePoolSize < 0 ||
            maximumPoolSize <= 0 ||
            maximumPoolSize < corePoolSize ||
            keepAliveTime < 0)
            throw new IllegalArgumentException();
        if (workQueue == null || threadFactory == null || handler == null)
            throw new NullPointerException();
        this.acc = System.getSecurityManager() == null ?
                null :
                AccessController.getContext();
        this.corePoolSize = corePoolSize;
        this.maximumPoolSize = maximumPoolSize;
        this.workQueue = workQueue;
        this.keepAliveTime = unit.toNanos(keepAliveTime);
        this.threadFactory = threadFactory;
        this.handler = handler;
    }

    /**
     * 在未来的某个时刻执行给定的任务。
     * 任务可能在新线程中执行，也可能在现有的池化线程中执行。
     *
     * 如果任务无法被提交执行，无论是因为此执行器已被关闭或因为其容量已达到上限，
     * 该任务将由当前的{@code RejectedExecutionHandler}处理。
     *
     * @param command 要执行的任务
     * @throws RejectedExecutionException 根据{@code RejectedExecutionHandler}的决定，如果任务无法被接受执行
     * @throws NullPointerException 如果{@code command}为null
     */
    public void execute(Runnable command) {
        if (command == null)
            throw new NullPointerException();
        /*
         * 按3个步骤执行：
         *
         * 1. 如果运行的线程少于corePoolSize，尝试以给定命令作为其第一个任务启动一个新线程。
         *    对addWorker的调用会原子性地检查runState和workerCount，
         *    从而通过返回false来防止在不应该添加线程时发出的错误警报。
         *
         * 2. 如果任务能成功入队，我们仍需要再次检查是否应该添加一个线程（因为上次检查后可能有线程死亡）或者自从进入此方法后线程池是否关闭。
         *    所以我们重新检查状态，如有必要，在停止时回滚入队操作，或者如果没有线程，则启动一个新线程。
         *
         * 3. 如果我们无法将任务入队，则尝试添加一个新线程。
         *    如果这失败了，我们知道线程池要么已关闭要么已饱和，因此拒绝该任务。
         */
        int c = ctl.get();
        if (workerCountOf(c) < corePoolSize) {
            if (addWorker(command, true))
                return;
            c = ctl.get();
        }
        if (isRunning(c) && workQueue.offer(command)) {
            int recheck = ctl.get();
            if (! isRunning(recheck) && remove(command))
                reject(command);
            else if (workerCountOf(recheck) == 0)
                addWorker(null, false);
        }
        else if (!addWorker(command, false))
            reject(command);
    }

    /**
     * 启动有序关闭过程，在此过程中，将执行已提交的任务，但不会接受新任务。
     * 如果线程池已经关闭，则调用此方法不会产生额外的效果。
     *
     * <p>此方法不会等待先前提交的任务完成执行。使用 {@link #awaitTermination awaitTermination}
     * 来实现等待功能。
     *
     * @throws SecurityException {@inheritDoc}
     */
    public void shutdown() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            checkShutdownAccess();
            // 修改线程池状态
            advanceRunState(SHUTDOWN);
            // 仅会打断空闲线程
            interruptIdleWorkers();
            onShutdown(); // hook for ScheduledThreadPoolExecutor
        } finally {
            mainLock.unlock();
        }
        // 尝试终结(没有运行的线程可以立刻终结，如果还有运行的线程也不会等)
        tryTerminate();
    }

    /**
     * 尝试停止所有正在执行的任务，终止等待任务的处理，并返回那些尚未执行的任务列表。
     * 这些任务会在该方法返回时从任务队列中移除（drain）。
     *
     * <p>此方法不会等待正在执行的任务终止。要实现等待功能，请使用 {@link #awaitTermination awaitTermination}。
     *
     * <p>除了尽最大努力停止正在处理的任务外，没有其他保证。
     * 该实现通过 {@link Thread#interrupt} 取消任务，因此任何未响应中断的任务可能永远无法终止。
     *
     * @throws SecurityException {@inheritDoc}
     */
    public List<Runnable> shutdownNow() {
        List<Runnable> tasks;
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            checkShutdownAccess();
            // 修改线程池状态
            advanceRunState(STOP);
            // 打断所有线程
            interruptWorkers();
            // 获取队列中剩余任务
            tasks = drainQueue();
        } finally {
            mainLock.unlock();
        }
        // 尝试终结
        tryTerminate();
        return tasks;
    }

    public boolean isShutdown() {
        return ! isRunning(ctl.get());
    }

    /**
     * 如果此执行器在调用{@link #shutdown}或{@link #shutdownNow}后正在终止过程中，但尚未完全终止，则返回true。
     * 此方法可能对调试有用。如果在关闭后经过足够长的时间仍返回{@code true}，可能表明提交的任务已忽略或抑制了中断，导致此执行器无法正常终止。
     *
     * @return 如果正在终止但尚未终止则返回{@code true}
     */
    public boolean isTerminating() {
        int c = ctl.get();
        return ! isRunning(c) && runStateLessThan(c, TERMINATED);
    }

    public boolean isTerminated() {
        return runStateAtLeast(ctl.get(), TERMINATED);
    }

    public boolean awaitTermination(long timeout, TimeUnit unit)
        throws InterruptedException {
        long nanos = unit.toNanos(timeout);
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            for (;;) {
                if (runStateAtLeast(ctl.get(), TERMINATED))
                    return true;
                if (nanos <= 0)
                    return false;
                nanos = termination.awaitNanos(nanos);
            }
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 当此执行器不再被引用且没有线程时调用{@code shutdown}。
     */
    protected void finalize() {
        SecurityManager sm = System.getSecurityManager();
        if (sm == null || acc == null) {
            shutdown();
        } else {
            PrivilegedAction<Void> pa = () -> { shutdown(); return null; };
            AccessController.doPrivileged(pa, acc);
        }
    }

    /**
     * 设置用于创建新线程的线程工厂。
     *
     * @param threadFactory 新的线程工厂
     * @throws NullPointerException 如果threadFactory为null
     * @see #getThreadFactory
     */
    public void setThreadFactory(ThreadFactory threadFactory) {
        if (threadFactory == null)
            throw new NullPointerException();
        this.threadFactory = threadFactory;
    }

    /**
     * 返回用于创建新线程的线程工厂。
     *
     * @return 当前线程工厂
     * @see #setThreadFactory(ThreadFactory)
     */
    public ThreadFactory getThreadFactory() {
        return threadFactory;
    }

    /**
     * 设置一个新的无法执行任务的处理器。
     *
     * @param handler 新的处理器
     * @throws NullPointerException 如果handler为null
     * @see #getRejectedExecutionHandler
     */
    public void setRejectedExecutionHandler(RejectedExecutionHandler handler) {
        if (handler == null)
            throw new NullPointerException();
        this.handler = handler;
    }

    /**
     * 返回当前用于无法执行任务的处理器。
     *
     * @return 当前处理器
     * @see #setRejectedExecutionHandler(RejectedExecutionHandler)
     */
    public RejectedExecutionHandler getRejectedExecutionHandler() {
        return handler;
    }

    /**
     * 设置核心线程数。这将覆盖构造函数中设置的任何值。
     * 如果新值小于当前值，多余的现有线程将在下次空闲时被终止。
     * 如果新值更大，则在需要时将启动新的线程来执行任何排队的任务。
     *
     * @param corePoolSize 新的核心大小
     * @throws IllegalArgumentException 如果{@code corePoolSize < 0}
     * @see #getCorePoolSize
     */
    public void setCorePoolSize(int corePoolSize) {
        if (corePoolSize < 0)
            throw new IllegalArgumentException();
        int delta = corePoolSize - this.corePoolSize;
        this.corePoolSize = corePoolSize;
        if (workerCountOf(ctl.get()) > corePoolSize)
            interruptIdleWorkers();
        else if (delta > 0) {
            // We don't really know how many new threads are "needed".
            // As a heuristic, prestart enough new workers (up to new
            // core size) to handle the current number of tasks in
            // queue, but stop if queue becomes empty while doing so.
            int k = Math.min(delta, workQueue.size());
            while (k-- > 0 && addWorker(null, true)) {
                if (workQueue.isEmpty())
                    break;
            }
        }
    }

    /**
     * 返回核心线程数。
     *
     * @return 核心线程数
     * @see #setCorePoolSize
     */
    public int getCorePoolSize() {
        return corePoolSize;
    }

    /**
     * 启动一个核心线程，使其空闲地等待工作。
     * 这会覆盖仅在执行新任务时才启动核心线程的默认策略。
     * 如果所有核心线程已经启动，此方法将返回{@code false}。
     *
     * @return 如果线程被启动则返回{@code true}
     */
    public boolean prestartCoreThread() {
        return workerCountOf(ctl.get()) < corePoolSize &&
            addWorker(null, true);
    }

    /**
     * 与prestartCoreThread相同，但会确保即使corePoolSize为0也至少启动一个线程。
     */
    void ensurePrestart() {
        int wc = workerCountOf(ctl.get());
        if (wc < corePoolSize)
            addWorker(null, true);
        else if (wc == 0)
            addWorker(null, false);
    }

    /**
     * 启动所有核心线程，使它们空闲地等待工作。
     * 这会覆盖仅在执行新任务时才启动核心线程的默认策略。
     *
     * @return 已启动的线程数
     */
    public int prestartAllCoreThreads() {
        int n = 0;
        while (addWorker(null, true))
            ++n;
        return n;
    }

    /**
     * 如果此池允许核心线程在keepAlive时间内没有任务到达时超时并终止，并在需要时在新任务到达时被替换，则返回true。
     * 当为true时，适用于非核心线程的相同保持活动策略也适用于核心线程。
     * 当为false（默认值）时，由于缺少传入任务，核心线程永远不会被终止。
     *
     * @return 如果允许核心线程超时，则为{@code true}，否则为{@code false}
     *
     * @since 1.6
     */
    public boolean allowsCoreThreadTimeOut() {
        return allowCoreThreadTimeOut;
    }

    /**
     * 设置管理核心线程是否可能在保持活动时间内没有任务到达时超时并终止的策略，在需要时当新任务到达时会被替换。
     * 当为false时，由于缺少传入任务，核心线程永远不会被终止。
     * 当为true时，适用于非核心线程的相同保持活动策略也适用于核心线程。
     * 为避免持续的线程替换，在设置为{@code true}时，保持活动时间必须大于零。
     * 通常应在池被积极使用之前调用此方法。
     *
     * @param value 如果应该超时，则为{@code true}，否则为{@code false}
     * @throws IllegalArgumentException 如果value为{@code true}且当前的保持活动时间不大于零
     *
     * @since 1.6
     */
    public void allowCoreThreadTimeOut(boolean value) {
        if (value && keepAliveTime <= 0)
            throw new IllegalArgumentException("Core threads must have nonzero keep alive times");
        if (value != allowCoreThreadTimeOut) {
            allowCoreThreadTimeOut = value;
            if (value)
                interruptIdleWorkers();
        }
    }

    /**
     * 设置允许的最大线程数。这将覆盖构造函数中设置的任何值。
     * 如果新值小于当前值，多余的现有线程将在下次空闲时被终止。
     *
     * @param maximumPoolSize 新的最大值
     * @throws IllegalArgumentException 如果新的最大值小于或等于零，或小于{@linkplain #getCorePoolSize 核心池大小}
     * @see #getMaximumPoolSize
     */
    public void setMaximumPoolSize(int maximumPoolSize) {
        if (maximumPoolSize <= 0 || maximumPoolSize < corePoolSize)
            throw new IllegalArgumentException();
        this.maximumPoolSize = maximumPoolSize;
        if (workerCountOf(ctl.get()) > maximumPoolSize)
            interruptIdleWorkers();
    }

    /**
     * 返回允许的最大线程数。
     *
     * @return 允许的最大线程数
     * @see #setMaximumPoolSize
     */
    public int getMaximumPoolSize() {
        return maximumPoolSize;
    }

    /**
     * 设置线程在被终止之前可以保持空闲状态的时间限制。
     * 如果当前池中的线程数超过核心线程数，那么这些超出的线程在等待这段时间而没有处理任务后将被终止。
     * 这将覆盖构造函数中设置的任何值。
     *
     * @param time 要等待的时间。时间值为零将导致超出的线程在执行任务后立即终止。
     * @param unit {@code time} 参数的时间单位
     * @throws IllegalArgumentException 如果 {@code time} 小于零，或者如果 {@code time} 为零且 {@code allowsCoreThreadTimeOut}
     * @see #getKeepAliveTime(TimeUnit)
     */
    public void setKeepAliveTime(long time, TimeUnit unit) {
        if (time < 0)
            throw new IllegalArgumentException();
        if (time == 0 && allowsCoreThreadTimeOut())
            throw new IllegalArgumentException("Core threads must have nonzero keep alive times");
        long keepAliveTime = unit.toNanos(time);
        long delta = keepAliveTime - this.keepAliveTime;
        this.keepAliveTime = keepAliveTime;
        if (delta < 0)
            interruptIdleWorkers();
    }

    /**
     * 返回线程保持活动时间，即超出核心池大小的线程在被终止之前可以保持空闲状态的时间。
     *
     * @param unit 结果的所需时间单位
     * @return 时间限制
     * @see #setKeepAliveTime(long, TimeUnit)
     */
    public long getKeepAliveTime(TimeUnit unit) {
        return unit.convert(keepAliveTime, TimeUnit.NANOSECONDS);
    }

    /* User-level queue utilities */

    /**
     * 返回此执行器使用的任务队列。对任务队列的访问主要用于调试和监控。
     * 此队列可能正在被积极使用。获取任务队列不会阻止队列中的任务执行。
     *
     * @return 任务队列
     */
    public BlockingQueue<Runnable> getQueue() {
        return workQueue;
    }

    /**
     * 如果指定任务存在于执行器的内部队列中，则将其移除，这样如果该任务尚未开始执行，则不会运行。
     *
     * <p>此方法可作为取消方案的一部分使用。对
     * 于那些在被放入内部队列之前已转换为其他形式的任务，此方法可能无法移除。
     * 例如，使用{@code submit}提交的任务可能已被转换为维护{@code Future}状态的形式。
     * 然而，在这种情况下，可以使用{@link #purge}方法来移除那些已被取消的Future。
     *
     * @param task 要移除的任务
     * @return 如果任务被移除则返回{@code true}
     */
    public boolean remove(Runnable task) {
        boolean removed = workQueue.remove(task);
        tryTerminate(); // In case SHUTDOWN and now empty
        return removed;
    }

    /**
     * 尝试从工作队列中移除所有已被取消的 {@link Future} 任务。
     * 此方法可作为一种存储回收操作，对功能没有其他影响。
     * 已取消的任务永远不会被执行，但它们可能会在工作队列中累积，直到工作线程能够主动移除它们。
     * 调用此方法则尝试立即移除它们。
     * 然而，在存在其他线程干扰的情况下，此方法可能无法移除任务。
     */
    public void purge() {
        final BlockingQueue<Runnable> q = workQueue;
        try {
            Iterator<Runnable> it = q.iterator();
            while (it.hasNext()) {
                Runnable r = it.next();
                if (r instanceof Future<?> && ((Future<?>)r).isCancelled())
                    it.remove();
            }
        } catch (ConcurrentModificationException fallThrough) {
            // Take slow path if we encounter interference during traversal.
            // Make copy for traversal and call remove for cancelled entries.
            // The slow path is more likely to be O(N*N).
            for (Object r : q.toArray())
                if (r instanceof Future<?> && ((Future<?>)r).isCancelled())
                    q.remove(r);
        }

        tryTerminate(); // In case SHUTDOWN and now empty
    }

    /* Statistics */

    /**
     * 返回池中当前的线程数。
     *
     * @return 线程数
     */
    public int getPoolSize() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            // Remove rare and surprising possibility of
            // isTerminated() && getPoolSize() > 0
            return runStateAtLeast(ctl.get(), TIDYING) ? 0
                : workers.size();
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 返回正在积极执行任务的线程的大致数量。
     *
     * @return 线程数量
     */
    public int getActiveCount() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            int n = 0;
            for (Worker w : workers)
                if (w.isLocked())
                    ++n;
            return n;
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 返回池中曾经同时存在的最大线程数。
     *
     * @return 线程数
     */
    public int getLargestPoolSize() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            return largestPoolSize;
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 返回曾经安排执行的任务的大致总数。
     * 由于任务和线程的状态可能在计算期间动态变化，因此返回的值只是一个近似值。
     *
     * @return 任务数量
     */
    public long getTaskCount() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            long n = completedTaskCount;
            for (Worker w : workers) {
                n += w.completedTasks;
                if (w.isLocked())
                    ++n;
            }
            return n + workQueue.size();
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 返回已完成执行的任务的大致总数。
     * 由于任务和线程的状态可能在计算期间动态变化，因此返回的值只是一个近似值，但这个值在连续调用之间不会减少。
     *
     * @return 任务数量
     */
    public long getCompletedTaskCount() {
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            long n = completedTaskCount;
            for (Worker w : workers)
                n += w.completedTasks;
            return n;
        } finally {
            mainLock.unlock();
        }
    }

    /**
     * 返回标识此线程池的字符串，以及其状态，包括运行状态的指示和估计的工作线程及任务数量。
     *
     * @return 标识此线程池及其状态的字符串
     */
    public String toString() {
        long ncompleted;
        int nworkers, nactive;
        final ReentrantLock mainLock = this.mainLock;
        mainLock.lock();
        try {
            ncompleted = completedTaskCount;
            nactive = 0;
            nworkers = workers.size();
            for (Worker w : workers) {
                ncompleted += w.completedTasks;
                if (w.isLocked())
                    ++nactive;
            }
        } finally {
            mainLock.unlock();
        }
        int c = ctl.get();
        String rs = (runStateLessThan(c, SHUTDOWN) ? "Running" :
                     (runStateAtLeast(c, TERMINATED) ? "Terminated" :
                      "Shutting down"));
        return super.toString() +
            "[" + rs +
            ", pool size = " + nworkers +
            ", active threads = " + nactive +
            ", queued tasks = " + workQueue.size() +
            ", completed tasks = " + ncompleted +
            "]";
    }

    /* Extension hooks */

    /**
     * 在给定线程中执行给定的Runnable之前调用的方法。
     * 此方法由将执行任务{@code r}的线程{@code t}调用，可用于重新初始化ThreadLocals，或执行日志记录。
     *
     * <p>此实现不执行任何操作，但可以在子类中定制。
     * 注意：为了正确嵌套多个覆盖，子类通常应在此方法末尾调用{@code super.beforeExecute}。
     *
     * @param t 将运行任务{@code r}的线程
     * @param r 将被执行的任务
     */
    protected void beforeExecute(Thread t, Runnable r) { }

    /**
     * 在给定Runnable执行完成后调用的方法。
     * 此方法由执行任务的线程调用。
     * 如果Throwable非空，则表示导致执行突然终止的未捕获的{@code RuntimeException}或{@code Error}。
     *
     * <p>此实现不执行任何操作，但可以在子类中定制。
     * 注意：为了正确嵌套多个覆盖，子类通常应在此方法开头调用{@code super.afterExecute}。
     *
     * <p><b>注意：</b>当操作封装在任务中（例如{@link FutureTask}），
     * 无论是显式封装还是通过{@code submit}等方法，这些任务对象会捕获并维护计算异常，
     * 因此它们不会导致突然终止，且内部异常<em>不会</em>传递给此方法。
     * 如果您希望在此方法中捕获两种类型的失败，您可以进一步探测这些情况，
     * 如下面这个打印任务中止直接原因或底层异常的示例子类：
     *
     *  <pre> {@code
     * class ExtendedExecutor extends ThreadPoolExecutor {
     *   // ...
     *   protected void afterExecute(Runnable r, Throwable t) {
     *     super.afterExecute(r, t);
     *     if (t == null && r instanceof Future<?>) {
     *       try {
     *         Object result = ((Future<?>) r).get();
     *       } catch (CancellationException ce) {
     *           t = ce;
     *       } catch (ExecutionException ee) {
     *           t = ee.getCause();
     *       } catch (InterruptedException ie) {
     *           Thread.currentThread().interrupt(); // 忽略/重置
     *       }
     *     }
     *     if (t != null)
     *       System.out.println(t);
     *   }
     * }}</pre>
     *
     * @param r 已完成的runnable
     * @param t 导致终止的异常，如果正常完成则为null
     */
    protected void afterExecute(Runnable r, Throwable t) { }

    /**
     * 当执行器已终止时调用的方法。默认实现不做任何事情。
     * 注意：为了正确嵌套多个覆盖，子类通常应在此方法中调用{@code super.terminated}。
     */
    protected void terminated() { }

    /* Predefined RejectedExecutionHandlers */

    /**
     * 一个被拒绝任务的处理器，它直接在调用{@code execute}方法的线程中运行被拒绝的任务，
     * 除非执行器已经关闭，在这种情况下，任务会被丢弃。
     */
    public static class CallerRunsPolicy implements RejectedExecutionHandler {
        /**
         * 创建一个{@code CallerRunsPolicy}。
         */
        public CallerRunsPolicy() { }

        /**
         * 在调用者的线程中执行任务r，除非执行器已经被关闭，在这种情况下，任务将被丢弃。
         *
         * @param r 请求执行的可运行任务
         * @param e 尝试执行此任务的执行器
         */
        public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
            if (!e.isShutdown()) {
                r.run();
            }
        }
    }

    /**
     * 一个拒绝任务的处理器，它会抛出一个{@code RejectedExecutionException}异常。
     */
    public static class AbortPolicy implements RejectedExecutionHandler {
        /**
         * 创建一个{@code AbortPolicy}。
         */
        public AbortPolicy() { }

        /**
         * 总是抛出RejectedExecutionException异常。
         *
         * @param r 请求执行的可运行任务
         * @param e 尝试执行此任务的执行器
         * @throws RejectedExecutionException 始终抛出
         */
        public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
            throw new RejectedExecutionException("Task " + r.toString() +
                                                 " rejected from " +
                                                 e.toString());
        }
    }

    /**
     * 一个被拒绝任务的处理器，它会静默地丢弃被拒绝的任务。
     */
    public static class DiscardPolicy implements RejectedExecutionHandler {
        /**
         * 创建一个{@code DiscardPolicy}。
         */
        public DiscardPolicy() { }

        /**
         * 什么也不做，这样就会丢弃任务r。
         *
         * @param r 请求执行的可运行任务
         * @param e 尝试执行此任务的执行器
         */
        public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
        }
    }

    /**
     * 一个被拒绝任务的处理器，它会丢弃队列中最老的未处理请求，然后重试{@code execute}，
     * 除非执行器已经关闭，在这种情况下，该任务会被丢弃。
     */
    public static class DiscardOldestPolicy implements RejectedExecutionHandler {
        /**
         * 创建一个{@code DiscardOldestPolicy}。
         */
        public DiscardOldestPolicy() { }

        /**
         * 获取并忽略执行器下一个将要执行的任务（如果立即可用），然后重新尝试执行任务r，
         * 除非执行器已被关闭，在这种情况下，任务r会被丢弃。
         *
         * @param r 请求执行的可运行任务
         * @param e 尝试执行此任务的执行器
         */
        public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
            if (!e.isShutdown()) {
                e.getQueue().poll();
                e.execute(r);
            }
        }
    }
}
