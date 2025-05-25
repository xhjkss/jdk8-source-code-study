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

/**
 * 一个执行提交的 {@link Runnable} 任务的对象。
 * 这个接口提供了一种将任务提交与每个任务如何运行的机制分离开来的方式，包括线程的使用、调度等细节。
 * 通常使用 {@code Executor}而不是显式创建线程。
 * 例如，与其为一组任务分别调用 {@code new Thread(new(RunnableTask())).start()}，你可以使用：
 *
 * <pre>
 * Executor executor = <em>anExecutor</em>;
 * executor.execute(new RunnableTask1());
 * executor.execute(new RunnableTask2());
 * ...
 * </pre>
 *
 * 然而，{@code Executor} 接口并不严格要求执行是异步的。
 * 在最简单的情况下，执行器可以立即在调用者的线程中运行提交的任务：
 *
 *  <pre> {@code
 * class DirectExecutor implements Executor {
 *   public void execute(Runnable r) {
 *     r.run();
 *   }
 * }}</pre>
 *
 * 更典型的情况是，任务在调用者线程之外的某个线程中执行。
 * 下面的执行器为每个任务创建一个新线程。
 *
 *  <pre> {@code
 * class ThreadPerTaskExecutor implements Executor {
 *   public void execute(Runnable r) {
 *     new Thread(r).start();
 *   }
 * }}</pre>
 *
 * 许多 {@code Executor} 实现对任务的调度方式和时间施加某种限制。
 * 下面的执行器将任务的提交序列化到第二个执行器，展示了一个组合执行器。
 *
 *  <pre> {@code
 * class SerialExecutor implements Executor {
 *   final Queue<Runnable> tasks = new ArrayDeque<Runnable>();
 *   final Executor executor;
 *   Runnable active;
 *
 *   SerialExecutor(Executor executor) {
 *     this.executor = executor;
 *   }
 *
 *   public synchronized void execute(final Runnable r) {
 *     tasks.offer(new Runnable() {
 *       public void run() {
 *         try {
 *           r.run();
 *         } finally {
 *           scheduleNext();
 *         }
 *       }
 *     });
 *     if (active == null) {
 *       scheduleNext();
 *     }
 *   }
 *
 *   protected synchronized void scheduleNext() {
 *     if ((active = tasks.poll()) != null) {
 *       executor.execute(active);
 *     }
 *   }
 * }}</pre>
 *
 * 本包中提供的 {@code Executor} 实现都实现了 {@link ExecutorService}，这是一个更加广泛的接口。
 * {@link ThreadPoolExecutor} 类提供了可扩展的线程池实现。
 * {@link Executors} 类为这些执行器提供了便捷的工厂方法。
 *
 * <p>内存一致性影响：在线程中提交 {@code Runnable} 对象到 {@code Executor}之前的操作
 * <a href="package-summary.html#MemoryVisibility"><i>先行发生于</i></a>
 * 其执行开始，可能是在另一个线程中。
 *
 * @since 1.5
 * @author Doug Lea
 */
public interface Executor {

    /**
     * 在将来的某个时间执行给定的命令。
     * 该命令可能在新线程中执行，在线程池中的线程中执行，或在调用线程中执行，具体取决于{@code Executor}实现的选择。
     *
     * @param command 可运行的任务
     * @throws RejectedExecutionException 如果该任务无法被接受执行
     * @throws NullPointerException 如果command为null
     */
    void execute(Runnable command);
}
