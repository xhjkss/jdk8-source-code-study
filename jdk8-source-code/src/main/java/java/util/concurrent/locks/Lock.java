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

/**
 * {@code Lock} 实现提供了比使用 {@code synchronized} 方法和语句更为广泛的锁定操作。
 * 它们允许更灵活的结构化，可能具有完全不同的特性，并且可能支持多个关联的{@link Condition} 对象。
 *
 * <p>锁是一种用于控制多线程对共享资源访问的工具。
 * 通常，锁提供对共享资源的独占访问：
 * 一次只有一个线程可以获取锁，并且所有对共享资源的访问都需要先获取锁。
 * 然而，某些锁可能允许对共享资源的并发访问，例如 {@link ReadWriteLock} 的读锁。
 *
 * <p>{@code synchronized} 方法或语句的使用提供了对与每个对象相关联的隐式监视器锁的访问，
 * 但强制所有锁的获取和释放以块结构方式发生：
 * 当获取多个锁时，必须以相反的顺序释放它们，且所有锁必须在获取它们的同一词法作用域中释放。
 *
 * <p>虽然 {@code synchronized} 方法和语句的作用域机制使得使用监视器锁编程变得更加容易，
 * 并有助于避免许多涉及锁的常见编程错误，但有些情况下您需要以更灵活的方式使用锁。
 * 例如，某些用于遍历并发访问的数据结构的算法需要使用"hand-over-hand"或"链式锁定"：
 * 您获取节点A的锁，然后获取节点B的锁，然后释放A并获取C，
 * 然后释放B并获取D，依此类推。{@code Lock} 接口的实现通过允许在不同作用域中获取和释放锁，
 * 以及允许以任何顺序获取和释放多个锁，从而使得使用此类技术成为可能。
 *
 * <p>随着这种增加的灵活性而来的是额外的责任。块结构锁定的缺失移除了
 * {@code synchronized} 方法和语句中自动释放锁的机制。在大多数情况下，应该使用以下习惯用法：
 *
 *  <pre> {@code
 * Lock l = ...;
 * l.lock();
 * try {
 *   // 访问由此锁保护的资源
 * } finally {
 *   l.unlock();
 * }}</pre>
 *
 * 当锁定和解锁发生在不同的作用域时，必须注意确保在持有锁时执行的所有代码都受到try-finally或try-catch的保护，以确保在必要时释放锁。
 *
 * <p>{@code Lock} 实现通过提供非阻塞尝试获取锁 ({@link #tryLock()})、可中断的尝试获取锁 ({@link #lockInterruptibly})、
 * 以及可超时的尝试获取锁({@link #tryLock(long, TimeUnit)})，提供了超过使用 {@code synchronized} 方法和语句的附加功能。
 *
 * <p>{@code Lock} 类还可以提供与隐式监视器锁完全不同的行为和语义，
 * 例如保证顺序、非重入使用或死锁检测。如果一个实现提供这种专门的语义，
 * 那么实现必须记录这些语义。
 *
 * <p>请注意，{@code Lock} 实例只是普通对象，它们自身可以用作 {@code synchronized} 语句中的目标。
 * 获取 {@code Lock} 实例的监视器锁与调用该实例的任何 {@link #lock} 方法之间没有指定的关系。
 * 建议为避免混淆，除了在它们自己的实现中外，永远不要以这种方式使用 {@code Lock} 实例。
 *
 * <p>除非另有说明，否则为任何参数传递 {@code null} 值将导致抛出 {@link NullPointerException}。
 *
 * <h3>内存同步</h3>
 *
 * <p>所有 {@code Lock} 实现<em>必须</em>强制执行与内置监视器锁提供的相同的内存同步语义，
 * 如<a href="https://docs.oracle.com/javase/specs/jls/se7/html/jls-17.html#jls-17.4">
 * Java语言规范（17.4 内存模型）</a>中所述：
 * <ul>
 * <li>成功的 {@code lock} 操作与成功的 <em>Lock</em> 操作具有相同的内存同步效果。
 * <li>成功的 {@code unlock} 操作与成功的 <em>Unlock</em> 操作具有相同的内存同步效果。
 * </ul>
 *
 * 不成功的锁定和解锁操作，以及重入锁定/解锁操作，不需要任何内存同步效果。
 *
 * <h3>实现考虑因素</h3>
 *
 * <p>三种形式的锁获取（可中断、不可中断和定时）可能在其性能特性、排序保证或其他实现质量上有所不同。
 * 此外，中断<em>正在进行的</em>锁获取的能力在给定的 {@code Lock} 类中可能不可用。
 * 因此，实现不需要为所有三种形式的锁获取定义完全相同的保证或语义，也不需要支持中断正在进行的锁获取。
 * 实现需要清楚地记录每种锁定方法提供的语义和保证。
 * 它还必须遵循本接口中定义的中断语义，在支持锁获取中断的范围内：这可能是完全的，或者仅在方法入口处。
 *
 * <p>由于中断通常意味着取消，并且对中断的检查通常不频繁，因此实现可以倾向于对中断做出响应而不是正常的方法返回。
 * 即使可以证明中断发生在另一个动作可能已解除线程阻塞之后，这也是正确的。实现应该记录此行为。
 *
 * @see ReentrantLock
 * @see Condition
 * @see ReadWriteLock
 *
 * @since 1.5
 * @author Doug Lea
 */
public interface Lock {

    /**
     * 获取锁。
     *
     * <p>如果锁不可用，则当前线程将在线程调度中被禁用，并处于休眠状态，直到获取到锁为止。
     *
     * <p><b>实现考虑因素</b>
     *
     * <p>{@code Lock} 的实现可能能够检测出锁的错误使用，例如会导致死锁的调用，并在这种情况下可能抛出（非检查型）异常。
     * 这些情况和异常类型必须由该 {@code Lock} 实现记录。
     */
    void lock();

    /**
     * 获取锁，除非当前线程是{@linkplain Thread#interrupt 被中断的}。
     *
     * <p>如果锁可用，则获取锁并立即返回。
     *
     * <p>如果锁不可用，则当前线程在线程调度中被禁用，并处于休眠状态，直到发生以下两种情况之一：
     *
     * <ul>
     * <li>锁被当前线程获取；或者
     * <li>其他线程{@linkplain Thread#interrupt 中断}当前线程，且支持对锁获取过程进行中断。
     * </ul>
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置中断状态；或者
     * <li>在获取锁时{@linkplain Thread#interrupt 被中断}，且支持对锁获取过程进行中断，
     * </ul>
     * 则抛出{@link InterruptedException}，并清除当前线程的中断状态。
     *
     * <p><b>实现考虑因素</b>
     *
     * <p>在某些实现中，中断锁获取的能力可能不可行，即使可行也可能是一个开销较大的操作。
     * 程序员应该意识到这种情况。实现应该在文档中说明这种情况。
     *
     * <p>实现可以倾向于响应中断而不是正常的方法返回。
     *
     * <p>{@code Lock}的实现可能能够检测锁的错误使用，例如可能导致死锁的调用，
     * 并可能在这种情况下抛出（非检查型）异常。具体情况和异常类型必须由该{@code Lock}实现在文档中说明。
     *
     * @throws InterruptedException 如果当前线程在获取锁时被中断（且支持对锁获取过程进行中断）
     */
    void lockInterruptibly() throws InterruptedException;

    /**
     * 仅当调用时锁是空闲的才获取该锁。
     *
     * <p>如果锁可用，则获取锁并立即返回值 {@code true}。
     * 如果锁不可用，则此方法将立即返回值 {@code false}。
     *
     * <p>此方法的典型使用习惯是：
     *  <pre> {@code
     * Lock lock = ...;
     * if (lock.tryLock()) {
     *   try {
     *     // 操作受保护的状态
     *   } finally {
     *     lock.unlock();
     *   }
     * } else {
     *   // 执行替代操作
     * }}</pre>
     *
     * 这种用法确保如果获取了锁就会解锁，如果没有获取锁则不会尝试解锁。
     *
     * @return {@code true} 如果获取了锁，否则返回 {@code false}
     */
    boolean tryLock();

    /**
     * 如果锁在给定的等待时间内是空闲的且当前线程未被{@linkplain Thread#interrupt 中断}，则获取该锁。
     *
     * <p>如果锁可用，此方法将立即返回值 {@code true}。
     * 如果锁不可用，则当前线程将在线程调度中被禁用并处于休眠状态，直到发生以下三种情况之一：
     * <ul>
     * <li>锁被当前线程获取；或者
     * <li>其他线程 {@linkplain Thread#interrupt 中断}当前线程，且支持对锁获取过程进行中断；或者
     * <li>指定的等待时间已过
     * </ul>
     *
     * <p>如果获取到锁，则返回值 {@code true}。
     *
     * <p>如果当前线程：
     * <ul>
     * <li>在进入此方法时已设置中断状态；或者
     * <li>在获取锁时 {@linkplain Thread#interrupt 被中断}，且支持对锁获取过程进行中断，
     * </ul>
     * 则抛出 {@link InterruptedException}，并清除当前线程的中断状态。
     *
     * <p>如果指定的等待时间已过，则返回值 {@code false}。
     * 如果时间小于或等于零，则该方法根本不会等待。
     *
     * <p><b>实现考虑因素</b>
     *
     * <p>在某些实现中，中断锁获取的能力可能不可行，即使可行也可能是一个开销较大的操作。
     * 程序员应该意识到这种情况。实现应该在文档中说明这种情况。
     *
     * <p>实现可以倾向于响应中断而不是正常的方法返回，或者报告超时。
     *
     * <p>{@code Lock}的实现可能能够检测锁的错误使用，例如可能导致死锁的调用，并可能在这种情况下抛出（非检查型）异常。
     * 具体情况和异常类型必须由该{@code Lock}实现在文档中说明。
     *
     * @param time 等待锁的最长时间
     * @param unit {@code time}参数的时间单位
     * @return {@code true}如果获取了锁，{@code false}如果在获取锁之前等待时间已过
     *
     * @throws InterruptedException 如果当前线程在获取锁时被中断（且支持对锁获取过程进行中断）
     */
    boolean tryLock(long time, TimeUnit unit) throws InterruptedException;

    /**
     * 释放锁。
     *
     * <p><b>实现考虑因素</b>
     *
     * <p>{@code Lock} 实现通常会对哪个线程可以释放锁施加限制（通常只有锁的持有者才能释放它），
     * 并且在违反限制时可能会抛出（非检查型）异常。
     * 任何限制和异常类型必须由该 {@code Lock} 实现记录。
     */
    void unlock();

    /**
     * 返回绑定到此 {@code Lock} 实例的新 {@link Condition} 实例。
     *
     * <p>在等待条件之前，当前线程必须持有锁。
     * 调用 {@link Condition#await()} 将在等待之前原子性地释放锁，并在等待返回之前重新获取锁。
     *
     * <p><b>实现考虑因素</b>
     *
     * <p>{@link Condition} 实例的确切操作取决于{@code Lock} 实现，并且必须由该实现进行文档说明。
     *
     * @return 用于此 {@code Lock} 实例的新 {@link Condition} 实例
     * @throws UnsupportedOperationException 如果此 {@code Lock}实现不支持条件
     */
    Condition newCondition();
}
