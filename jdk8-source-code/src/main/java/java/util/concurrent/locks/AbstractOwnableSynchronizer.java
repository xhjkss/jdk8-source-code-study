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

/**
 * 一个可以被线程独占的同步器。此
 * 类为创建锁和相关同步器提供了基础，
 * 这些同步器可能涉及所有权的概念。
 * {@code AbstractOwnableSynchronizer}类本身并不管理或
 * 使用这些信息。然而，子类和工具可以使用
 * 适当维护的值来帮助控制和监视访问
 * 并提供诊断功能。
 *
 * @since 1.6
 * @author Doug Lea
 */
public abstract class AbstractOwnableSynchronizer
    implements java.io.Serializable {

    /** 尽管所有字段都是瞬态的，仍然使用序列化ID。 */
    private static final long serialVersionUID = 3737899427754241961L;

    /**
     * 供子类使用的空构造函数。
     */
    protected AbstractOwnableSynchronizer() { }

    /**
     * 当前拥有独占模式同步的线程。
     */
    private transient Thread exclusiveOwnerThread;

    /**
     * 设置当前拥有独占访问权的线程。
     * {@code null}参数表示没有线程拥有访问权。
     * 此方法不强制任何同步或
     * {@code volatile}字段访问。
     * @param thread 所有者线程
     */
    protected final void setExclusiveOwnerThread(Thread thread) {
        exclusiveOwnerThread = thread;
    }

    /**
     * 返回最后一次通过{@code setExclusiveOwnerThread}设置的线程，
     * 如果从未设置则返回{@code null}。此方法不强制任何
     * 同步或{@code volatile}字段访问。
     * @return 所有者线程
     */
    protected final Thread getExclusiveOwnerThread() {
        return exclusiveOwnerThread;
    }
}
