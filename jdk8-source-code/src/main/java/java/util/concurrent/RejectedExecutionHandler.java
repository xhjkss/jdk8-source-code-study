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
 * 处理无法被 {@link ThreadPoolExecutor} 执行的任务的处理器。
 *
 * @since 1.5
 * @author Doug Lea
 */
public interface RejectedExecutionHandler {

    /**
     * 当 {@link ThreadPoolExecutor} 无法接受任务时可能被调用的方法。
     * 这种情况可能发生在没有更多的线程或队列槽可用，因为它们的边界已被超出，或者因为执行器已关闭。
     *
     * <p>在没有其他选择的情况下，该方法可能会抛出非检查异常{@link RejectedExecutionException}，该异常将传递给 {@code execute} 的调用者。
     *
     * @param r 请求执行的可运行任务
     * @param executor 尝试执行此任务的执行器
     * @throws RejectedExecutionException 如果没有补救措施
     */
    void rejectedExecution(Runnable r, ThreadPoolExecutor executor);
}
