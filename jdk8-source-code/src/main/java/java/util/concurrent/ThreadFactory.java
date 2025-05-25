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
 * 按需创建新线程的对象。
 * 使用线程工厂消除了对{@link Thread#Thread(Runnable) new Thread}的硬编码调用，
 * 使应用程序能够使用特殊的线程子类、优先级等。
 *
 * <p>
 * 这个接口最简单的实现就是：
 *  <pre> {@code
 * class SimpleThreadFactory implements ThreadFactory {
 *   public Thread newThread(Runnable r) {
 *     return new Thread(r);
 *   }
 * }}</pre>
 *
 * {@link Executors#defaultThreadFactory}方法提供了一个更有用的简单实现，它在返回线程之前将创建的线程上下文设置为已知值。
 * @since 1.5
 * @author Doug Lea
 */
public interface ThreadFactory {

    /**
     * 构造一个新的{@code Thread}。
     * 实现类可能会初始化优先级、名称、守护线程状态、{@code ThreadGroup}等。
     *
     * @param r 由新线程实例执行的runnable
     * @return 构造的线程，如果创建线程的请求被拒绝则返回{@code null}
     */
    Thread newThread(Runnable r);
}
