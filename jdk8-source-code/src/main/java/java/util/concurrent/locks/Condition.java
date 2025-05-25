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
import java.util.Date;

/**
 * {@code Condition}将{@code Object}监视器方法（{@link Object#wait() wait}、
 * {@link Object#notify notify}和{@link Object#notifyAll notifyAll}）分解为独立的对象，
 * 通过与任意{@link Lock}实现结合使用，实现了每个对象具有多个等待集的效果。
 * 正如{@code Lock}替代了{@code synchronized}方法和语句的使用，
 * {@code Condition}替代了Object监视器方法的使用。
 *
 * <p>条件（也称为<em>条件队列</em>或<em>条件变量</em>）提供了一种机制，
 * 使一个线程可以暂停执行（"等待"），直到被另一个线程通知某种状态条件可能现在为真。
 * 由于对这种共享状态信息的访问发生在不同的线程中，它必须受到保护，因此某种形式的锁与条件相关联。
 * 等待条件提供的关键特性是它<em>原子性地</em>释放关联的锁并挂起当前线程，就像{@code Object.wait}一样。
 *
 * <p>{@code Condition}实例与锁有着内在的绑定关系。
 * 要为特定的{@link Lock}实例获取{@code Condition}实例，
 * 请使用其{@link Lock#newCondition newCondition()}方法。
 *
 * <p>例如，假设我们有一个支持{@code put}和{@code take}方法的有界缓冲区。
 * 如果在空缓冲区上尝试{@code take}操作，则线程将阻塞直到有项目可用；
 * 如果在满缓冲区上尝试{@code put}操作，则线程将阻塞直到有空间可用。
 * 我们希望将等待{@code put}的线程和等待{@code take}的线程保持在独立的等待集中，
 * 这样当缓冲区中有项目或空间可用时，我们可以只通知单个线程的优化。
 * 这可以通过使用两个{@link Condition}实例来实现。
 * <pre>{@code
 * class BoundedBuffer {
 *   <b>final Lock lock = new ReentrantLock();</b>
 *   final Condition notFull  = <b>lock.newCondition(); </b>
 *   final Condition notEmpty = <b>lock.newCondition(); </b>
 *
 *   final Object[] items = new Object[100];
 *   int putptr, takeptr, count;
 *
 *   public void put(Object x) throws InterruptedException {
 *     <b>lock.lock();
 *     try {</b>
 *       while (count == items.length)
 *         <b>notFull.await();</b>
 *       items[putptr] = x;
 *       if (++putptr == items.length) putptr = 0;
 *       ++count;
 *       <b>notEmpty.signal();</b>
 *     <b>} finally {
 *       lock.unlock();
 *     }</b>
 *   }
 *
 *   public Object take() throws InterruptedException {
 *     <b>lock.lock();
 *     try {</b>
 *       while (count == 0)
 *         <b>notEmpty.await();</b>
 *       Object x = items[takeptr];
 *       if (++takeptr == items.length) takeptr = 0;
 *       --count;
 *       <b>notFull.signal();</b>
 *       return x;
 *     <b>} finally {
 *       lock.unlock();
 *     }</b>
 *   }
 * }}
 * </pre>
 *
 * （{@link java.util.concurrent.ArrayBlockingQueue}类提供了这一功能，因此没有理由实现这个示例用法类。）
 *
 * <p>{@code Condition}的实现可以提供与{@code Object}监视器方法不同的行为和语义，
 * 例如通知的保证顺序，或者在执行通知时不需要持有锁。
 * 如果实现提供了这种特殊的语义，则实现必须记录这些语义。
 *
 * <p>请注意，{@code Condition}实例只是普通对象，可以在{@code synchronized}语句中作为目标使用，
 * 也可以调用它们自己的监视器{@link Object#wait wait}和{@link Object#notify notification}方法。
 * 获取{@code Condition}实例的监视器锁或使用其监视器方法，
 * 与获取与该{@code Condition}关联的{@link Lock}或使用其{@linkplain #await 等待}和{@linkplain #signal 信号}方法没有特定的关系。
 * 建议为避免混淆，永远不要以这种方式使用{@code Condition}实例，除非可能在它们自己的实现中。
 *
 * <p>除非另有说明，为任何参数传递{@code null}值将导致抛出{@link NullPointerException}。
 *
 * <h3>实现考虑</h3>
 *
 * <p>当等待{@code Condition}时，允许出现"<em>虚假唤醒</em>"，这通常是对底层平台语义的让步。
 * 这对大多数应用程序几乎没有实际影响，因为{@code Condition}应该始终在循环中等待，测试所等待的状态谓词。
 * 实现可以自由地消除虚假唤醒的可能性，但建议应用程序程序员始终假设它们可能发生，因此始终在循环中等待。
 *
 * <p>条件等待的三种形式（可中断、不可中断和定时）在某些平台上的实现难易程度和性能特性可能有所不同。
 * 特别是，提供这些特性并维持特定语义（如顺序保证）可能很困难。
 * 此外，在所有平台上实现中断线程实际挂起的能力可能并不总是可行的。
 *
 * <p>因此，实现不需要为所有三种等待形式定义完全相同的保证或语义，也不需要支持实际线程挂起的中断。
 *
 * <p>实现需要清楚地记录每种等待方法提供的语义和保证，当实现确实支持线程挂起的中断时，它必须遵守本接口中定义的中断语义。
 *
 * <p>由于中断通常意味着取消，并且对中断的检查通常不频繁，实现可以优先响应中断而非正常方法返回。
 * 即使可以证明中断发生在可能已解除线程阻塞的另一个操作之后，这也是正确的。实现应该记录这种行为。
 *
 * @since 1.5
 * @author Doug Lea
 */
public interface Condition {

    /**
     * 导致当前线程等待，直到它被通知或者被{@linkplain Thread#interrupt 中断}。
     *
     * <p>与此{@code Condition}关联的锁会被原子性地释放，当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下四种情况之一：
     * <ul>
     * <li>其他某个线程为此{@code Condition}调用{@link #signal}方法，而当前线程恰好被选为要唤醒的线程；或者
     * <li>其他某个线程为此{@code Condition}调用{@link #signalAll}方法；或者
     * <li>其他某个线程{@linkplain Thread#interrupt 中断}当前线程，且支持中断线程挂起；或者
     * <li>发生&quot;<em>虚假唤醒</em>&quot;。
     * </ul>
     *
     * <p>在所有情况下，在此方法能够返回之前，当前线程必须重新获取与此条件关联的锁。
     * 当线程返回时，<em>保证</em>持有此锁。
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或者
     * <li>在等待时{@linkplain Thread#interrupt 被中断}，且支持中断线程挂起，
     * </ul>
     * 则抛出{@link InterruptedException}，并且清除当前线程的中断状态。
     * 在第一种情况下，是否在释放锁之前进行中断测试未作规定。
     *
     * <p><b>实现注意事项</b>
     *
     * <p>假定当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 由实现来确定是否是这种情况，如果不是，如何响应。
     * 通常，将抛出异常（例如{@link IllegalMonitorStateException}），实现必须记录这一事实。
     *
     * <p>实现可以优先响应中断而不是对信号的正常方法返回。
     * 在这种情况下，实现必须确保信号被重定向到另一个等待的线程（如果有的话）。
     *
     * @throws InterruptedException 如果当前线程被中断（且支持中断线程挂起）
     */
    void await() throws InterruptedException;

    /**
     * 导致当前线程等待，直到它被通知。
     *
     * <p>与此条件关联的锁会被原子性地释放，当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下三种情况之一：
     * <ul>
     * <li>其他某个线程为此{@code Condition}调用{@link #signal}方法，而当前线程恰好被选为要唤醒的线程；或者
     * <li>其他某个线程为此{@code Condition}调用{@link #signalAll}方法；或者
     * <li>发生&quot;<em>虚假唤醒</em>&quot;。
     * </ul>
     *
     * <p>在所有情况下，在此方法能够返回之前，当前线程必须重新获取与此条件关联的锁。
     * 当线程返回时，<em>保证</em>持有此锁。
     *
     * <p>如果当前线程的中断状态在进入此方法时已设置，或者在等待时{@linkplain Thread#interrupt 被中断}，它将继续等待直到被通知。
     * 当它最终从此方法返回时，其中断状态仍将保持设置状态。
     *
     * <p><b>实现注意事项</b>
     *
     * <p>假定当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 由实现来确定是否是这种情况，如果不是，如何响应。
     * 通常，将抛出异常（例如{@link IllegalMonitorStateException}），实现必须记录这一事实。
     */
    void awaitUninterruptibly();

    /**
     * 导致当前线程等待，直到它被通知、被中断或指定的等待时间过去。
     *
     * <p>与此条件关联的锁会被原子性地释放，当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下五种情况之一：
     * <ul>
     * <li>其他某个线程为此{@code Condition}调用{@link #signal}方法，而当前线程恰好被选为要唤醒的线程；或者
     * <li>其他某个线程为此{@code Condition}调用{@link #signalAll}方法；或者
     * <li>其他某个线程{@linkplain Thread#interrupt 中断}当前线程，且支持中断线程挂起；或者
     * <li>指定的等待时间已过；或者
     * <li>发生&quot;<em>虚假唤醒</em>&quot;。
     * </ul>
     *
     * <p>在所有情况下，在此方法能够返回之前，当前线程必须重新获取与此条件关联的锁。
     * 当线程返回时，<em>保证</em>持有此锁。
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或者
     * <li>在等待时{@linkplain Thread#interrupt 被中断}，且支持中断线程挂起，
     * </ul>
     * 则抛出{@link InterruptedException}，并且清除当前线程的中断状态。
     * 在第一种情况下，是否在释放锁之前进行中断测试未作规定。
     *
     * <p>此方法返回一个估计值，表示给定的{@code nanosTimeout}值减去返回时已经等待的时间的纳秒数，或者如果已超时，则返回小于或等于零的值。
     * 此值可用于确定在等待返回但等待的条件仍然不成立的情况下是否以及如何重新等待。此方法的典型用法如下所示：
     *
     *  <pre> {@code
     * boolean aMethod(long timeout, TimeUnit unit) {
     *   long nanos = unit.toNanos(timeout);
     *   lock.lock();
     *   try {
     *     while (!conditionBeingWaitedFor()) {
     *       if (nanos <= 0L)
     *         return false;
     *       nanos = theCondition.awaitNanos(nanos);
     *     }
     *     // ...
     *   } finally {
     *     lock.unlock();
     *   }
     * }}</pre>
     *
     * <p>设计说明：此方法需要纳秒参数，以避免在报告剩余时间时出现截断错误。
     * 这种精度损失会使程序员难以确保在重新等待发生时，总等待时间不会系统性地比指定的时间短。
     *
     * <p><b>实现注意事项</b>
     *
     * <p>假定当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 由实现来确定是否是这种情况，如果不是，如何响应。
     * 通常，将抛出异常（例如{@link IllegalMonitorStateException}），实现必须记录这一事实。
     *
     * <p>实现可以优先响应中断而非对信号的正常方法返回，或指示指定的等待时间已过。
     * 在任一情况下，实现必须确保信号被重定向到另一个等待的线程（如果有的话）。
     *
     * @param nanosTimeout 最大等待时间，以纳秒为单位
     * @return 返回时 {@code nanosTimeout} 值减去已用等待时间的估计值。
     *         正值可用作此方法的后续调用的参数，以完成所需时间的等待。
     *         小于或等于零的值表示不剩余时间。
     * @throws InterruptedException 如果当前线程被中断（且支持中断线程挂起）
     */
    long awaitNanos(long nanosTimeout) throws InterruptedException;

    /**
     * 导致当前线程等待，直到它被通知、被中断或指定的等待时间过去。
     * 此方法在行为上等同于：<pre> {@code awaitNanos(unit.toNanos(time)) > 0}</pre>
     *
     * @param time 最大等待时间
     * @param unit {@code time}参数的时间单位
     * @return {@code false} 如果等待时间在方法返回前可检测到已经过去，否则返回 {@code true}
     * @throws InterruptedException 如果当前线程被中断（且支持中断线程挂起）
     */
    boolean await(long time, TimeUnit unit) throws InterruptedException;

    /**
     * 导致当前线程等待，直到它被通知、被中断或指定的截止时间已过。
     *
     * <p>与此条件关联的锁会被原子性地释放，当前线程将被禁用以进行线程调度，并处于休眠状态，直到发生以下五种情况之一：
     * <ul>
     * <li>其他某个线程为此{@code Condition}调用{@link #signal}方法，而当前线程恰好被选为要唤醒的线程；或者
     * <li>其他某个线程为此{@code Condition}调用{@link #signalAll}方法；或者
     * <li>其他某个线程{@linkplain Thread#interrupt 中断}当前线程，且支持中断线程挂起；或者
     * <li>指定的截止时间已过；或者
     * <li>发生&quot;<em>虚假唤醒</em>&quot;。
     * </ul>
     *
     * <p>在所有情况下，在此方法能够返回之前，当前线程必须重新获取与此条件关联的锁。
     * 当线程返回时，<em>保证</em>持有此锁。
     *
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置其中断状态；或者
     * <li>在等待时{@linkplain Thread#interrupt 被中断}，且支持中断线程挂起，
     * </ul>
     * 则抛出{@link InterruptedException}，并且清除当前线程的中断状态。
     * 在第一种情况下，是否在释放锁之前进行中断测试未作规定。
     *
     *
     * <p>返回值表示截止时间是否已过，这可以按如下方式使用：
     *  <pre> {@code
     * boolean aMethod(Date deadline) {
     *   boolean stillWaiting = true;
     *   lock.lock();
     *   try {
     *     while (!conditionBeingWaitedFor()) {
     *       if (!stillWaiting)
     *         return false;
     *       stillWaiting = theCondition.awaitUntil(deadline);
     *     }
     *     // ...
     *   } finally {
     *     lock.unlock();
     *   }
     * }}</pre>
     *
     * <p><b>实现注意事项</b>
     *
     * <p>假定当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 由实现来确定是否是这种情况，如果不是，如何响应。
     * 通常，将抛出异常（例如{@link IllegalMonitorStateException}），实现必须记录这一事实。
     *
     * <p>实现可以优先响应中断而非对信号的正常方法返回，或者指示已超过指定的截止时间。
     * 在任一情况下，实现必须确保信号被重定向到另一个等待的线程（如果有的话）。
     *
     * @param deadline 等待的截止时间
     * @return {@code false} 如果在返回时截止时间已过，否则返回 {@code true}
     * @throws InterruptedException 如果当前线程被中断（且支持中断线程挂起）
     */
    boolean awaitUntil(Date deadline) throws InterruptedException;

    /**
     * 唤醒一个等待的线程。
     *
     * <p>如果有任何线程在此条件上等待，则选择一个线程唤醒。
     * 该线程必须在从{@code await}返回之前重新获取锁。
     *
     * <p><b>实现注意事项</b>
     *
     * <p>实现可能（通常确实）要求当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 实现必须记录此前置条件以及在未持有锁时所采取的任何操作。
     * 通常，将抛出异常，例如{@link IllegalMonitorStateException}。
     */
    void signal();

    /**
     * 唤醒所有等待的线程。
     *
     * <p>如果有任何线程在此条件上等待，则它们都将被唤醒。
     * 每个线程必须在能够从{@code await}返回之前重新获取锁。
     *
     * <p><b>实现注意事项</b>
     *
     * <p>实现可能（通常确实）要求当前线程在调用此方法时持有与此{@code Condition}关联的锁。
     * 实现必须记录此前置条件以及在未持有锁时所采取的任何操作。
     * 通常，将抛出异常，例如{@link IllegalMonitorStateException}。
     */
    void signalAll();
}
