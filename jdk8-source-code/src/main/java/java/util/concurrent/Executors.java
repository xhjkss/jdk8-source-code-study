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
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.security.AccessControlContext;
import java.security.AccessController;
import java.security.PrivilegedAction;
import java.security.PrivilegedExceptionAction;
import java.security.PrivilegedActionException;
import java.security.AccessControlException;
import sun.security.util.SecurityConstants;

/**
 * 用于{@link Executor}、{@link ExecutorService}、{@link ScheduledExecutorService}、
 * {@link ThreadFactory}以及{@link Callable}类的工厂和实用方法，
 * 这些类都定义在这个包中。此类支持以下几种方法：
 *
 * <ul>
 *   <li> 创建并返回配置了常用设置的{@link ExecutorService}的方法。
 *   <li> 创建并返回配置了常用设置的{@link ScheduledExecutorService}的方法。
 *   <li> 创建并返回"包装的"ExecutorService的方法，通过使特定实现的方法不可访问来禁用重新配置。
 *   <li> 创建并返回{@link ThreadFactory}的方法，该工厂将新创建的线程设置为已知状态。
 *   <li> 创建并返回{@link Callable}的方法，这些方法从其他类似闭包的形式创建Callable，以便在需要{@code Callable}的执行方法中使用。
 * </ul>
 *
 * @since 1.5
 * @author Doug Lea
 */
public class Executors {

    /**
     * 创建一个线程池，该线程池重用固定数量的线程，这些线程共同操作一个无界队列。
     * 任何时候，最多有{@code nThreads}个线程处于活动状态处理任务。
     * 如果当所有线程都处于活动状态时提交了额外的任务，它们将在队列中等待，直到有线程可用。
     * 如果在关闭之前由于执行过程中的故障导致任何线程终止，如果需要执行后续任务，将会有一个新线程取代它。
     * 池中的线程将一直存在，直到它被显式地{@link ExecutorService#shutdown 关闭}。
     *
     * @param nThreads 池中的线程数
     * @return 新创建的线程池
     * @throws IllegalArgumentException 如果{@code nThreads <= 0}
     */
    public static ExecutorService newFixedThreadPool(int nThreads) {
        return new ThreadPoolExecutor(nThreads, nThreads,
                                      0L, TimeUnit.MILLISECONDS,
                                      new LinkedBlockingQueue<Runnable>());
    }

    /**
     * 创建一个线程池，该线程池维持足够的线程以支持给定的并行度，并可能使用多个队列以减少竞争。
     * 并行度对应于主动参与或可用于参与任务处理的最大线程数。
     * 实际的线程数量可能会动态增长和收缩。工作窃取池不保证提交任务的执行顺序。
     *
     * @param parallelism 目标并行度
     * @return 新创建的线程池
     * @throws IllegalArgumentException 如果 {@code parallelism <= 0}
     * @since 1.8
     */
    public static ExecutorService newWorkStealingPool(int parallelism) {
        return new ForkJoinPool
            (parallelism,
             ForkJoinPool.defaultForkJoinWorkerThreadFactory,
             null, true);
    }

    /**
     * 创建一个工作窃取线程池，使用所有{@link Runtime#availableProcessors 可用处理器}作为其目标并行度级别。
     * @return 新创建的线程池
     * @see #newWorkStealingPool(int)
     * @since 1.8
     */
    public static ExecutorService newWorkStealingPool() {
        return new ForkJoinPool
            (Runtime.getRuntime().availableProcessors(),
             ForkJoinPool.defaultForkJoinWorkerThreadFactory,
             null, true);
    }

    /**
     * 创建一个线程池，该线程池重用固定数量的线程，这些线程共同操作一个共享的无界队列，使用提供的ThreadFactory来在需要时创建新线程。
     * 任何时候，最多有{@code nThreads}个线程处于活动状态处理任务。
     * 如果当所有线程都处于活动状态时提交了额外的任务，它们将在队列中等待，直到有线程可用。
     * 如果在关闭之前由于执行过程中的故障导致任何线程终止，如果需要执行后续任务，将会有一个新线程取代它。
     * 池中的线程将一直存在，直到它被显式地{@link ExecutorService#shutdown 关闭}。
     *
     * @param nThreads 池中的线程数
     * @param threadFactory 创建新线程时使用的工厂
     * @return 新创建的线程池
     * @throws NullPointerException 如果threadFactory为null
     * @throws IllegalArgumentException 如果{@code nThreads <= 0}
     */
    public static ExecutorService newFixedThreadPool(int nThreads, ThreadFactory threadFactory) {
        return new ThreadPoolExecutor(nThreads, nThreads,
                                      0L, TimeUnit.MILLISECONDS,
                                      new LinkedBlockingQueue<Runnable>(),
                                      threadFactory);
    }

    /**
     * 创建一个使用单个工作线程操作无界队列的执行器。
     * （注意，如果在关闭之前由于执行过程中的失败导致该单个线程终止，如果需要执行后续任务，将会有一个新线程取代它。）
     * 任务保证按顺序执行，并且在任何给定时间不会有多于一个任务处于活动状态。与同等功能的
     * {@code newFixedThreadPool(1)}不同，返回的执行器保证不能被重新配置以使用额外的线程。
     *
     * @return 新创建的单线程执行器
     */
    public static ExecutorService newSingleThreadExecutor() {
        return new FinalizableDelegatedExecutorService
            (new ThreadPoolExecutor(1, 1,
                                    0L, TimeUnit.MILLISECONDS,
                                    new LinkedBlockingQueue<Runnable>()));
    }

    /**
     * 创建一个使用单个工作线程操作无界队列的执行器，并使用提供的ThreadFactory来在需要时创建新线程。
     * 与同等功能的{@code newFixedThreadPool(1, threadFactory)}不同，
     * 返回的执行器保证不能被重新配置以使用额外的线程。
     *
     * @param threadFactory 创建新线程时使用的工厂
     *
     * @return 新创建的单线程执行器
     * @throws NullPointerException 如果threadFactory为null
     */
    public static ExecutorService newSingleThreadExecutor(ThreadFactory threadFactory) {
        return new FinalizableDelegatedExecutorService
            (new ThreadPoolExecutor(1, 1,
                                    0L, TimeUnit.MILLISECONDS,
                                    new LinkedBlockingQueue<Runnable>(),
                                    threadFactory));
    }

    /**
     * 创建一个线程池，该线程池根据需要创建新线程，但会在可能的情况下重用先前构造的线程。
     * 这些池通常会提高执行许多短期异步任务的程序的性能。
     * 对{@code execute}的调用将在可用时重用以前构造的线程。
     * 如果没有可用的现有线程，将创建一个新线程并添加到池中。
     * 六十秒内未被使用的线程将被终止并从缓存中移除。
     * 因此，长时间保持空闲的池不会消耗任何资源。
     * 请注意，可以使用{@link ThreadPoolExecutor}构造函数创建具有类似属性但细节不同的池（例如，超时参数）。
     *
     * @return 新创建的线程池
     */
    public static ExecutorService newCachedThreadPool() {
        return new ThreadPoolExecutor(0, Integer.MAX_VALUE,
                                      60L, TimeUnit.SECONDS,
                                      new SynchronousQueue<Runnable>());
    }

    /**
     * 创建一个线程池，该线程池根据需要创建新线程，但会在可用时重用以前构造的线程，
     * 并使用提供的ThreadFactory在需要时创建新线程。
     * @param threadFactory 创建新线程时使用的工厂
     * @return 新创建的线程池
     * @throws NullPointerException 如果threadFactory为null
     */
    public static ExecutorService newCachedThreadPool(ThreadFactory threadFactory) {
        return new ThreadPoolExecutor(0, Integer.MAX_VALUE,
                                      60L, TimeUnit.SECONDS,
                                      new SynchronousQueue<Runnable>(),
                                      threadFactory);
    }

    /**
     * 创建一个单线程的执行器，该执行器可以调度命令在给定延迟后运行，或者周期性地执行。
     * （但请注意，如果这个单线程在关闭前由于执行过程中的故障而终止，如果需要执行后续任务，将会有一个新线程取代它。）
     * 任务保证按顺序执行，并且在任何给定时间不会有多于一个任务处于活动状态。
     * 与同等功能的{@code newScheduledThreadPool(1)}不同，返回的执行器保证不能被重新配置以使用额外的线程。
     * @return 新创建的调度执行器
     */
    public static ScheduledExecutorService newSingleThreadScheduledExecutor() {
        return new DelegatedScheduledExecutorService
            (new ScheduledThreadPoolExecutor(1));
    }

    /**
     * 创建一个单线程的执行器，该执行器可以调度命令在给定延迟后运行，或者周期性地执行。
     * （注意，如果这个单线程在关闭前由于执行过程中的故障而终止，如果需要执行后续任务，将会有一个新线程取代它。）
     * 任务保证按顺序执行，并且在任何给定时间不会有多于一个任务处于活动状态。
     * 与同等功能的{@code newScheduledThreadPool(1, threadFactory)}不同，返回的执行器保证不能被重新配置以使用额外的线程。
     * @param threadFactory 创建新线程时使用的工厂
     * @return 新创建的调度执行器
     * @throws NullPointerException 如果threadFactory为null
     */
    public static ScheduledExecutorService newSingleThreadScheduledExecutor(ThreadFactory threadFactory) {
        return new DelegatedScheduledExecutorService
            (new ScheduledThreadPoolExecutor(1, threadFactory));
    }

    /**
     * 创建一个线程池，该线程池可以安排命令在给定延迟后运行，或者周期性地执行。
     * @param corePoolSize 池中要保持的线程数，即使它们处于空闲状态
     * @return 一个新创建的可调度线程池
     * @throws IllegalArgumentException 如果{@code corePoolSize < 0}
     */
    public static ScheduledExecutorService newScheduledThreadPool(int corePoolSize) {
        return new ScheduledThreadPoolExecutor(corePoolSize);
    }

    /**
     * 创建一个线程池，该线程池可以安排命令在给定延迟后运行，或者周期性地执行。
     * @param corePoolSize 池中要保持的线程数，即使它们处于空闲状态
     * @param threadFactory 执行器创建新线程时使用的工厂
     * @return 一个新创建的可调度线程池
     * @throws IllegalArgumentException 如果{@code corePoolSize < 0}
     * @throws NullPointerException 如果threadFactory为null
     */
    public static ScheduledExecutorService newScheduledThreadPool(
            int corePoolSize, ThreadFactory threadFactory) {
        return new ScheduledThreadPoolExecutor(corePoolSize, threadFactory);
    }

    /**
     * 返回一个对象，该对象将所有定义的{@link ExecutorService}方法委托给给定的执行器，但不委托其他可能通过类型转换访问的方法。
     * 这提供了一种安全地"冻结"配置的方式，并禁止调整给定具体实现的能力。
     * @param executor 底层实现
     * @return 一个{@code ExecutorService}实例
     * @throws NullPointerException 如果executor为null
     */
    public static ExecutorService unconfigurableExecutorService(ExecutorService executor) {
        if (executor == null)
            throw new NullPointerException();
        return new DelegatedExecutorService(executor);
    }

    /**
     * 返回一个对象，该对象将所有定义的{@link ScheduledExecutorService}方法委托给给定的执行器，但不委托其他可能通过类型转换访问的方法。
     * 这提供了一种安全地"冻结"配置的方式，并禁止调整给定具体实现的能力。
     * @param executor 底层实现
     * @return 一个{@code ScheduledExecutorService}实例
     * @throws NullPointerException 如果executor为null
     */
    public static ScheduledExecutorService unconfigurableScheduledExecutorService(ScheduledExecutorService executor) {
        if (executor == null)
            throw new NullPointerException();
        return new DelegatedScheduledExecutorService(executor);
    }

    /**
     * 返回一个用于创建新线程的默认线程工厂。
     * 这个工厂创建的所有被执行器使用的新线程都在同一个{@link ThreadGroup}中。
     * 如果存在{@link java.lang.SecurityManager}，它使用{@link System#getSecurityManager}的线程组，
     * 否则使用调用此{@code defaultThreadFactory}方法的线程的线程组。
     * 每个新线程被创建为非守护线程，优先级设置为{@code Thread.NORM_PRIORITY}和线程组允许的最大优先级中的较小值。
     * 新线程通过{@link Thread#getName}可访问的名称为<em>pool-N-thread-M</em>，
     * 其中<em>N</em>是此工厂的序列号，<em>M</em>是由此工厂创建的线程的序列号。
     * @return 一个线程工厂
     */
    public static ThreadFactory defaultThreadFactory() {
        return new DefaultThreadFactory();
    }

    /**
     * 返回一个线程工厂，用于创建具有与当前线程相同权限的新线程。
     * 此工厂创建的线程与{@link Executors#defaultThreadFactory}的设置相同，
     * 另外还将新线程的AccessControlContext和contextClassLoader
     * 设置为与调用此{@code privilegedThreadFactory}方法的线程相同。
     * 可以在{@link AccessController#doPrivileged AccessController.doPrivileged}
     * 操作中创建新的{@code privilegedThreadFactory}，
     * 设置当前线程的访问控制上下文，以创建具有在该操作中所持有的选定权限设置的线程。
     *
     * <p>请注意，虽然在此类线程中运行的任务将具有与当前线程相同的访问控制和类加载器设置，
     * 但它们不一定具有相同的{@link java.lang.ThreadLocal}或{@link java.lang.InheritableThreadLocal}值。
     * 如果需要，可以在{@link ThreadPoolExecutor}子类中使用{@link ThreadPoolExecutor#beforeExecute(Thread, Runnable)}在任务运行之前设置或重置特定的线程局部变量值。
     * 此外，如果需要初始化工作线程以具有与其他指定线程相同的InheritableThreadLocal设置，则可以创建一个自定义ThreadFactory，
     * 在该工厂中，该线程等待并处理创建将继承其值的其他线程的请求。
     *
     * @return 一个线程工厂
     * @throws AccessControlException 如果当前访问控制上下文没有权限
     * 同时获取和设置上下文类加载器
     */
    public static ThreadFactory privilegedThreadFactory() {
        return new PrivilegedThreadFactory();
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，运行给定的任务并返回给定的结果。
     * 当需要将{@code Callable}应用于一个原本无结果的操作时，这会很有用。
     * @param task 要运行的任务
     * @param result 要返回的结果
     * @param <T> 结果的类型
     * @return 一个callable对象
     * @throws NullPointerException 如果task为null
     */
    public static <T> Callable<T> callable(Runnable task, T result) {
        if (task == null)
            throw new NullPointerException();
        return new RunnableAdapter<T>(task, result);
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，运行给定的任务并返回{@code null}。
     * @param task 要运行的任务
     * @return 一个callable对象
     * @throws NullPointerException 如果task为null
     */
    public static Callable<Object> callable(Runnable task) {
        if (task == null)
            throw new NullPointerException();
        return new RunnableAdapter<Object>(task, null);
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，运行给定的特权操作并返回其结果。
     * @param action 要运行的特权操作
     * @return 一个callable对象
     * @throws NullPointerException 如果action为null
     */
    public static Callable<Object> callable(final PrivilegedAction<?> action) {
        if (action == null)
            throw new NullPointerException();
        return new Callable<Object>() {
            public Object call() { return action.run(); }};
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，运行给定的特权异常操作并返回其结果。
     * @param action 要运行的特权异常操作
     * @return 一个callable对象
     * @throws NullPointerException 如果action为null
     */
    public static Callable<Object> callable(final PrivilegedExceptionAction<?> action) {
        if (action == null)
            throw new NullPointerException();
        return new Callable<Object>() {
            public Object call() throws Exception { return action.run(); }};
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，将在当前访问控制上下文下执行给定的{@code callable}。
     * 此方法通常应在{@link AccessController#doPrivileged AccessController.doPrivileged}操作中调用，
     * 以创建可调用对象，这些对象将尽可能在该操作中持有的选定权限设置下执行；
     * 如果不可能，则抛出相关的{@linkAccessControlException}。
     * @param callable 底层任务
     * @param <T> callable结果的类型
     * @return 一个callable对象
     * @throws NullPointerException 如果callable为null
     */
    public static <T> Callable<T> privilegedCallable(Callable<T> callable) {
        if (callable == null)
            throw new NullPointerException();
        return new PrivilegedCallable<T>(callable);
    }

    /**
     * 返回一个{@link Callable}对象，当调用时，将在当前访问控制上下文下执行给定的{@code callable}，并使用当前上下文类加载器作为上下文类加载器。
     * 此方法通常应在{@link AccessController#doPrivileged AccessController.doPrivileged}操作中调用，
     * 以创建可调用对象，这些对象将尽可能在该操作中持有的选定权限设置下执行；
     * 如果不可能，则抛出相关的{@link AccessControlException}。
     *
     * @param callable 底层任务
     * @param <T> callable结果的类型
     * @return 一个callable对象
     * @throws NullPointerException 如果callable为null
     * @throws AccessControlException 如果当前访问控制上下文没有权限同时获取和设置上下文类加载器
     */
    public static <T> Callable<T> privilegedCallableUsingCurrentClassLoader(Callable<T> callable) {
        if (callable == null)
            throw new NullPointerException();
        return new PrivilegedCallableUsingCurrentClassLoader<T>(callable);
    }

    // Non-public classes supporting the public methods

    /**
     * 一个可调用对象，运行给定任务并返回给定结果
     */
    static final class RunnableAdapter<T> implements Callable<T> {
        final Runnable task;
        final T result;
        RunnableAdapter(Runnable task, T result) {
            this.task = task;
            this.result = result;
        }
        public T call() {
            task.run();
            return result;
        }
    }

    /**
     * 一个在已建立的访问控制设置下运行的可调用对象
     */
    static final class PrivilegedCallable<T> implements Callable<T> {
        private final Callable<T> task;
        private final AccessControlContext acc;

        PrivilegedCallable(Callable<T> task) {
            this.task = task;
            this.acc = AccessController.getContext();
        }

        public T call() throws Exception {
            try {
                return AccessController.doPrivileged(
                    new PrivilegedExceptionAction<T>() {
                        public T run() throws Exception {
                            return task.call();
                        }
                    }, acc);
            } catch (PrivilegedActionException e) {
                throw e.getException();
            }
        }
    }

    /**
     * 一个在已建立的访问控制设置和当前ClassLoader下运行的可调用对象
     */
    static final class PrivilegedCallableUsingCurrentClassLoader<T> implements Callable<T> {
        private final Callable<T> task;
        private final AccessControlContext acc;
        private final ClassLoader ccl;

        PrivilegedCallableUsingCurrentClassLoader(Callable<T> task) {
            SecurityManager sm = System.getSecurityManager();
            if (sm != null) {
                // Calls to getContextClassLoader from this class
                // never trigger a security check, but we check
                // whether our callers have this permission anyways.
                sm.checkPermission(SecurityConstants.GET_CLASSLOADER_PERMISSION);

                // Whether setContextClassLoader turns out to be necessary
                // or not, we fail fast if permission is not available.
                sm.checkPermission(new RuntimePermission("setContextClassLoader"));
            }
            this.task = task;
            this.acc = AccessController.getContext();
            this.ccl = Thread.currentThread().getContextClassLoader();
        }

        public T call() throws Exception {
            try {
                return AccessController.doPrivileged(
                    new PrivilegedExceptionAction<T>() {
                        public T run() throws Exception {
                            Thread t = Thread.currentThread();
                            ClassLoader cl = t.getContextClassLoader();
                            if (ccl == cl) {
                                return task.call();
                            } else {
                                t.setContextClassLoader(ccl);
                                try {
                                    return task.call();
                                } finally {
                                    t.setContextClassLoader(cl);
                                }
                            }
                        }
                    }, acc);
            } catch (PrivilegedActionException e) {
                throw e.getException();
            }
        }
    }

    /**
     * 默认的线程工厂
     */
    static class DefaultThreadFactory implements ThreadFactory {
        private static final AtomicInteger poolNumber = new AtomicInteger(1);
        private final ThreadGroup group;
        private final AtomicInteger threadNumber = new AtomicInteger(1);
        private final String namePrefix;

        DefaultThreadFactory() {
            SecurityManager s = System.getSecurityManager();
            group = (s != null) ? s.getThreadGroup() :
                                  Thread.currentThread().getThreadGroup();
            namePrefix = "pool-" +
                          poolNumber.getAndIncrement() +
                         "-thread-";
        }

        public Thread newThread(Runnable r) {
            Thread t = new Thread(group, r,
                                  namePrefix + threadNumber.getAndIncrement(),
                                  0);
            if (t.isDaemon())
                t.setDaemon(false);
            if (t.getPriority() != Thread.NORM_PRIORITY)
                t.setPriority(Thread.NORM_PRIORITY);
            return t;
        }
    }

    /**
     * 捕获访问控制上下文和类加载器的线程工厂
     */
    static class PrivilegedThreadFactory extends DefaultThreadFactory {
        private final AccessControlContext acc;
        private final ClassLoader ccl;

        PrivilegedThreadFactory() {
            super();
            SecurityManager sm = System.getSecurityManager();
            if (sm != null) {
                // Calls to getContextClassLoader from this class
                // never trigger a security check, but we check
                // whether our callers have this permission anyways.
                sm.checkPermission(SecurityConstants.GET_CLASSLOADER_PERMISSION);

                // Fail fast
                sm.checkPermission(new RuntimePermission("setContextClassLoader"));
            }
            this.acc = AccessController.getContext();
            this.ccl = Thread.currentThread().getContextClassLoader();
        }

        public Thread newThread(final Runnable r) {
            return super.newThread(new Runnable() {
                public void run() {
                    AccessController.doPrivileged(new PrivilegedAction<Void>() {
                        public Void run() {
                            Thread.currentThread().setContextClassLoader(ccl);
                            r.run();
                            return null;
                        }
                    }, acc);
                }
            });
        }
    }

    /**
     * 一个包装类，只暴露ExecutorService实现的ExecutorService方法。
     */
    static class DelegatedExecutorService extends AbstractExecutorService {
        private final ExecutorService e;
        DelegatedExecutorService(ExecutorService executor) { e = executor; }
        public void execute(Runnable command) { e.execute(command); }
        public void shutdown() { e.shutdown(); }
        public List<Runnable> shutdownNow() { return e.shutdownNow(); }
        public boolean isShutdown() { return e.isShutdown(); }
        public boolean isTerminated() { return e.isTerminated(); }
        public boolean awaitTermination(long timeout, TimeUnit unit)
            throws InterruptedException {
            return e.awaitTermination(timeout, unit);
        }
        public Future<?> submit(Runnable task) {
            return e.submit(task);
        }
        public <T> Future<T> submit(Callable<T> task) {
            return e.submit(task);
        }
        public <T> Future<T> submit(Runnable task, T result) {
            return e.submit(task, result);
        }
        public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks)
            throws InterruptedException {
            return e.invokeAll(tasks);
        }
        public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks,
                                             long timeout, TimeUnit unit)
            throws InterruptedException {
            return e.invokeAll(tasks, timeout, unit);
        }
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks)
            throws InterruptedException, ExecutionException {
            return e.invokeAny(tasks);
        }
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks,
                               long timeout, TimeUnit unit)
            throws InterruptedException, ExecutionException, TimeoutException {
            return e.invokeAny(tasks, timeout, unit);
        }
    }

    static class FinalizableDelegatedExecutorService
        extends DelegatedExecutorService {
        FinalizableDelegatedExecutorService(ExecutorService executor) {
            super(executor);
        }
        protected void finalize() {
            super.shutdown();
        }
    }

    /**
     * 一个包装类，只暴露ScheduledExecutorService实现的ScheduledExecutorService方法。
     */
    static class DelegatedScheduledExecutorService
            extends DelegatedExecutorService
            implements ScheduledExecutorService {
        private final ScheduledExecutorService e;
        DelegatedScheduledExecutorService(ScheduledExecutorService executor) {
            super(executor);
            e = executor;
        }
        public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
            return e.schedule(command, delay, unit);
        }
        public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
            return e.schedule(callable, delay, unit);
        }
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long period, TimeUnit unit) {
            return e.scheduleAtFixedRate(command, initialDelay, period, unit);
        }
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initialDelay, long delay, TimeUnit unit) {
            return e.scheduleWithFixedDelay(command, initialDelay, delay, unit);
        }
    }

    /** 不能实例化。 */
    private Executors() {}
}
