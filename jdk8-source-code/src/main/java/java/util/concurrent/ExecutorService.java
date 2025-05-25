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
import java.util.List;
import java.util.Collection;

/**
 * {@link Executor}的扩展接口，提供了管理终止的方法和产生{@link Future}对象的方法，用于跟踪一个或多个异步任务的进度。
 *
 * <p>一个{@code ExecutorService}可以被关闭，这将导致它拒绝新任务。
 * 提供了两种不同的方法来关闭{@code ExecutorService}。
 * {@link #shutdown}方法将允许先前提交的任务在终止前执行完成，
 * 而{@link #shutdownNow}方法会阻止等待中的任务启动并尝试停止当前正在执行的任务。
 * 一旦终止，执行器不会有任何活跃执行的任务，没有等待执行的任务，并且不能提交新任务。
 * 未使用的{@code ExecutorService}应当被关闭以允许回收其资源。
 *
 * <p>{@code submit}方法扩展了基本方法{@link Executor#execute(Runnable)}，
 * 通过创建并返回{@link Future}对象，可用于取消执行和/或等待完成。
 * 方法{@code invokeAny}和{@code invokeAll}提供了最常用的批量执行形式，
 * 执行任务集合并等待至少一个或所有任务完成。
 * （类{@link ExecutorCompletionService}可用于编写这些方法的自定义变体。）
 *
 * <p>{@link Executors}类为本包中提供的执行器服务提供了工厂方法。
 *
 * <h3>使用示例</h3>
 *
 * 下面是一个网络服务的示例，其中线程池中的线程服务传入的请求。
 * 它使用了预配置的{@link Executors#newFixedThreadPool}工厂方法：
 *
 *  <pre> {@code
 * class NetworkService implements Runnable {
 *   private final ServerSocket serverSocket;
 *   private final ExecutorService pool;
 *
 *   public NetworkService(int port, int poolSize)
 *       throws IOException {
 *     serverSocket = new ServerSocket(port);
 *     pool = Executors.newFixedThreadPool(poolSize);
 *   }
 *
 *   public void run() { // 运行服务
 *     try {
 *       for (;;) {
 *         pool.execute(new Handler(serverSocket.accept()));
 *       }
 *     } catch (IOException ex) {
 *       pool.shutdown();
 *     }
 *   }
 * }
 *
 * class Handler implements Runnable {
 *   private final Socket socket;
 *   Handler(Socket socket) { this.socket = socket; }
 *   public void run() {
 *     // 读取并处理socket上的请求
 *   }
 * }}</pre>
 *
 * 以下方法分两个阶段关闭{@code ExecutorService}，
 * 首先调用{@code shutdown}拒绝传入的任务，然后
 * 如有必要，调用{@code shutdownNow}取消任何延迟任务：
 *
 *  <pre> {@code
 * void shutdownAndAwaitTermination(ExecutorService pool) {
 *   pool.shutdown(); // 禁止提交新任务
 *   try {
 *     // 等待一段时间让现有任务终止
 *     if (!pool.awaitTermination(60, TimeUnit.SECONDS)) {
 *       pool.shutdownNow(); // 取消当前执行的任务
 *       // 等待一段时间让任务响应被取消
 *       if (!pool.awaitTermination(60, TimeUnit.SECONDS))
 *           System.err.println("线程池没有终止");
 *     }
 *   } catch (InterruptedException ie) {
 *     // 如果当前线程也被中断，则（重新）取消
 *     pool.shutdownNow();
 *     // 保留中断状态
 *     Thread.currentThread().interrupt();
 *   }
 * }}</pre>
 *
 * <p>内存一致性效果：在线程中提交{@code Runnable}或{@code Callable}任务到{@code ExecutorService}之前的操作
 * <a href="package-summary.html#MemoryVisibility"><i>happen-before</i></a>
 * 该任务内的任何操作，而这些操作又<i>happen-before</i>通过{@code Future.get()}获取结果。
 *
 * @since 1.5
 * @author Doug Lea
 */
public interface ExecutorService extends Executor {

    /**
     * 启动一个有序关闭过程，在此过程中，已提交的任务将被执行，但不会接受新任务。
     * 如果已经关闭，则调用此方法不会有额外效果。
     *
     * <p>此方法不会等待先前提交的任务完成执行。
     * 要等待任务完成，请使用{@link #awaitTermination awaitTermination}方法。
     *
     * @throws SecurityException 如果存在安全管理器，且关闭此ExecutorService可能会操作
     *                           调用者无权修改的线程（因为调用者不持有{@link java.lang.RuntimePermission}{@code ("modifyThread")}权限），
     *                           或者安全管理器的{@code checkAccess}方法拒绝访问。
     */
    void shutdown();

    /**
     * 尝试停止所有正在执行的任务，中止等待任务的处理，并返回正在等待执行的任务列表。
     *
     * <p>此方法不会等待正在执行的任务终止。
     * 使用{@link #awaitTermination awaitTermination}来实现等待终止。
     *
     * <p>除了尽最大努力尝试停止正在执行的任务外，没有其他保证。
     * 例如，典型的实现会通过{@link Thread#interrupt}来取消任务，所以任何不响应中断的任务可能永远不会终止。
     *
     * @return 从未开始执行的任务列表
     * @throws SecurityException 如果存在安全管理器，且关闭此ExecutorService可能会操作
     *                           调用者无权修改的线程（因为调用者不持有{@link java.lang.RuntimePermission}{@code ("modifyThread")}权限），
     *                           或者安全管理器的{@code checkAccess}方法拒绝访问。
     */
    List<Runnable> shutdownNow();

    /**
     * 如果此执行器已关闭，则返回 {@code true}。
     *
     * 一句话总结：不在 RUNNING 状态的线程池，此方法就返回 true
     *
     * @return 如果此执行器已关闭，则返回 {@code true}
     */
    boolean isShutdown();

    /**
     * 如果在关闭后所有任务都已完成，则返回 {@code true}。
     * 注意，除非先调用了 {@code shutdown} 或 {@code shutdownNow}，否则 {@code isTerminated} 永远不会为 {@code true}。
     *
     * TODO:一句话总结，线程池状态是否是 TERMINATED
     *
     * @return 如果在关闭后所有任务都已完成，则返回 {@code true}
     */
    boolean isTerminated();

    /**
     * 在关闭请求后，阻塞直到所有任务执行完成，或超时时间到达，或当前线程被中断，以先发生者为准。
     *
     * TODO:一句话总结：调用 shutdown 后，由于调用线程并不会等待所有任务运行结束，因此如果它想在线程池 TERMINATED 后做些事情，可以利用此方法等待
     *
     * @param timeout 最长等待时间
     * @param unit timeout 参数的时间单位
     * @return 如果此执行器已终止则返回 {@code true}，如果在终止前超时则返回 {@code false}
     * @throws InterruptedException 如果在等待时被中断
     */
    boolean awaitTermination(long timeout, TimeUnit unit)
        throws InterruptedException;

    /**
     * 提交一个返回值的任务以执行，并返回一个代表该任务待处理结果的Future对象。
     * Future的{@code get}方法在任务成功完成后将返回任务的结果。
     *
     * <p>
     * 如果你想立即阻塞等待一个任务，可以使用以下形式的构造：
     * {@code result = exec.submit(aCallable).get();}
     *
     * <p>注意：{@link Executors}类包含一组方法，
     * 可以将其他常见的类闭包对象（例如{@link java.security.PrivilegedAction}）
     * 转换为{@link Callable}形式，以便提交。
     *
     * @param task 要提交的任务
     * @param <T> 任务结果的类型
     * @return 代表任务待完成的Future对象
     * @throws RejectedExecutionException 如果任务无法被调度执行
     * @throws NullPointerException 如果任务为null
     */
    <T> Future<T> submit(Callable<T> task);

    /**
     * 提交一个Runnable任务用于执行，并返回一个代表该任务的Future对象。
     * 该Future的{@code get}方法将在任务成功完成后返回给定的结果。
     *
     * @param task 要提交的任务
     * @param result 要返回的结果
     * @param <T> 结果的类型
     * @return 一个表示等待完成的任务的Future对象
     * @throws RejectedExecutionException 如果任务无法被调度执行
     * @throws NullPointerException 如果任务为null
     */
    <T> Future<T> submit(Runnable task, T result);

    /**
     * 提交一个Runnable任务用于执行，并返回一个代表该任务的Future对象。
     * 该Future的{@code get}方法在<em>成功</em>完成后将返回{@code null}。
     *
     * @param task 要提交的任务
     * @return 一个表示等待完成的任务的Future对象
     * @throws RejectedExecutionException 如果任务无法被调度执行
     * @throws NullPointerException 如果任务为null
     */
    Future<?> submit(Runnable task);

    /**
     * 执行给定的任务集合，当所有任务都完成时，返回一个持有它们状态和结果的Future列表。
     * 对于返回列表中的每个元素，{@link Future#isDone}都是{@code true}。
     * 注意，一个<em>已完成</em>的任务可能是正常终止，也可能是通过抛出异常终止的。
     * 如果在操作进行过程中修改了给定的集合，则此方法的结果是未定义的。
     *
     * @param tasks 任务集合
     * @param <T> 任务返回值的类型
     * @return 表示任务的Future列表，按照给定任务列表的迭代器产生的相同顺序排列，每个Future都已完成
     * @throws InterruptedException 如果等待时被中断，在这种情况下，未完成的任务将被取消
     * @throws NullPointerException 如果tasks或其任何元素为{@code null}
     * @throws RejectedExecutionException 如果任何任务无法被调度执行
     */
    <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks)
        throws InterruptedException;

    /**
     * 执行给定的任务集合，当所有任务都完成或超时期限到达时（以先发生者为准），返回一个持有它们状态和结果的Future列表。
     * 对于返回列表中的每个元素，{@link Future#isDone}都是{@code true}。
     * 返回时，未完成的任务将被取消。
     * 注意，一个<em>已完成</em>的任务可能是正常终止，也可能是通过抛出异常终止的。
     * 如果在操作进行过程中修改了给定的集合，则此方法的结果是未定义的。
     *
     * @param tasks 任务集合
     * @param timeout 最大等待时间
     * @param unit timeout参数的时间单位
     * @param <T> 任务返回值的类型
     * @return 表示任务的Future列表，按照给定任务列表的迭代器产生的相同顺序排列。
     *         如果操作没有超时，每个任务都会完成。如果超时了，则部分任务可能未完成。
     * @throws InterruptedException 如果等待时被中断，在这种情况下，未完成的任务将被取消
     * @throws NullPointerException 如果tasks、其任何元素或unit为{@code null}
     * @throws RejectedExecutionException 如果任何任务无法被调度执行
     */
    <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks,
                                  long timeout, TimeUnit unit)
        throws InterruptedException;

    /**
     * 执行给定的任务集合，返回其中一个成功完成的任务（即没有抛出异常）的结果（如果有的话）。
     * 在正常或异常返回时，尚未完成的任务将被取消。
     * 如果在操作进行过程中修改了给定的集合，则此方法的结果是未定义的。
     *
     * @param tasks 任务集合
     * @param <T> 任务返回值的类型
     * @return 其中一个任务返回的结果
     * @throws InterruptedException 如果等待时被中断
     * @throws NullPointerException 如果tasks或需要执行的任何任务元素为{@code null}
     * @throws IllegalArgumentException 如果tasks为空
     * @throws ExecutionException 如果没有任务成功完成
     * @throws RejectedExecutionException 如果任务无法被调度执行
     */
    <T> T invokeAny(Collection<? extends Callable<T>> tasks)
        throws InterruptedException, ExecutionException;

    /**
     * 执行给定的任务集合，在给定超时时间到达前，返回其中一个成功完成的任务（即没有抛出异常）的结果（如果有的话）。
     * 在正常或异常返回时，尚未完成的任务将被取消。
     * 如果在操作进行过程中修改了给定的集合，则此方法的结果是未定义的。
     *
     * @param tasks 任务集合
     * @param timeout 最大等待时间
     * @param unit timeout参数的时间单位
     * @param <T> 任务返回值的类型
     * @return 其中一个任务返回的结果
     * @throws InterruptedException 如果等待时被中断
     * @throws NullPointerException 如果tasks、unit或需要执行的任何任务元素为{@code null}
     * @throws TimeoutException 如果在任何任务成功完成前给定的超时时间已过期
     * @throws ExecutionException 如果没有任务成功完成
     * @throws RejectedExecutionException 如果任务无法被调度执行
     */
    <T> T invokeAny(Collection<? extends Callable<T>> tasks,
                    long timeout, TimeUnit unit)
        throws InterruptedException, ExecutionException, TimeoutException;
}
