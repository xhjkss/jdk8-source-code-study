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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import sun.misc.Unsafe;

/**
 * 提供一个框架，用于实现基于先进先出(FIFO)等待队列的阻塞锁和相关同步器(信号量、事件等)。
 * 这个类旨在为大多数依靠单个原子{@code int}值表示状态的同步器提供有用的基础。子类必须定义改变这个状态的受保护方法，并且定义该状态在对象被获取或释放方面的含义。
 * 在此基础上，本类中的其他方法负责所有的排队和阻塞机制。
 * 子类可以维护其他状态字段，但只有使用方法{@link #getState}、{@link #setState}和{@link #compareAndSetState}进行原子更新的{@code int}值会被跟踪以实现同步。
 *
 * <p>子类应定义为非公开的内部辅助类，用于实现其封闭类的同步属性。
 * 类{@code AbstractQueuedSynchronizer}不实现任何同步接口。
 * 相反，它定义了如{@link #acquireInterruptibly}等方法，这些方法可以被具体的锁和相关同步器适当调用，以实现它们的公共方法。
 *
 * <p>这个类支持独占模式和共享模式中的一种或两种。
 * 当以独占模式获取时，其他线程的获取尝试将不能成功。多线程以共享模式获取可能（但不一定）会成功。
 * 这个类不"理解"这些差异，除了在机械意义上，当共享模式获取成功时，下一个等待的线程（如果存在）还必须确定它是否也能获取。
 * 不同模式下等待的线程共享同一个FIFO队列。
 * 通常，实现子类只支持这些模式中的一种，但两者都可以发挥作用，例如在{@link ReadWriteLock}中。
 * 只支持独占或只支持共享模式的子类不需要定义支持未使用模式的方法。
 *
 * <p>这个类定义了一个嵌套的{@link ConditionObject}类，它可以被支持独占模式的子类用作{@link Condition}实现，
 * 其中方法{@link #isHeldExclusively}报告相对于当前线程是否独占地持有同步，方法{@link #release}与当前{@link #getState}值一起调用完全释放此对象，
 * 并且{@link #acquire}给定这个保存的状态值，最终将此对象恢复到其先前获取的状态。
 * 没有其他{@code AbstractQueuedSynchronizer}方法会创建这样的条件，因此如果不能满足这个约束，请不要使用它。
 * {@link ConditionObject}的行为当然取决于其同步器实现的语义。
 *
 * <p>本类为内部队列提供检查、检测和监控方法，也为条件对象提供类似方法。
 * 这些可以按需导出到使用{@code AbstractQueuedSynchronizer}作为其同步机制的类中。
 *
 * <p>序列化这个类时只存储维护状态的底层原子整数，因此反序列化的对象有空的线程队列。需要序列化的典型子类将定义一个{@code readObject}方法，在反序列化时将其恢复到已知的初始状态。
 *
 * <h3>使用</h3>
 *
 * <p>TODO:要使用此类作为同步器的基础，请根据需要重新定义以下方法，通过使用{@link #getState}、{@link #setState}和/或{@link #compareAndSetState}检查和/或修改同步状态：
 *
 * <ul>
 * <li> {@link #tryAcquire}
 * <li> {@link #tryRelease}
 * <li> {@link #tryAcquireShared}
 * <li> {@link #tryReleaseShared}
 * <li> {@link #isHeldExclusively}
 * </ul>
 *
 * 这些方法中的每一个默认都会抛出{@link UnsupportedOperationException}。
 * 这些方法的实现必须内部线程安全，并且通常应该简短且不阻塞。
 * 定义这些方法是使用此类的<em>唯一</em>支持方法。所有其他方法都声明为{@code final}，因为它们不能独立变化。
 *
 * <p>您可能还会发现从{@link AbstractOwnableSynchronizer}继承的方法对跟踪拥有独占同步器的线程很有用。
 * 建议您使用它们 - 这使得监控和诊断工具能够帮助用户确定哪些线程持有锁。
 *
 * <p>尽管此类基于内部FIFO队列，但它不会自动执行FIFO获取策略。
 * 独占同步的核心形式为：
 *
 * <pre>
 * 获取：
 *     while (!tryAcquire(arg)) {
 *        <em>如果线程尚未排队则将其排队</em>;
 *        <em>可能阻塞当前线程</em>;
 *     }
 *
 * 释放：
 *     if (tryRelease(arg))
 *        <em>解除第一个排队线程的阻塞</em>;
 * </pre>
 *
 * (共享模式类似但可能涉及级联信号。)
 *
 * <p id="barging">由于获取中的检查在入队之前被调用，一个新获取的线程可能会在已阻塞和排队的线程之前<em>闯入(barge)</em>。
 * 然而，如果需要，您可以定义{@code tryAcquire}和/或{@code tryAcquireShared}，通过内部调用一个或多个检查方法来禁用闯入，从而提供<em>公平</em>的FIFO获取顺序。
 * 特别是，大多数公平同步器可以将{@code tryAcquire}定义为在{@link #hasQueuedPredecessors}（一种专门为公平同步器设计的方法）
 * 返回{@code true}时返回{@code false}。其他变化也是可能的。
 *
 * <p>通常，默认的闯入（也称为<em>贪婪</em>、<em>放弃</em>和<em>避免护航</em>）策略的吞吐量和可扩展性最高。
 * 虽然这不能保证公平或无饥饿，但允许较早排队的线程在较晚排队的线程之前重新竞争，并且每次重新竞争对抗新到线程的机会是无偏的。
 * 此外，虽然获取不会以常规意义上"自旋"，但在阻塞前它们可能会执行多次{@code tryAcquire}的调用，穿插着其他计算。
 * 当独占同步仅被短暂持有时，这提供了自旋的大部分好处，而没有在其他情况下的大部分负面影响。
 * 如果需要，您可以通过在获取方法调用前增加"快速路径"检查来增强这一点，可能预先检查{@link #hasContended}和/或{@link #hasQueuedThreads}，只有在同步器可能没有竞争时才这样做。
 *
 * <p>这个类通过专门化其使用范围为可以依赖{@code int}状态、获取和释放参数以及内部FIFO等待队列的同步器，部分提供了高效且可扩展的同步基础。
 * 当这不足以满足需求时，您可以使用{@link java.util.concurrent.atomic 原子}类、您自己定制的{@link java.util.Queue}类和{@link LockSupport}阻塞支持从更底层构建同步器。
 *
 * <h3>使用示例</h3>
 *
 * <p>这是一个非重入互斥锁类，它使用值零表示未锁定状态，值一表示锁定状态。
 * 虽然非重入锁严格来说不需要记录当前拥有线程，但此类仍这样做，以使使用情况更容易监控。它还支持条件并公开了一种检测方法：
 *
 *  <pre> {@code
 * class Mutex implements Lock, java.io.Serializable {
 *
 *   // 我们的内部辅助类
 *   private static class Sync extends AbstractQueuedSynchronizer {
 *     // 报告是否处于锁定状态
 *     protected boolean isHeldExclusively() {
 *       return getState() == 1;
 *     }
 *
 *     // 如果状态为零则获取锁
 *     public boolean tryAcquire(int acquires) {
 *       assert acquires == 1; // 否则未使用
 *       if (compareAndSetState(0, 1)) {
 *         setExclusiveOwnerThread(Thread.currentThread());
 *         return true;
 *       }
 *       return false;
 *     }
 *
 *     // 通过将状态设置为零来释放锁
 *     protected boolean tryRelease(int releases) {
 *       assert releases == 1; // 否则未使用
 *       if (getState() == 0) throw new IllegalMonitorStateException();
 *       setExclusiveOwnerThread(null);
 *       setState(0);
 *       return true;
 *     }
 *
 *     // 提供一个条件
 *     Condition newCondition() { return new ConditionObject(); }
 *
 *     // 正确地反序列化
 *     private void readObject(ObjectInputStream s)
 *         throws IOException, ClassNotFoundException {
 *       s.defaultReadObject();
 *       setState(0); // 重置为未锁定状态
 *     }
 *   }
 *
 *   // 同步对象完成所有艰苦工作。我们只是转发给它。
 *   private final Sync sync = new Sync();
 *
 *   public void lock()                { sync.acquire(1); }
 *   public boolean tryLock()          { return sync.tryAcquire(1); }
 *   public void unlock()              { sync.release(1); }
 *   public Condition newCondition()   { return sync.newCondition(); }
 *   public boolean isLocked()         { return sync.isHeldExclusively(); }
 *   public boolean hasQueuedThreads() { return sync.hasQueuedThreads(); }
 *   public void lockInterruptibly() throws InterruptedException {
 *     sync.acquireInterruptibly(1);
 *   }
 *   public boolean tryLock(long timeout, TimeUnit unit)
 *       throws InterruptedException {
 *     return sync.tryAcquireNanos(1, unit.toNanos(timeout));
 *   }
 * }}</pre>
 *
 * <p>这是一个类似于{@link java.util.concurrent.CountDownLatch CountDownLatch}的锁存器类，只是它只需要单个{@code signal}即可触发。
 * 由于锁存器是非独占的，它使用{@code shared}获取和释放方法。
 *
 *  <pre> {@code
 * class BooleanLatch {
 *
 *   private static class Sync extends AbstractQueuedSynchronizer {
 *     boolean isSignalled() { return getState() != 0; }
 *
 *     protected int tryAcquireShared(int ignore) {
 *       return isSignalled() ? 1 : -1;
 *     }
 *
 *     protected boolean tryReleaseShared(int ignore) {
 *       setState(1);
 *       return true;
 *     }
 *   }
 *
 *   private final Sync sync = new Sync();
 *   public boolean isSignalled() { return sync.isSignalled(); }
 *   public void signal()         { sync.releaseShared(1); }
 *   public void await() throws InterruptedException {
 *     sync.acquireSharedInterruptibly(1);
 *   }
 * }}</pre>
 *
 * @since 1.5
 * @author Doug Lea
 */

/**
 * TODO:
 *  疑问：AQS是一个并发框架，采用了模板方法模式，类修饰符使用了abstract，是一个抽象类，而方法中却没有一个抽象方法(没有被abstract修饰)
 *  原因：
 *      1.AQS是一个框架，其正确使用需要子类实现相关方法才能使用，定义为抽象类是为了让AQS类不能使用new关键字直接实例化对象
 *      2.AQS采用了模板方法模式，有独占模式和共享模式，而有些子类可能只会实现独占模式，而不会实现共享模式，所以这些子类只需重写独占模式的相关方法，而不必重写共享模式的相关方法。如果将相关方法都定义未abstract方法，则子类必须实现所有的方法，这对某些子类来说是不必要的负担。综上，AQS中的方法没有被abstract修饰
 *  参考链接：https://tech.meituan.com/2019/12/05/aqs-theory-and-apply.html
 */
public abstract class AbstractQueuedSynchronizer
    extends AbstractOwnableSynchronizer
    implements java.io.Serializable {

    private static final long serialVersionUID = 7373984972572414691L;

    /**
     * 创建一个新的{@code AbstractQueuedSynchronizer}实例，初始同步状态为零。
     */
    protected AbstractQueuedSynchronizer() { }

    /**
     * 等待队列节点类。
     *
     * <p>等待队列是"CLH"（Craig, Landin和Hagersten）锁队列的一个变种。
     * CLH锁通常用于自旋锁。我们在这里将其用于阻塞同步器，但使用相同的基本策略，即将有关线程的部分控制信息保存在其节点的前驱节点中。
     * 每个节点中的"status"字段用于跟踪线程是否应该阻塞。当节点的前驱释放时，该节点会被通知。
     * 队列中的每个节点都作为一个特定通知样式的监视器，持有单个等待线程。
     * 但status字段并不控制线程是否被授予锁等资源。线程可以尝试获取锁如果它在队列的首部。
     * 但是，处于首部并不保证成功；它只是给予了竞争的权利。因此，当前已释放的竞争线程可能需要重新等待。
     *
     * <p>要入队到CLH锁中，你需要以原子方式将其拼接为新的尾部。
     * 要出队，你只需设置head字段。
     * <pre>
     *      +------+  prev +-----+       +-----+
     * head |      | <---- |     | <---- |     |  tail
     *      +------+       +-----+       +-----+
     * </pre>

     * <p>插入CLH队列只需要对"tail"进行单个原子操作，因此从未入队到入队有一个简单的原子分界点。
     * 类似地，出队仅涉及更新"head"。然而，节点确定其后继者需要更多的工作，部分原因是要处理由于超时和中断可能导致的取消。
     *
     * <p>"prev"链接（在原始CLH锁中未使用）主要用于处理取消。
     * 如果节点被取消，其后继节点（通常）将被重新链接到一个未取消的前驱节点。
     * 关于自旋锁中类似机制的解释，请参阅Scott和Scherer在
     * http://www.cs.rochester.edu/u/scott/synchronization/ 上的论文。
     *
     * <p>我们还使用"next"链接来实现阻塞机制。每个节点中的线程ID保存在其自己的节点中，因此前驱节点通过遍历next链接以确定应唤醒哪个线程。
     * 确定后继节点时必须避免与新入队节点设置它们前驱节点的"next"字段产生竞争。
     * 在必要时，通过从原子更新的"tail"向后检查来解决这个问题，当节点的后继似乎为null时。（或者换句话说，next链接是一种优化，使我们通常不需要向后扫描。）
     *
     * <p>取消操作给基本算法引入了一些保守性。
     * 由于我们必须轮询检查其他节点是否被取消，所以我们可能会错过注意到被取消的节点是在我们前面还是后面。
     * 这个问题通过在取消时始终唤醒后继节点来处理，允许它们稳定在新的前驱节点上，除非我们能够识别出一个未取消的前驱节点将承担这个责任。
     *
     * <p>CLH队列需要一个虚拟头节点才能开始工作。但我们不在构造时创建它们，因为如果从不存在竞争，这将是浪费的努力。
     * 相反，节点是在第一次竞争时构造的，并设置头和尾指针。
     *
     * <p>等待在Condition上的线程使用相同的节点，但使用额外的链接。
     * Condition只需要在简单的（非并发的）链接队列中链接节点，因为它们只在被独占持有时访问。
     * 在await时，节点被插入到条件队列中。
     * 在signal时，节点被转移到主队列。status字段的特殊值用于标记节点在哪个队列上。
     *
     * <p>感谢Dave Dice、Mark Moir、Victor Luchangco、Bill Scherer和
     * Michael Scott，以及JSR-166专家组的成员，在设计这个类时给予的
     * 有益想法、讨论和批评。
     */
    static final class Node {
        /** 标记表示节点正在共享模式下等待 */
        static final Node SHARED = new Node();
        /** 标记表示节点正在独占模式下等待 */
        static final Node EXCLUSIVE = null;

        /** waitStatus值表示线程已取消 */
        static final int CANCELLED =  1;
        /** waitStatus值表示后继节点的线程需要被唤醒 */
        static final int SIGNAL    = -1;
        /** waitStatus值表示线程正在条件上等待 */
        static final int CONDITION = -2;
        /**
         * waitStatus值，用于指示下一个acquireShared操作应该无条件地传播
         */
        static final int PROPAGATE = -3;

        /**
         * 状态字段，仅采用以下值：
         *   SIGNAL:     此节点的后继节点（将）已被阻塞（通过park），
         *               因此当前节点在释放或取消时必须唤醒（unpark）其后继节点。为
         *               避免竞态条件，获取方法必须首先表明它们需要信号，然后重试原子获取操作，最后在失败时才阻塞。
         *   CANCELLED:  此节点因超时或中断而被取消。
         *               节点一旦进入此状态就不会离开。
         *               特别地，带有已取消节点的线程不会再次阻塞。
         *   CONDITION:  此节点当前位于条件队列上。在被转移之前，它不会被用作同步队列节点，转移时状态将设置为0。
         *              （此值的使用与该字段的其他用途无关，但简化了机制。）
         *   PROPAGATE:  共享模式下的释放操作应该传播到其他节点。
         *               这个状态在doReleaseShared方法中设置（仅针对头节点），以确保传播继续进行，即使其他操作已经介入。
         *   0:          以上都不是
         *
         * 这些值按数字排列以简化使用。非负值表示节点不需要发信号。
         * 因此，大多数代码不需要检查特定的值，只需检查符号。
         *
         * 对于普通同步节点，该字段初始化为0；
         * 对于条件节点，初始化为CONDITION。它通过CAS修改（或在可能的情况下，通过无条件的volatile写入）。
         */
        volatile int waitStatus;

        /**
         * 指向当前节点/线程所依赖的前驱节点的链接，用于检查waitStatus。
         * 在入队期间分配，并且仅在出队时将其置为null（为了便于GC）。
         * 此外，当前驱节点被取消时，我们会短路寻找一个未被取消的前驱，这样的前驱节点总是存在，因为头节点永远不会被取消：
         * 一个节点只有在成功获取同步状态后才会成为头节点。
         * 一个被取消的线程永远不会成功获取同步状态，并且一个线程只会取消自己，不会取消其他节点。
         * TODO:同步队列节点使用的属性
         */
        volatile Node prev;

        /**
         * 指向当前节点/线程在释放时需要唤醒的后继节点的链接。
         * 在入队期间分配，在绕过已取消的前驱节点时进行调整，并在出队时将其置为null（为了便于GC）。
         * enq操作直到完成附加操作后才会分配前驱节点的next字段，因此看到null的next字段并不一定意味着该节点位于队列末尾。
         * 然而，如果一个next字段看起来为null，我们可以从尾部开始扫描prev链接以进行二次确认。
         * 被取消节点的next字段会被设置为指向节点自身而不是null，这样可以使isOnSyncQueue方法更容易实现。
         * TODO:同步队列节点使用的属性
         */
        volatile Node next;

        /**
         * 将此节点入队的线程。在构造时初始化，使用后置为null。
         */
        volatile Thread thread;

        /**
         * 指向在条件上等待的下一个节点的链接，或者特殊值SHARED。
         * 因为条件队列只有在持有独占模式时才被访问，所以我们只需要一个简单的链表队列来保存节点，直到它们等待条件。
         * 之后，它们会被转移到队列中以重新获取锁。
         * 并且因为条件只能是独占的，我们通过使用特殊值来指示共享模式，从而节省一个字段。
         * TODO:条件队列(等待队列)节点使用的属性
         */
        Node nextWaiter;

        /**
         * 如果节点在共享模式下等待，则返回true。
         *
         * TODO:
         *  判断节点是否为共享模式，还是独占模式，并没使用waitStatus进行判断，而是使用nextWaiter字段。
         *  在共享模式下，nextWaiter字段被设置为SHARED，而在独占模式下，nextWaiter字段为null。
         */
        final boolean isShared() {
            return nextWaiter == SHARED;
        }

        /**
         * 返回前一个节点，如果为null则抛出NullPointerException。
         * 当确定前驱节点不可能为null时使用。null检查本可以省略，但保留它是为了帮助虚拟机优化。
         *
         * @return 当前节点的前驱节点
         */
        final Node predecessor() throws NullPointerException {
            Node p = prev;
            if (p == null)
                throw new NullPointerException();
            else
                return p;
        }

        Node() {    // 用于建立初始头节点或SHARED标记
        }

        Node(Thread thread, Node mode) {     // 用于addWaiter方法
            this.nextWaiter = mode;
            this.thread = thread;
        }

        Node(Thread thread, int waitStatus) { // 用于Condition的等待队列
            this.waitStatus = waitStatus;
            this.thread = thread;
        }
    }

    /**
     * 等待队列的头节点，采用延迟初始化方式。
     * 除了初始化外，它仅通过setHead方法进行修改。
     * 注意：如果头节点存在，其waitStatus值保证不会是CANCELLED。
     */
    private transient volatile Node head;

    /**
     * 等待队列的尾节点，采用延迟初始化方式。
     * 仅通过enq方法进行修改以添加新的等待节点。
     */
    private transient volatile Node tail;

    /**
     * 同步状态。
     */
    private volatile int state;

    /**
     * 返回同步状态的当前值。
     * 此操作具有{@code volatile}读取的内存语义。
     * @return 当前状态值
     */
    protected final int getState() {
        return state;
    }

    /**
     * 设置同步状态的值。
     * 此操作具有{@code volatile}写入的内存语义。
     * @param newState 新的状态值
     */
    protected final void setState(int newState) {
        state = newState;
    }

    /**
     * 如果当前状态值等于预期值，则以原子方式将同步状态设置为给定的更新值。
     * 此操作具有{@code volatile}读取和写入的内存语义。
     *
     * @param expect 预期值
     * @param update 新值
     * @return {@code true}表示成功。返回false表示实际值不等于预期值。
     */
    protected final boolean compareAndSetState(int expect, int update) {
        // See below for intrinsics setup to support this
        return unsafe.compareAndSwapInt(this, stateOffset, expect, update);
    }

    // Queuing utilities

    /**
     * 自旋比使用定时park更快的纳秒数阈值。一个粗略的估计
     * 就足以提高对非常短超时的响应性。
     */
    static final long spinForTimeoutThreshold = 1000L;

    /**
     * 将节点插入队列，必要时进行初始化。见上方图示。
     * @param node 要插入的节点
     * @return 节点的前驱节点
     */
    private Node enq(final Node node) {
        for (;;) {
            Node t = tail;
            /**
             * TODO:与{@link #addWaiter(Node mode)}方法的区别，这里是先对同步队列尾指针进行判空，为了初始化虚拟头节点；然后才是处理尾指针非空逻辑
             */
            if (t == null) { // Must initialize
                /**
                 * TODO:
                 *  1.使用CAS操作初始化虚拟头节点，这个操作是原子操作，只有一个线程能成功，在初始化虚拟头节点后，需要调整head和tail都指向同一个节点
                 *  2.虚拟头结点初始化完成之后，当前线程还不会退出循环，还并没有进入队列，仍需要不断自旋，尝试通过CAS操作将当前线程入队
                 */
                if (compareAndSetHead(new Node()))
                    tail = head;
            } else {
                node.prev = t;
                /**
                 * TODO:
                 *  1.使用CAS操作设置尾节点，这个操作是原子操作，只有一个线程能成功
                 *  2.因为节点入队不是原子操作，所以会出现短暂的head != tail，此时Tail指向最后一个节点，而且Tail指向Head。
                 */
                if (compareAndSetTail(t, node)) {
                    t.next = node;
                    return t;
                }
            }
        }
    }

    /**
     * 为当前线程创建并入队节点，使用指定的模式。
     *
     * TODO:方法间的调用关系
     *  addWaiter方法，这个方法其实就是把对应的线程以Node的数据结构形式加入到双端队列里，返回的是一个包含该线程的Node。
     *  而这个Node会作为参数，进入到acquireQueued方法中，acquireQueued方法可以对排队中的线程进行“获锁”操作
     *
     * @param mode Node.EXCLUSIVE 表示独占模式，Node.SHARED 表示共享模式
     * @return 新创建的节点
     */
    private Node addWaiter(Node mode) {
        Node node = new Node(Thread.currentThread(), mode);
        // TODO:尝试快速路径的enq方法；失败时回退到完整的enq方法
        Node pred = tail;
        /**
         * TODO:
         *  阅读源码可以发现，下面的if分支对应的代码块内容其实与{@link #enq}方法的内容基本相同，只是在本方法{@link #addWaiter}中没有对同步队列尾指针进行判空操作
         *  与本方法的区别：
         *      1.{@link #enq}方法是先对同步队列尾指针进行判空，为了初始化虚拟头节点；然后才是处理尾指针非空逻辑
         *      2.本方法这里只有对尾指针进行非空操作逻辑，没有对尾指针进行判空操作
         *      3.为了兜底，本方法最后调用了{@link #enq}方法
         *  综述所属，其实本方法完全可以与{@link #enq}方法合并，不用分开来写，在本方法中删除该if分支的代码块内容，直接调用{@link #enq}方法即可
         *  疑问：那为什么要分开来写呢？为啥要这样设计呢？
         *  本方法这样设计的原因：
         *      如果删除该if语句块，只使用{@link #enq}方法，在并发场景下，有且只有一个线程初始化虚拟头节点，其他线程都不会初始化虚拟头节点，而执行{@link #enq}方法时，其他线程都会进行尾指针判空操作，但是不会成功初始化虚拟头节点，导致这个判空操作是多余的
         *      为了避免这种多余的操作，所以本方法单独分开来写了一个if语句块，来处理尾指针非空操作，避免了多余的操作
         *      在jdk9中，该方法的if语句块的代码内容被删除了，直接调用{@link #enq}方法，并在{@link #enq}方法中进行了判断逻辑优化
         */
        if (pred != null) {
            node.prev = pred;
            if (compareAndSetTail(pred, node)) {
                pred.next = node;
                return node;
            }
        }
        enq(node);
        return node;
    }

    /**
     * 设置队列的头节点为给定节点，从而实现出队。仅被acquire方法调用。
     * 同时置空未使用的字段以便于垃圾回收，并避免不必要的信号和遍历。
     *
     * TODO:
     *  1.因为头结点是虚拟头结点，所以在设置头结点时，头结点中不能包含以前的线程信息
     *  2.在将一个包含线程信息的节点设置为头结点时，只会删除线程信息，而不会更改waitStatus的值。因为每个线程节点的唤醒都需要通过虚拟头结点来唤醒，所以头结点中的waitStatus值需要与原来的值保持一致
     *
     * @param node 要设置的节点
     */
    private void setHead(Node node) {
        head = node;
        node.thread = null;
        node.prev = null;
    }

    /**
     * 唤醒节点的后继节点（如果存在的话）。
     *
     * TODO:注意!!!该方法是唤醒当前节点的后继节点对应的线程，而不是当前节点本身对应的线程。
     *
     * @param node 当前节点
     */
    private void unparkSuccessor(Node node) {
        /*
         * 如果状态为负数（即可能需要信号），则尝试清除以准备发送信号。
         * 即使这失败或等待线程改变了状态也没关系。
         */
        int ws = node.waitStatus;
        if (ws < 0)
            compareAndSetWaitStatus(node, ws, 0);

        /*
         * 要唤醒的线程保存在后继节点中，这通常就是下一个节点。
         * 但如果该节点被取消或看似为null，则从尾部向前遍历以找到真正的未被取消的后继节点。
         */
        Node s = node.next;
        // 如果下个节点是null或者下个节点被cancelled，就找到队列最开始的非cancelled的节点
        if (s == null || s.waitStatus > 0) {
            s = null;
            //
            /**
             * 从尾部节点开始找，寻找到队首，找到队列第一个waitStatus<0的节点。
             * TODO:
             *  疑问:为什么要从后往前找第一个非Cancelled的节点呢？
             *  原因：
             *      之前的{@link #addWaiter}或{@link #enq}方法中的节点入队并不是原子操作
             *      在{@link #enq}方法中节点入队操作代码如下:
             *          {@code
             *          for (;;) {
             *                 Node t = tail;
             *                 if (t == null) { // Must initialize
             *                     if (compareAndSetHead(new Node()))
             *                         tail = head;
             *                 } else {
             *                     node.prev = t;
             *                     if (compareAndSetTail(t, node)) {
             *                         t.next = node;
             *                         return t;
             *                     }
             *                 }
             *             }
             *          }
             *      节点入队操作存在已经设置新tail节点，但还未设置老tail节点的next指针的情况，如果这个时候执行了unparkSuccessor方法，就没办法从前往后找了，所以需要从后往前找。
             *      还有一点原因，在产生CANCELLED状态节点的时候，先断开的是Next指针，Prev指针并未断开，因此也是必须要从后往前遍历才能够遍历完全部的Node。
             *
             * TODO:
             *      综上所述，如果是从前往后找，由于极端情况下入队的非原子操作和CANCELLED节点产生过程中断开Next指针的操作，可能会导致无法遍历所有的节点。
             *      所以，唤醒对应的线程后，对应的线程就会继续往下执行。继续执行acquireQueued方法以后，中断如何处理？
             *
             */
            for (Node t = tail; t != null && t != node; t = t.prev)
                if (t.waitStatus <= 0)
                    s = t;
        }
        // 如果当前节点的下个节点不为空，而且状态<=0，就把当前节点unpark
        if (s != null)
            LockSupport.unpark(s.thread);
    }

    /**
     * TODO:
     *  一句话总结:
     *      该方法可能会被多个线程调用，且每个线程都可能会在不同的时刻调用该方法。
     *      该方法的具体作用是，无论是单词调用该方法，还是多线程调用该方法，该方法的整体作用是唤醒同步队列相关线程，具体指的是第一个写线程之前的所有线程。
     *      在第一个写线程之前的线程都是读线程，所以该方法会唤醒第一个写线程之前的所有读线程。
     *  目前存在的方法调用链:
     *      1.{@link #acquireShared}->{@link #doAcquireShared}->{@link #setHeadAndPropagate}->{@link #doReleaseShared}
     *          1.1当线程在acquireShared方法中使用tryAcquireShared方法获取锁失败后，会进入doAcquireShared方法再次尝试获取锁(与第一次获取锁的不同的是，该方法会使节点进入同步队列)
     *          1.2在doAcquireShared方法中，获取锁成功后，会调用setHeadAndPropagate方法设置头节点，然后调用该方法进行相关线程的唤醒操作，此时调用的目的主要是唤醒第一个写线程之前的所有读线程，通知它们可以获取读锁了。
     *      2.{@link #releaseShared}->{@link #doReleaseShared}
     *          2.1当读线程在releaseShared方法中使用tryReleaseShared方法完全释放锁成功后(锁状态归零)，会调用该方法进行相关线程的唤醒操作，此时唤醒的目的主要是唤醒第一个写线程，通知写线程可以获取写锁了。
     *  参考链接:https://www.cnblogs.com/bmilk/p/13037655.html
     */
    private void doReleaseShared() {
        for (;;) {
            Node h = head;
            /**
             * TODO:
             *  条件h != null && h != tail保证了同步队列中至少有一个有效节点(注意!!!head是虚节点)。
             *  如果同步队列中存在有效节点，则根据节点的waitStatus状态进行处理。
             */
            if (h != null && h != tail) {
                int ws = h.waitStatus;
                /**
                 * TODO:
                 *  waitStatus初始值为0，这是一种默认状态，该状态的节点可能会在某一时刻转为其他状态，是一种中间状态。
                 *      1.在{@link #shouldParkAfterFailedAcquire}方法中，当前线程在阻塞之前，需要将前驱节点的waitStatus(可能是0)设置为SIGNAL状态
                 *      2.在该方法中，如果正在操作的第一个有效节点的waitStatus为SIGNAL状态，则表示该节点的后继节点需要被唤醒。
                 *        首先使用CAS操作将该节点的waitStatus从SIGNAL状态设置为0，改为默认状态0。成功后，调用unparkSuccessor方法唤醒后继节点。失败后，则需要继续自旋重复操作。
                 *        疑问:为什么要将waitStatus从SIGNAL状态设置为0呢？
                 *        回答:因为在唤醒后继节点后，当前节点不再需要发出信号，所以将其状态重置为默认状态0。这并且也是一种并发修改的策略，避免其他线程同时操作该节点时出现问题。
                 *      3.如果正在操作的第一个有效节点的waitStatus为0状态，说明h的后继所代表的线程已经被唤醒或即将被唤醒，需要继续传播信号到下一个节点。
                 *        疑问:为啥说h的后继所代表的线程已经被唤醒或即将被唤醒呢？
                 *        回答:在{@link #unparkSuccessor}方法中，在唤醒后继节点之前，首先会将h的waitStatus状态设置为0，然后调用LockSupport.unpark(h.next.thread)唤醒后继节点。
                 *
                 */
                if (ws == Node.SIGNAL) {
                    /**
                     * TODO:
                     *  注意!!!这里的CAS操作判断是单拎出来的，没有与上面的ws == Node.SIGNAL判断合并在一起。
                     *  如果合并在一起，则需要写成
                     *  {@code
                     *      if (ws == Node.SIGNAL && compareAndSetWaitStatus(h, Node.SIGNAL, 0)){
                     *          unparkSuccessor(h);
                     *      }else if(ws == Node.SIGNAL && !compareAndSetWaitStatus(h, Node.SIGNAL, 0)){
                     *          continue;
                     *      }else if(ws == 0 && !compareAndSetWaitStatus(h, 0, Node.PROPAGATE)){
                     *          continue;
                     *      }
                     *  }
                     *  显得十分冗长。
                     */
                    if (!compareAndSetWaitStatus(h, Node.SIGNAL, 0))
                        continue;            // loop to recheck cases
                    unparkSuccessor(h);
                }
                else if (ws == 0 &&
                         !compareAndSetWaitStatus(h, 0, Node.PROPAGATE))
                    /**
                     * TODO:
                     *  如果CAS操作失败，说明有其他线程已经修改了h的waitStatus状态，则需要继续自旋重复操作。这并且也是一种并发修改的策略，避免其他线程同时操作该节点时出现问题。
                     *  注意!!!将waitStatus从0状态设置为PROPAGATE状态的操作只在该方法中进行。
                     */
                    continue;                // loop on failed CAS
            }
            /**
             * TODO:
             *  执行到这里的前置条件是：
             *     1.h != null && h != tail不成立，说明同步队列中没有有效节点。
             *     2.h != null && h != tail成立。
             *       2.1 compareAndSetWaitStatus(h, Node.SIGNAL, 0)操作成功，成功唤醒了h的后继节点。这时就会判断h==head是否成立。
             *       2.2 compareAndSetWaitStatus(h, 0, Node.PROPAGATE)操作成功，成功将h的waitStatus状态设置为PROPAGATE状态。这时就会判断h==head是否成立。
             *       疑问:在相关的CAS操作成功的前提下，如果head变化，为啥不立即退出循环，而是继续自旋？
             *       回答:
             *          这里的自旋出口条件h == head是一种应对竞争风暴的策略。多个读线程被唤醒后，都会调用setHeadAndPropagate方法，更新头结点后，再调用该方法进行唤醒操作。
             *          所以，存在多个读线程并发调用该方法唤醒后继节点的情况。
             *          假设队列长度足够，那么就会产生一个唤醒的风暴，前面的线程都在唤醒后面的线程，这样的设计可以快速的唤醒起队列中下一个写锁之前的所有申请读锁的线程。
             */
            if (h == head)                   // loop if head changed
                break;
        }
    }

    /**
     * 设置队列的头节点，并检查后继节点是否可能在共享模式下等待，
     * 如果是，则在 propagate > 0 或者设置了 PROPAGATE 状态时进行传播。
     *
     * @param node 节点
     * @param propagate tryAcquireShared 的返回值
     */
    private void setHeadAndPropagate(Node node, int propagate) {
        Node h = head; // 记录旧头节点，用于下面的检查
        /**
         * TODO:
         *  {@link #setHead}方法存在的调用链:
         *      1.独占模式
         *          {@link #acquireQueued}->{@link #setHead}
         *          {@link #doAcquireInterruptibly}]->{@link #setHead}
         *          {@link #doAcquireNanos}]->{@link #setHead}
         *          以上调用链都是独占模式下的成功获取锁后调用的，只有独占模式下的获取锁成功后，才会调用{@link #setHead}方法设置头节点，只有一个线程会调用该方法。
         *      2.共享模式
         *          {@link #doAcquireShared}->{@link #doAcquireShared}->{@link #setHeadAndPropagate}->{@link #setHead}
         *          {@link #doAcquireSharedInterruptibly}->{@link #doAcquireShared}->{@link #setHeadAndPropagate}->{@link #setHead}
         *          {@link #doAcquireSharedNanos}->{@link #doAcquireShared}->{@link #setHeadAndPropagate}->{@link #setHead}
         *          以上调用链都是共享模式下的成功获取锁后调用的，可能会有多个读线程调用该方法，{@link #setHead}的作用只是更改入参节点为头节点。
         *          在共享模式的相关方法中，对并发修改头结点的情况，都进行自旋重复处理。
         *          综上所述，{@link #setHead}方法的调用是线程安全的。
         *
         */
        setHead(node);

        /**
         * TODO:
         *  条件分析:
         *      1.当propagate>0，这说明还有剩余资源量可以加锁，直接去唤醒后继节点即可。
         *      2.当propagate<0，则判断旧头节点Node的状态是否小于0（-1，-3），如果是则可以去唤醒后继节点。
         *        至于h==null，是不可能成立的条件，因为代码能执行到这里，头节点就不可能为空，而且h引用了头节点，头节点也不会被GC，所以h==null永远不成立。至于为什么要加这个判断，我也不清楚，网上说是为了防止空指针。
         *      3.以上条件都不满足时，则判断新头节点(h = head)的状态是否小于0，如果是则可以去唤醒后继节点，但是该条件会导致不必要的唤醒。
         *  参考链接:https://blog.csdn.net/qq_33983753/article/details/129042579
         */
        if (propagate > 0 || h == null || h.waitStatus < 0 ||
            (h = head) == null || h.waitStatus < 0) {
            // 获取当前节点的后继节点,如果它为null或者它是共享节点，则唤醒头节点的后继节点
            Node s = node.next;
            /**
             * TODO:
             *  疑问:为啥这里判断 s == null 成立时，还要执行 doReleaseShared 方法呢？
             *  回答:
             *      1.当一个节点的 next 引用为 null 时，并不意味着该节点是队列中的最后一个节点。在 AQS 中，由于并发入队操作的非原子性，可能出现以下情况：
             *          1.1新节点已经通过 CAS 操作成功地将自己设置为 tail，但还没有完成更新前一个节点的 next 引用的操作。
             *          1.2此时如果查询队列，会发现当前节点的 next 为 null，但实际上队列中已经有了新的节点。
             *      2.只有s!=null&&!s.isShared()成立时，才不会执行doReleaseShared方法。因为这种情况能够确定当前节点的后继节点是独占模式的节点，而当前线程刚获取完读锁，则该情况无需唤醒写线程。
             */
            if (s == null || s.isShared())
                doReleaseShared();
        }
    }

    // Utilities for various versions of acquire

    /**
     * 取消正在进行的获取尝试。
     *
     * TODO:
     *  方法流程总结：
     *  获取当前节点的前驱节点，如果前驱节点的状态是CANCELLED，那就一直往前遍历，找到第一个waitStatus <= 0的节点，将找到的Pred节点和当前Node关联，将当前Node设置为CANCELLED。
     *  根据当前节点的位置，考虑以下三种情况：
     *  (1) 当前节点是尾节点。
     *  (2) 当前节点是Head的后继节点。
     *  (3) 当前节点不是Head的后继节点，也不是尾节点。
     *
     * @param node 节点
     */
    private void cancelAcquire(Node node) {
        // 过滤无效节点
        if (node == null)
            return;
        
        // 设置该节点不关联任何线程，也就是虚节点
        node.thread = null;

        // 跳过已取消的前驱节点
        Node pred = node.prev;
        // 通过前驱节点，跳过取消状态的node
        while (pred.waitStatus > 0)
            node.prev = pred = pred.prev;

        // predNext 是明显要取消链接的节点。如果下面的 CAS 操作失败，说明我们在与另一个取消或信号操作竞争时失败了，因此不需要进一步操作。
        Node predNext = pred.next;

        // 把当前node的状态设置为CANCELLED。TODO:这里可以使用无条件写入而不是CAS操作，因为修改该节点waitStatus状态信息的只有其对应的线程。在这个原子步骤之后，其他Node可以跳过我们。在这之前，我们不受其他线程干扰。
        node.waitStatus = Node.CANCELLED;

        /**
         * 如果当前节点是尾节点，将从后往前的第一个非取消状态的节点设置为尾节点。
         * 更新失败的话，则进入else，如果更新成功，将tail的后继节点设置为null
         */
        if (node == tail && compareAndSetTail(node, pred)) {
            /**
             * TODO:
             *  疑问:该操作并没有判断是否成功？如果失败了呢？
             *  回答:
             *      如果成功了，没有任何问题
             *      如果失败了，说明有其他线程更新了新tail节点的next指针，可能就发生在新tail节点设置后，存在其他线程入队，这也帮忙删除了取消节点，也是符合逻辑的
             */
            compareAndSetNext(pred, predNext, null);
        } else {
            // 如果后继节点需要信号，尝试设置pred的next链接，以便它能获得信号。否则唤醒它以传播。
            int ws;
            /**
             * TODO:
             *  条件pred != head是为了判断当前节点是否是head的后继节点
             *  如果当前节点不是head的后继节点，1:判断当前节点前驱节点的是否为SIGNAL，2:如果不是，则把前驱节点设置为SIGNAL看是否成功
             *  如果1和2中有一个为true，再判断前驱节点的线程是否为null
             *  如果上述条件都满足，把当前节点的前驱节点的后继指针指向当前节点的后继节点
             */
            if (pred != head &&
                ((ws = pred.waitStatus) == Node.SIGNAL ||
                 (ws <= 0 && compareAndSetWaitStatus(pred, ws, Node.SIGNAL))) &&
                pred.thread != null) {
                Node next = node.next;
                if (next != null && next.waitStatus <= 0)
                    compareAndSetNext(pred, predNext, next);
            } else {
                // 如果当前节点是head的后继节点，或者上述条件不满足，那就唤醒当前节点的后继节点
                unparkSuccessor(node);
            }
            node.next = node; // help GC
        }
        // TODO:疑问:为什么所有的变化都是对Next指针进行了操作，而没有对Prev指针进行操作呢？
    }

    /**
     * 检查并更新获取失败的节点的状态。
     * 如果线程应该阻塞则返回true。这是所有获取循环中的主要信号控制。要求 pred == node.prev。
     *
     * TODO：一句话总结，靠前驱节点判断当前线程是否应该被阻塞
     *
     * @param pred 持有状态的节点的前驱
     * @param node 当前节点
     * @return {@code true} 如果线程应该阻塞
     */
    private static boolean shouldParkAfterFailedAcquire(Node pred, Node node) {
        // 获取前驱结点的节点状态
        int ws = pred.waitStatus;
        // 说明前驱结点处于唤醒状态
        if (ws == Node.SIGNAL)
            // 这个节点已经设置了状态，请求释放者来发送信号给它，所以它可以安全地阻塞。
            return true;
        /**
         * 通过枚举值我们知道waitStatus>0是取消状态
         * TODO:
         *  疑问:取消节点是怎么生成的呢？
         *  回答:取消节点的生成在acquireQueued方法中的Finally代码块中
         */
        if (ws > 0) {
            // 循环向前查找取消节点，把取消节点从队列中剔除
            do {
                /**
                 * node.prev = pred = pred.prev这段代码的等价于：
                 * 临时变量 = pred.prev;
                 * pred = 临时变量;
                 * node.prev = pred;
                 *
                 * TODO:
                 *  在循环中，不会修改原有链表的连接状态，只会在遍历前置节点过程中，修改node.prev的值，而不会修改所遍历节点的next指针
                 *  只有在结束循环后，找到最后一个未取消的节点，并改变该节点的next指针
                 */
                node.prev = pred = pred.prev;
            } while (pred.waitStatus > 0);
            /**
             * TODO:
             *  疑问:如果有两个线程都执行到这里，获取到同一个，且是最后一个未取消的节点，修改其next指针，这里可能会发生线程安全问题吗？
             *  回答:
             *      因为节点入队操作都是线程安全的，如果有线程A，B都进行入队操作，A比B先完成入队，然后A，B并发执行该方法时，A能够获取到的未取消节点与B获取到的不是同一个
             *      因为A节点在B节点前面，所以B节点找到的未取消节点是A节点
             *      综上，这里不会发生线程安全问题
             */
            pred.next = node;
        } else {
            /**
             * 设置前驱节点等待状态为SIGNAL，保证当前线程能被唤醒
             * TODO:
             *  疑问:既然能够操作前驱节点的waitStatus状态的线程只有其后继节点对应的线程，那么这里为什么要使用CAS操作呢？为啥不操作后直接返回ture呢？
             *  回答:todo?
             */
            compareAndSetWaitStatus(pred, ws, Node.SIGNAL);
        }
        return false;
    }

    /**
     * 中断当前线程的便捷方法。
     */
    static void selfInterrupt() {
        Thread.currentThread().interrupt();
    }

    /**
     * 阻塞线程然后检查是否被中断的便捷方法
     *
     * TODO:一句话总结，用于挂起当前线程，阻塞调用栈，返回当前线程的中断状态
     *
     * @return {@code true} 如果被中断
     */
    private final boolean parkAndCheckInterrupt() {
        LockSupport.park(this);
        // TODO:当前线程中断恢复后，调用Thread.interrupted()方法返回当前线程的中断状态，并清除中断状态
        return Thread.interrupted();
    }

    /*
     * 各种不同风格的获取操作，在独占/共享以及控制模式上有所不同。它们大多相似，但又有令人烦恼的差异。
     * 由于异常机制的交互（包括确保当tryAcquire抛出异常时我们能取消操作）以及其他控制因素，只能进行有限的代码重构，至少是在不过度影响性能的情况下。
     */

    /**
     * 以独占、不可中断模式获取，适用于已在队列中的线程。
     * 被条件等待方法和获取方法使用。
     *
     * TODO:方法间的调用关系
     *  addWaiter方法，这个方法其实就是把对应的线程以Node的数据结构形式加入到双端队列里，返回的是一个包含该线程的Node。
     *  而这个Node会作为参数，进入到acquireQueued方法中，acquireQueued方法可以对排队中的线程进行“获锁”操作
     *
     * @param node 节点
     * @param arg 获取参数
     * @return {@code true} 如果在等待过程中被中断，TODO:返回的是当前线程在获取锁的过程中是否被中断
     */
    final boolean acquireQueued(final Node node, int arg) {
        // 标记是否成功拿到资源
        boolean failed = true;
        try {
            // 标记等待过程中是否中断过
            boolean interrupted = false;
            // TODO:开始自旋，要么获取锁，要么中断
            for (;;) {
                // 获取当前节点的前驱节点
                final Node p = node.predecessor();
                // 如果p是头结点，说明当前节点在真实数据队列的首部，就尝试获取锁（别忘了头结点是虚节点）
                if (p == head && tryAcquire(arg)) {
                    // 获取锁成功，头指针移动到当前node
                    setHead(node);
                    p.next = null; // help GC
                    failed = false;
                    return interrupted;
                }
                /**
                 * TODO:执行到这里时，说明p为头节点且当前没有获取到锁或者是p不为头结点，这个时候就要判断当前node是否要被阻塞（被阻塞条件：前驱节点的waitStatus为-1），防止无限循环浪费资源。
                 *
                 * TODO:
                 *  下方if语句的逻辑分析如下：
                 *  条件1:shouldParkAfterFailedAcquire(p, node)，该方法主要作用是靠前驱节点判断当前线程是否应该被阻塞
                 *       如果为true，说明当前线程应该被阻塞，就应该判断条件2:parkAndCheckInterrupt()
                 *       如果为false，说明当前线程还不能被阻塞，就继续自旋执行相关操作
                 *  条件2:parkAndCheckInterrupt()，该方法的作用是挂起当前线程，阻塞调用栈，返回当前线程的中断状态
                 *       如果为true，说明当前线程被中断了，刚刚从park中返回，设置interrupted = true，并继续自旋尝试获取锁
                 *       如果为false，说明当前线程没有被中断，就继续自旋
                 */
                if (shouldParkAfterFailedAcquire(p, node) &&
                    parkAndCheckInterrupt())
                    interrupted = true;
            }
        } finally {
            /**
             *
             * TODO:
             *  疑问:根据该方法中不断自旋获取锁的逻辑，failed变量最终会被线程设置为false，说明获取锁成功，为啥会存在这部分代码呢？
             *  AI回答:
             *      这里出现 if (failed) cancelAcquire(node); 的主要原因有：
             *      1.处理异常情况：如果 tryAcquire 方法执行过程中抛出了异常（例如用户自定义的 tryAcquire 实现可能会抛出异常），那么 failed 会保持为 true，此时需要取消该节点的获取操作。
             *      2.线程中断处理：虽然 acquireQueued 方法本身对中断是不响应的（它会记录中断状态但继续获取锁），但如果外部调用方法（如 acquireInterruptibly）检测到中断并抛出异常，那么这个 finally 块也会执行清理工作。
             *      3.确保队列一致性：在并发环境下，即使看起来 failed 似乎总会变为 false（因为自旋最终会成功），但实际上可能存在其他因素导致节点永远无法获取到锁（比如线程被意外终止），这时清理操作保证了同步队列的一致性。
             *      简而言之，这段代码是一个安全机制，处理可能的异常情况，确保即使在获取锁的过程中出现问题，也能将节点从队列中正确移除，维护 AQS 队列的一致性。在正常情况下（没有异常发生），failed 确实会被设置为 false，这段代码不会执行。
             */
            if (failed)
                cancelAcquire(node);
        }
    }

    /**
     * 以独占可中断模式获取。
     * @param arg 获取参数
     */
    private void doAcquireInterruptibly(int arg)
        throws InterruptedException {
        final Node node = addWaiter(Node.EXCLUSIVE);
        boolean failed = true;
        try {
            for (;;) {
                final Node p = node.predecessor();
                if (p == head && tryAcquire(arg)) {
                    setHead(node);
                    p.next = null; // help GC
                    failed = false;
                    return;
                }
                if (shouldParkAfterFailedAcquire(p, node) &&
                    parkAndCheckInterrupt())
                    /**
                     * TODO:
                     *  与{@link #acquireQueued}方法的区别就在此处。
                     *  如果当前线程被在 park 过程中，被其他线程 interrupt 中断后，当前线程就会被唤醒进入该代码块，并抛出InterruptedException异常
                     */
                    throw new InterruptedException();
            }
        } finally {
            if (failed)
                cancelAcquire(node);
        }
    }

    /**
     * 以独占定时模式获取。
     *
     * @param arg 获取参数
     * @param nanosTimeout 最大等待时间
     * @return {@code true} 如果获取成功
     */
    private boolean doAcquireNanos(int arg, long nanosTimeout)
            throws InterruptedException {
        if (nanosTimeout <= 0L)
            return false;
        final long deadline = System.nanoTime() + nanosTimeout;
        final Node node = addWaiter(Node.EXCLUSIVE);
        boolean failed = true;
        try {
            for (;;) {
                final Node p = node.predecessor();
                if (p == head && tryAcquire(arg)) {
                    setHead(node);
                    p.next = null; // help GC
                    failed = false;
                    return true;
                }
                nanosTimeout = deadline - System.nanoTime();
                if (nanosTimeout <= 0L)
                    return false;
                if (shouldParkAfterFailedAcquire(p, node) &&
                    nanosTimeout > spinForTimeoutThreshold)
                    LockSupport.parkNanos(this, nanosTimeout);
                if (Thread.interrupted())
                    throw new InterruptedException();
            }
        } finally {
            if (failed)
                cancelAcquire(node);
        }
    }

    /**
     * 以共享不可中断模式获取。
     *
     * TODO:
     *  1.该方法与{@link #acquireQueued}方法很相似，都会进行节点入队操作。
     *  2.与{@link #tryAcquireShared(int)}方法的区别:该方法会进行节点入队操作，而{@link #tryAcquireShared(int)}方法不会进行节点入队操作
     *
     * @param arg 获取参数
     */
    private void doAcquireShared(int arg) {
        // 节点入队
        final Node node = addWaiter(Node.SHARED);
        boolean failed = true;
        try {
            boolean interrupted = false;
            for (;;) {
                final Node p = node.predecessor();
                // 如果前驱节点是虚头节点，尝试获取共享锁
                if (p == head) {
                    int r = tryAcquireShared(arg);
                    // 如果tryAcquireShared方法的返回值r >= 0，则说明共享锁获取成功，需要设置头节点并传播
                    if (r >= 0) {
                        setHeadAndPropagate(node, r);
                        p.next = null; // help GC
                        if (interrupted)
                            selfInterrupt();
                        failed = false;
                        return;
                    }
                }
                if (shouldParkAfterFailedAcquire(p, node) &&
                    parkAndCheckInterrupt())
                    interrupted = true;
            }
        } finally {
            if (failed)
                cancelAcquire(node);
        }
    }

    /**
     * 以共享可中断模式获取。
     * @param arg 获取参数
     */
    private void doAcquireSharedInterruptibly(int arg)
        throws InterruptedException {
        final Node node = addWaiter(Node.SHARED);
        boolean failed = true;
        try {
            for (;;) {
                final Node p = node.predecessor();
                if (p == head) {
                    int r = tryAcquireShared(arg);
                    if (r >= 0) {
                        setHeadAndPropagate(node, r);
                        p.next = null; // help GC
                        failed = false;
                        return;
                    }
                }
                if (shouldParkAfterFailedAcquire(p, node) &&
                    parkAndCheckInterrupt())
                    throw new InterruptedException();
            }
        } finally {
            if (failed)
                cancelAcquire(node);
        }
    }

    /**
     * 以共享定时模式获取。
     *
     * @param arg 获取参数
     * @param nanosTimeout 最大等待时间
     * @return {@code true} 如果获取成功
     */
    private boolean doAcquireSharedNanos(int arg, long nanosTimeout)
            throws InterruptedException {
        if (nanosTimeout <= 0L)
            return false;
        final long deadline = System.nanoTime() + nanosTimeout;
        final Node node = addWaiter(Node.SHARED);
        boolean failed = true;
        try {
            for (;;) {
                final Node p = node.predecessor();
                if (p == head) {
                    int r = tryAcquireShared(arg);
                    if (r >= 0) {
                        setHeadAndPropagate(node, r);
                        p.next = null; // help GC
                        failed = false;
                        return true;
                    }
                }
                nanosTimeout = deadline - System.nanoTime();
                if (nanosTimeout <= 0L)
                    return false;
                if (shouldParkAfterFailedAcquire(p, node) &&
                    nanosTimeout > spinForTimeoutThreshold)
                    LockSupport.parkNanos(this, nanosTimeout);
                if (Thread.interrupted())
                    throw new InterruptedException();
            }
        } finally {
            if (failed)
                cancelAcquire(node);
        }
    }

    // Main exported methods

    /**
     * 尝试以独占模式获取。
     * 此方法应当查询对象的状态是否允许以独占模式获取，如果允许则获取它。
     *
     * <p>此方法总是由执行获取的线程调用。
     * 如果此方法报告失败，获取方法可能会将线程排队（如果它还没有被排队），直到它被其他线程的释放操作发出信号。
     * 这可用于实现方法 {@link Lock#tryLock()}。
     *
     * <p>默认实现抛出 {@link UnsupportedOperationException}。
     *
     * @param arg 获取参数。
     *            此值始终是传递给获取方法的值，或者是进入条件等待时保存的值。
     *            该值在其他方面未经解释并且可以表示您喜欢的任何内容。
     * @return {@code true} 如果成功。成功后，此对象已被获取。
     * @throws IllegalMonitorStateException 如果获取会使此同步器处于非法状态。必须以一致的方式抛出此异常，以便同步正常工作。
     * @throws UnsupportedOperationException 如果不支持独占模式
     */
    protected boolean tryAcquire(int arg) {
        throw new UnsupportedOperationException();
    }

    /**
     * 尝试设置状态以反映在独占模式下的释放操作。
     *
     * TODO:该方法是锁持有线程实际释放锁的动作
     *
     * <p>此方法总是由执行释放操作的线程调用。
     *
     * <p>默认实现抛出
     * {@link UnsupportedOperationException}。
     *
     * @param arg 释放参数。
     *            此值始终是传递给释放方法的值，或者是进入条件等待时的当前状态值。
     *            该值在其他方面未经解释并且可以表示您喜欢的任何内容。
     * @return {@code true} 如果此对象现在处于完全释放状态，以便任何等待线程可以尝试获取；否则返回 {@code false}。
     * @throws IllegalMonitorStateException 如果释放会使此同步器处于非法状态。必须以一致的方式抛出此异常，以便同步正常工作。
     * @throws UnsupportedOperationException 如果不支持独占模式
     */
    protected boolean tryRelease(int arg) {
        throw new UnsupportedOperationException();
    }

    /**
     * 尝试以共享模式获取。
     * 此方法应当查询对象的状态是否允许以共享模式获取，如果允许则获取它。
     *
     * <p>此方法总是由执行获取的线程调用。
     * 如果此方法报告失败，获取方法可能会将线程排队（如果它还没有被排队），直到它被其他线程的释放操作发出信号。
     *
     * <p>默认实现抛出{@link UnsupportedOperationException}。
     *
     * TODO:
     *  根据 AQS 的设计，共享模式下 tryAcquireShared 方法的返回值遵循以下规则：
     *  1.负值（小于0）表示获取失败
     *  2.0表示获取成功，但后续线程不应该再尝试获取（没有剩余资源）
     *  3.正值（大于0）表示获取成功，并且后续线程也可以尝试获取（有剩余资源）
     *
     * @param arg 获取参数。此值始终是传递给获取方法的值，或者是进入条件等待时保存的值。
     *            该值在其他方面未经解释并且可以表示您喜欢的任何内容。
     * @return 失败时返回负值；
     *         如果在共享模式下获取成功但没有后续的共享模式获取能够成功则返回零；
     *         如果在共享模式下获取成功且后续的共享模式获取也可能成功则返回正值，在这种情况下，后续等待的线程必须检查可用性。
     *         （支持三种不同的返回值使得此方法可以在获取操作有时以独占方式作用的情况下使用。）
     *         成功后，此对象已被获取。
     * @throws IllegalMonitorStateException 如果获取会使此同步器处于非法状态。必须以一致的方式抛出此异常，以便同步正常工作。
     * @throws UnsupportedOperationException 如果不支持共享模式
     */
    protected int tryAcquireShared(int arg) {
        throw new UnsupportedOperationException();
    }

    /**
     * 尝试设置状态以反映在共享模式下的释放操作。
     *
     * <p>此方法总是由执行释放操作的线程调用。
     *
     * <p>默认实现抛出{@link UnsupportedOperationException}。
     *
     * @param arg 释放参数。此值始终是传递给释放方法的值，或者是进入条件等待时的当前状态值。
     *            该值在其他方面未经解释并且可以表示您喜欢的任何内容。
     * @return {@code true} 如果此共享模式的释放可能允许一个等待的获取（共享或独占）成功；
     *         {@code false} 则相反
     * @throws IllegalMonitorStateException 如果释放会使此同步器处于非法状态。
     *                                      必须以一致的方式抛出此异常，以便同步正常工作。
     * @throws UnsupportedOperationException 如果不支持共享模式
     */
    protected boolean tryReleaseShared(int arg) {
        throw new UnsupportedOperationException();
    }

    /**
     * 返回{@code true}如果同步相对于当前（调用）线程独占地持有。
     * 每次调用非等待的{@link ConditionObject}方法时都会调用此方法。（等待方法则调用{@link #release}。）
     *
     * <p>默认实现抛出{@link UnsupportedOperationException}。
     * 此方法仅在{@link ConditionObject}方法内部调用，因此如果不使用条件则无需定义。
     *
     * @return {@code true}如果同步是独占地持有的；
     *         {@code false}否则
     * @throws UnsupportedOperationException 如果不支持条件
     */
    protected boolean isHeldExclusively() {
        throw new UnsupportedOperationException();
    }

    /**
     * 以独占模式获取，忽略中断。
     * 具体实现是至少调用一次 {@link #tryAcquire}，成功时返回。
     * 否则线程被排队，可能反复阻塞和解除阻塞，不断调用 {@link #tryAcquire} 直到成功。
     * 此方法可用于实现方法 {@link Lock#lock}。
     *
     * @param arg 获取参数。此值被传递给{@link #tryAcquire} 但在其他方面未被解释，可以表示任何您想要的内容。
     */
    public final void acquire(int arg) {
        if (!tryAcquire(arg) &&
            acquireQueued(addWaiter(Node.EXCLUSIVE), arg))
            /**
             * TODO:
             *  因为acquireQueued方法返回值是当前线程在获取锁的过程中是否被中断
             *  如果acquireQueued方法返回值是true，说明当前线程在获取锁的过程中被中断了，而线程恢复时会清除中断状态，这里需要调用selfInterrupt()方法重新设置线程的中断状态，可能用于AQS框架的扩展
             *  如果acquireQueued方法返回值是false，无需进一步操作
             */
            selfInterrupt();
    }

    /**
     * 以独占模式获取，如果被中断则中止。
     * 实现方式是先检查中断状态，然后至少调用一次{@link #tryAcquire}，成功时返回。
     * 否则线程被排队，可能反复阻塞和解除阻塞，不断调用{@link #tryAcquire}直到成功或线程被中断。
     * 此方法可用于实现方法{@link Lock#lockInterruptibly}。
     *
     * TODO:方法对比如下，
     *  该方法{@link #acquireInterruptibly}                    <-------------->           {@link #acquire}方法
     *  该方法内部所调用的{@link #doAcquireInterruptibly}        <-------------->           {@link #acquireQueued}方法
     *
     * @param arg 获取参数。此值被传递给{@link #tryAcquire}但在其他方面未被解释，可以表示任何您想要的内容。
     * @throws InterruptedException 如果当前线程被中断
     */
    public final void acquireInterruptibly(int arg)
            throws InterruptedException {
        if (Thread.interrupted())
            throw new InterruptedException();
        /**
         * 如果没有获得到锁，则可能会进入{@link #doAcquireInterruptibly}方法再次尝试获取锁，
         * 如果获取锁失败，则会进入AQS的同步队列中，可能再次尝试获取锁，或者阻塞
         */
        if (!tryAcquire(arg))
            doAcquireInterruptibly(arg);
    }

    /**
     * 尝试以独占模式获取，如果被中断则中止，如果给定的超时时间已过则失败。
     * 实现方式是首先检查中断状态，然后至少调用一次{@link #tryAcquire}，成功时返回。
     * 否则，线程被排队，可能反复阻塞和解除阻塞，不断调用{@link #tryAcquire}直到成功或线程被中断或超时时间已过。
     * 此方法可用于实现方法{@link Lock#tryLock(long, TimeUnit)}。
     *
     * @param arg 获取参数。此值被传递给{@link #tryAcquire}但在其他方面未被解释，可以表示任何您想要的内容。
     * @param nanosTimeout 最大等待纳秒数
     * @return {@code true}如果获取成功；{@code false}如果超时
     * @throws InterruptedException 如果当前线程被中断
     */
    public final boolean tryAcquireNanos(int arg, long nanosTimeout)
            throws InterruptedException {
        if (Thread.interrupted())
            throw new InterruptedException();
        return tryAcquire(arg) ||
            doAcquireNanos(arg, nanosTimeout);
    }

    /**
     * 以独占模式释放。
     * 通过当{@link #tryRelease}返回true时解除一个或多个线程的阻塞来实现。
     * 此方法可用于实现方法{@link Lock#unlock}。
     *
     * TODO:一句话总结，该方法首先执行tryRelease方法实际释放锁，然后可能执行unparkSuccessor方法唤醒后继节点对应的线程
     *
     * @param arg 释放参数。此值被传递给{@link #tryRelease}但在其他方面未被解释，可以表示任何您想要的内容。
     * @return 从{@link #tryRelease}返回的值
     */
    public final boolean release(int arg) {
        // 抽象方法tryRelease如果返回true，说明该锁没有被任何线程持有
        if (tryRelease(arg)) {
            // 获取头结点
            Node h = head;
            /**
             * 头结点不为空并且头结点的waitStatus不是初始化节点情况，解除线程挂起状态
             * TODO:
             *  疑问:这里的判断条件为什么是h != null && h.waitStatus != 0？
             *  回答:
             *      1.h == null 表明 Head还没初始化。初始情况下，head == null，第一个节点入队，Head会被初始化一个虚拟节点。所以说，这里如果还没来得及入队，就会出现head == null 的情况。
             *      2.h != null && waitStatus == 0 表明后继节点对应的线程仍在运行中，不需要唤醒。
             *          产生的疑问:如果当前线程判断h.waitStatus == 0 后，后继节点对应的线程立马更新h.waitStatus = -1，这样就会导致当前线程的判断失效，后继节点对应的线程永远阻塞，不被唤醒
             *          回答:
             *              这种情况可能会发生，但不会导致后继节点对应的线程永远阻塞，不被唤醒。因为当前线程在tryRelease中释放锁后，后继线程会成功获得锁，不必阻塞
             *              因为后继节点对应的线程立马更新h.waitStatus = -1是在{@link #shouldParkAfterFailedAcquire}中进行的，后继线程设置完后不会立马阻塞，还会自旋又进入{@link #shouldParkAfterFailedAcquire}方法确保前置节点没有被移除，且waitStatus为-1，然后才会自我阻塞
             *              如果当前线程先判断了， h.waitStatus == 0为true，后继线程这时在{@link #shouldParkAfterFailedAcquire}方法中设置前置节点h.waitStatus = -1，然后退出该方法，继续在{@link #accuireQueued}方法中自旋，然后再次执行tryAcquire方法获取锁，然后获得锁成功，不必阻塞
             *      3.h != null && waitStatus < 0 表明后继节点可能被阻塞了，需要唤醒。
             */
            if (h != null && h.waitStatus != 0)
                unparkSuccessor(h);
            return true;
        }
        return false;
    }

    /**
     * 以共享模式获取，忽略中断。具体实现是至少调用一次 {@link #tryAcquireShared}，成功时返回。
     * 否则线程被排队，可能反复阻塞和解除阻塞，不断调用 {@link #tryAcquireShared} 直到成功。
     *
     * @param arg 获取参数。此值被传递给{@link #tryAcquireShared} 但在其他方面未被解释，可以表示任何您想要的内容。
     */
    public final void acquireShared(int arg) {
        /**
         * TODO:
         *  1.{@link #tryAcquireShared(int)}方法不会进行节点入队操作
         *  2.{@link #doAcquireShared(int)}方法会进行节点入队操作
         *  3.执行到{@link #doAcquireShared(int)}方法时，说明当前线程需要进行阻塞，为同步队列队首写线程节点让路，防止写线程饿死
         */
        if (tryAcquireShared(arg) < 0)
            doAcquireShared(arg);
    }

    /**
     * 以共享模式获取，如果被中断则中止。实现方式是首先检查中断状态，然后至少调用一次{@link #tryAcquireShared}，成功时返回。
     * 否则线程被排队，可能反复阻塞和解除阻塞，不断调用{@link #tryAcquireShared}直到成功或线程被中断。
     * @param arg 获取参数。此值被传递给{@link #tryAcquireShared}但在其他方面未被解释，可以表示任何您想要的内容。
     * @throws InterruptedException 如果当前线程被中断
     */
    public final void acquireSharedInterruptibly(int arg)
            throws InterruptedException {
        if (Thread.interrupted())
            throw new InterruptedException();
        if (tryAcquireShared(arg) < 0)
            doAcquireSharedInterruptibly(arg);
    }

    /**
     * 尝试以共享模式获取，如果被中断则中止，如果给定的超时时间已过则失败。实现方式是首先检查中断状态，然后至少调用一次{@link #tryAcquireShared}，成功时返回。
     * 否则线程被排队，可能反复阻塞和解除阻塞，不断调用{@link #tryAcquireShared}直到成功或线程被中断或超时时间已过。
     *
     * @param arg 获取参数。此值被传递给{@link #tryAcquireShared}但在其他方面未被解释，可以表示任何您想要的内容。
     * @param nanosTimeout 最大等待纳秒数
     * @return {@code true}如果获取成功；{@code false}如果超时
     * @throws InterruptedException 如果当前线程被中断
     */
    public final boolean tryAcquireSharedNanos(int arg, long nanosTimeout)
            throws InterruptedException {
        if (Thread.interrupted())
            throw new InterruptedException();
        return tryAcquireShared(arg) >= 0 ||
            doAcquireSharedNanos(arg, nanosTimeout);
    }

    /**
     * 以共享模式释放。
     * 通过当{@link #tryReleaseShared}返回true时解除一个或多个线程的阻塞来实现。
     *
     * @param arg 释放参数。此值被传递给{@link #tryReleaseShared}但在其他方面未被解释，可以表示任何您想要的内容。
     * @return 从 {@link #tryReleaseShared}返回的值
     */
    public final boolean releaseShared(int arg) {
        if (tryReleaseShared(arg)) {
            doReleaseShared();
            return true;
        }
        return false;
    }

    // Queue inspection methods

    /**
     * 查询是否有任何线程正在等待获取。
     * 注意由于中断和超时导致的取消可能会在任何时候发生，因此返回{@code true}并不保证任何其他线程将会获取到锁。
     *
     * <p>在此实现中，此操作以常量时间返回。
     *
     * @return {@code true}如果可能有其他线程正在等待获取
     */
    public final boolean hasQueuedThreads() {
        return head != tail;
    }

    /**
     * 查询是否有任何线程曾经竞争获取此同步器；也就是说，获取方法是否曾经被阻塞。
     *
     * <p>在此实现中，此操作以常量时间返回。
     *
     * @return {@code true} 如果曾经有过竞争
     */
    public final boolean hasContended() {
        return head != null;
    }

    /**
     * 返回队列中的第一个（等待时间最长的）线程，或者如果当前没有线程排队则返回{@code null}。
     *
     * <p>在此实现中，此操作通常以常量时间返回，但如果其他线程正在并发修改队列，可能会在竞争时进行迭代。
     *
     * @return 队列中的第一个（等待时间最长的）线程，或者如果当前没有线程排队则返回{@code null}
     */
    public final Thread getFirstQueuedThread() {
        // handle only fast path, else relay
        return (head == tail) ? null : fullGetFirstQueuedThread();
    }

    /**
     * 快速路径失败时调用的 getFirstQueuedThread 版本
     */
    private Thread fullGetFirstQueuedThread() {
        /*
         * 第一个节点通常是head.next。尝试获取其thread字段，确保一致性读取：
         * 如果thread字段被置为null或s.prev不再是head，则表示有其他线程在我们读取过程中并发执行了setHead操作。
         * 我们尝试这个过程两次，然后才求助于遍历。
         */
        Node h, s;
        Thread st;
        if (((h = head) != null && (s = h.next) != null &&
             s.prev == head && (st = s.thread) != null) ||
            ((h = head) != null && (s = h.next) != null &&
             s.prev == head && (st = s.thread) != null))
            return st;

        /*
         * Head的next字段可能尚未设置，或者可能在setHead之后被取消设置。
         * 因此，我们必须检查tail是否实际上是第一个节点。
         * 如果不是，我们继续安全地从tail向后遍历到head以找到第一个节点，保证终止。
         */

        Node t = tail;
        Thread firstThread = null;
        while (t != null && t != head) {
            Thread tt = t.thread;
            if (tt != null)
                firstThread = tt;
            t = t.prev;
        }
        return firstThread;
    }

    /**
     * 返回给定线程当前是否在队列中。
     *
     * <p>此实现通过遍历队列来确定给定线程是否存在。
     *
     * @param thread 线程
     * @return {@code true} 如果给定线程在队列中
     * @throws NullPointerException 如果线程为null
     */
    public final boolean isQueued(Thread thread) {
        if (thread == null)
            throw new NullPointerException();
        for (Node p = tail; p != null; p = p.prev)
            if (p.thread == thread)
                return true;
        return false;
    }

    /**
     * 如果明显的队列中第一个线程（如果存在）正在以独占模式等待，则返回{@code true}。
     * 如果此方法返回{@code true}，并且当前线程正尝试以共享模式获取（也就是说，此方法从{@link #tryAcquireShared}被调用），则可以保证当前线程不是队列中的第一个线程。
     * 仅作为ReentrantReadWriteLock中的启发式方法使用。
     *
     * TODO:
     *  方法调用链如下:
     *      {@link ReentrantReadWriteLock.Sync#tryAcquireShared()}           ->
     *      {@link ReentrantReadWriteLock.NonfairSync#readerShouldBlock()}   ->
     *      {@link #apparentlyFirstQueuedIsExclusive()}
     *  该方法是为ReentrantReadWriteLock特制的启发式方法，当某一线程尝试获取读锁时会被调用。
     */
    final boolean apparentlyFirstQueuedIsExclusive() {
        Node h, s;
        /**
         * TODO:
         *  变量说明:
         *      h: 同步队列的head节点
         *      s: head节点的下一个节点，也就是第一个有数据的有效节点
         *  条件说明:
         *      1.条件(h = head) != null和(s = h.next)  != null都是为了过滤无效节点。
         *      2.条件!s.isShared()是为了判断同步队列中第一个节点状态是否是共享模式。
         *          2.1 如果同步队列第一个有效节点状态为共享模式，说明s对应线程尝试获取的锁是共享锁(读锁)，返回false，表示当前线程可以入队获取读锁
         *          2.2 如果同步队列第一个有效节点状态不是共享模式，则需要进一步判断条件s.thread != null进行返回值处理
         *      3.条件s.thread != null是为了判断同步队列第一个有效节点对应的线程是否存在。
         *          执行到这里时，说明同步队列第一个有效节点状态不是共享模式，则说明是节点是独占模式(写锁)，但是该节点s的状态未知，需要判断节点是否取消。注意!!!这里不能根据waitStatus判断节点是否结束，因为节点取消状态并不是原子性操作，见如下分析。
         *          3.1 如果s.thread != null为true，说明同步队列第一个有效节点对应的线程存在，说明节点s尝试获取的锁是独占锁(写锁)，为了防止写线程饥饿，需要返回true，使当前线程目前不能入队获取读锁，让步先排队的写线程。
         *              注意!!!根据该条件可知，这样的判断操作只是一种启发式操作，并不能保证写线程一定不会被饿死，因为存在写线程不在同步队列队首的情况，而是排在其他读线程后面。
         *          3.2 如果s.thread != null为false，说明同步队列第一个有效节点对应的线程不存在，此时节点是取消节点，但是waitStatus可能并不是Node.CANCELLED。
         *              分析{@link #cancelAcquire(Node)}方法可知，线程取消时是先执行node.thread = null，然后再执行node.waitStatus = Node.CANCELLED。
         *              根据上述分析，说明s.thread == null时，s.waitStatus可能是Node.CANCELLED，也可能是Node.INITIALIZED。但s.thread == null已经说明该节点已正在执行取消操作，针对该情况直接返回false，使当前线程可以入队获取读锁。
         */
        return (h = head) != null &&
            (s = h.next)  != null &&
            !s.isShared()         &&
            s.thread != null;
    }

    /**
     * 查询是否有线程等待获取的时间比当前线程更长。
     *
     * <p>调用此方法等效于（但可能比以下方式更高效）：
     *  <pre> {@code
     * getFirstQueuedThread() != Thread.currentThread() &&
     * hasQueuedThreads()}</pre>
     *
     * <p>请注意，由于中断和超时导致的取消可能随时发生，因此返回{@code true}并不保证其他线程会在当前线程之前获取。
     * 同样，由于队列为空，其他线程可能在本方法返回{@code false}后赢得入队竞争。
     *
     * <p>此方法设计用于公平同步器以避免<a href="AbstractQueuedSynchronizer#barging">闯入</a>。
     * 这样的同步器的{@link #tryAcquire}方法应该返回{@code false}，而其{@link #tryAcquireShared}方法应该返回负值，如果此方法返回{@code true}（除非是可重入获取）。
     * 例如，对于公平、可重入、独占模式同步器，tryAcquire方法可能如下所示：
     *
     *  <pre> {@code
     * protected boolean tryAcquire(int arg) {
     *   if (isHeldExclusively()) {
     *     // 可重入获取；增加持有计数
     *     return true;
     *   } else if (hasQueuedPredecessors()) {
     *     return false;
     *   } else {
     *     // 尝试正常获取
     *   }
     * }}</pre>
     *
     * @return {@code true}如果队列中有线程排在当前线程之前，{@code false}如果当前线程位于队列头部或队列为空
     * @since 1.7
     */
    public final boolean hasQueuedPredecessors() {
        // 此方法的正确性取决于head在tail之前被初始化，以及当前线程是队列中的第一个线程时head.next的准确性。
        Node t = tail; // 以相反的初始化顺序读取字段
        Node h = head;
        Node s;
        /**
         * TODO:
         *      前置知识:双向链表中，第一个节点为虚节点，其实并不存储任何信息，只是占位。真正的第一个有数据的节点，是在第二个节点开始的。
         *      本方法总结:返回值一句话总结就是判断当前线程是否是队列中的第一个线程，是否有前置线程，具体分析如下：
         *      1.条件1: h != t
         *              1.1 如果为true，表示队列中有线程，就会进入条件2进一步判断
         *              1.2 如果为false，表示队列中没有线程，直接返回false，说明当前线程是队列中的第一个线程，没有前置线程
         *      2.条件2: ((s = h.next) == null || s.thread != Thread.currentThread())
         *              2.1 条件分支 (s = h.next) == null
         *                  2.1.1 如果为true，而h != t也为true，说明等待队列正在有线程进行初始化虚节点刚完成后的入队操作，但只是进行到了Tail指向Head，没有将Head指向Tail，此时队列中有元素，需要返回True
         *                        因为节点入队不是原子操作，所以会出现短暂的head != tail，此时Tail指向最后一个节点，而且Tail指向Head，这块代码是为了解决极端情况下的并发问题
         *                  2.1.2 如果为false，说明队列中有线程，需要进一步判断条件分支 s.thread != Thread.currentThread()
         *              2.2 条件分支 s.thread != Thread.currentThread()
         *                  2.2.1 如果为true，说明当前线程不是队列中的第一个线程，返回true
         *                  2.2.2 如果为false，说明当前线程是队列中的第一个线程，返回false
         */
        return h != t &&
            ((s = h.next) == null || s.thread != Thread.currentThread());
    }


    // Instrumentation and monitoring methods

    /**
     * 返回一个等待获取的线程数量的估计值。
     * 此值仅为估计值，因为在此方法遍历内部数据结构时，线程数量可能会动态变化。
     * 此方法设计用于监控系统状态，而非用于同步控制。
     *
     * @return 估计的等待获取的线程数量
     */
    public final int getQueueLength() {
        int n = 0;
        for (Node p = tail; p != null; p = p.prev) {
            if (p.thread != null)
                ++n;
        }
        return n;
    }

    /**
     * 返回一个包含可能正在等待获取的线程的集合。
     * 由于在构建此结果时实际的线程集可能会动态变化，因此返回的集合只是一个尽力而为的估计。
     * 返回集合中的元素没有特定顺序。此方法旨在便于构造提供更广泛监控设施的子类。
     *
     * @return 线程集合
     */
    public final Collection<Thread> getQueuedThreads() {
        ArrayList<Thread> list = new ArrayList<Thread>();
        for (Node p = tail; p != null; p = p.prev) {
            Thread t = p.thread;
            if (t != null)
                list.add(t);
        }
        return list;
    }

    /**
     * 返回一个包含可能正在等待以独占模式获取的线程的集合。
     * 此方法具有与{@link #getQueuedThreads}相同的特性，只是它只返回那些因独占获取而等待的线程。
     *
     * @return 线程集合
     */
    public final Collection<Thread> getExclusiveQueuedThreads() {
        ArrayList<Thread> list = new ArrayList<Thread>();
        for (Node p = tail; p != null; p = p.prev) {
            if (!p.isShared()) {
                Thread t = p.thread;
                if (t != null)
                    list.add(t);
            }
        }
        return list;
    }

    /**
     * 返回一个包含可能正在等待以共享模式获取的线程的集合。
     * 此方法具有与{@link #getQueuedThreads}相同的特性，只是它只返回那些因共享获取而等待的线程。
     *
     * @return 线程集合
     */
    public final Collection<Thread> getSharedQueuedThreads() {
        ArrayList<Thread> list = new ArrayList<Thread>();
        for (Node p = tail; p != null; p = p.prev) {
            if (p.isShared()) {
                Thread t = p.thread;
                if (t != null)
                    list.add(t);
            }
        }
        return list;
    }

    /**
     * 返回标识此同步器及其状态的字符串。
     * 括号中的状态包括字符串{@code "State ="}后跟{@link #getState}的当前值，以及{@code "nonempty"}或{@code "empty"}，取决于队列是否为空。
     *
     * @return 标识此同步器及其状态的字符串
     */
    public String toString() {
        int s = getState();
        String q  = hasQueuedThreads() ? "non" : "";
        return super.toString() +
            "[State = " + s + ", " + q + "empty queue]";
    }


    // Internal support methods for Conditions

    /**
     * 如果一个节点（始终是最初放置在条件队列上的节点）现在正在同步队列上等待重新获取，则返回true。
     *
     * TODO:
     *  1.AQS框架有一个同步队列，可能有多个条件队列(又称等待队列)
     *  2.同步队列与条件队列的异同:
     *      2.1 同步队列是一个双向链表，条件队列是一个单向链表，但是两者都使用的是同一类型的节点{@link Node}
     *      2.2 同步队列节点使用了prev和next指针，条件队列节点只使用了nextWaiter指针
     *  3.一句话总结，判断当前线程节点是否在AQS中的同步队列中
     * @param node 节点
     * @return 如果正在重新获取则返回true
     */
    final boolean isOnSyncQueue(Node node) {
        /**
         * TODO:
         *  条件1: node.waitStatus == Node.CONDITION，表示该节点在条件队列中，而不是在同步队列中
         *  条件2: node.prev == null
         *      在同步队列中:
         *          节点入队操作是先设置入队节点的prev指针，在并发检查过程中，可能会出现前一个尾节点的next == null的情况，这是因为节点入队操作不是原子操作导致的
         *          如果node.prev == null，表示该节点没有进行入队操作，没有在同步队列中
         *      在条件队列中:
         *          条件队列是单向链表，节点没有使用prev，和next指针，只使用了nextWaiter指针，所以node.prev == null && node.next == null 是正常的情况
         *      综上所述，如果node.prev == null，说明该节点不在同步队列中
         */
        if (node.waitStatus == Node.CONDITION || node.prev == null)
            return false;

        /**
         * TODO:
         *  执行到这里的前置条件：
         *      1.node.waitStatus != Node.CONDITION，由于同步队列和条件队列的节点状态都有可能是Node.CANCELLED状态，这里感觉说明不了什么
         *      2.node.prev != null，说明该节点不可能在条件队列中，所以该节点"应该"属于同步队列
         *          2.1 由于节点入队操作不是原子操作，入队时先设置入队节点的prev指针，使用CAS更新尾节点成功，然后再设置next指针
         *          2.2 所以如果node.prev != null，可能的情况如下：
         *              2.2.1 该节点已经在同步队列中
         *              2.2.2 该节点正在进行入队操作，还未完全入队成功，还未在同步队列中，prev指针已经被设置了，但还未设置next指针
         *  该if语句条件:
         *      node.next != null，对应于同步队列节点入队成功的情况。
         *      根据对前置条件的分析可知，如果该节点入队成功，node.next != null，说明该节点在同步队列中
         */
        if (node.next != null)
            return true;
        /**
         * TODO:
         *  执行到这里时，说明当前节点正在进行同步队列的入队操作，但还未完全入队成功。
         *  在并发条件下，节点入队可能成功，也可能失败，所以需要从尾部向前遍历同步队列，判断当前节点是否在同步队列中。
         */
        return findNodeFromTail(node);
    }

    /**
     * 通过从尾部向后搜索，如果节点在同步队列上则返回true。
     * 仅当isOnSyncQueue需要时调用此方法。
     * @return 如果节点存在于队列中则返回true
     */
    private boolean findNodeFromTail(Node node) {
        Node t = tail;
        for (;;) {
            if (t == node)
                return true;
            if (t == null)
                return false;
            t = t.prev;
        }
    }

    /**
     * 将节点从条件队列转移到同步队列上。
     * 如果成功则返回true。
     * @param node 节点
     * @return 如果成功转移则返回true（否则表示节点在发出信号前已被取消）
     */
    final boolean transferForSignal(Node node) {
        /**
         * TODO:
         *  该方法需要结合线程的唤醒情况来分析，线程被唤醒后可能根据唤醒原因执行不同操作，详见{@link ConditionObject#await()}方法，线程被唤醒的情况如下:
         *      1.当前线程被其他线程调用signal或signalAll方法单纯唤醒，属于正常情况
         *      2.当前线程被其他线程直接调用unpark方法唤醒，属于非正常情况
         *      3.当前线程被其他线程直接调用interrupt方法中断唤醒，属于非正常情况
         *  根据该if语句块的CAS操作成功与否，可能情况如下:
         *      1.CAS成功，说明节点对应线程未被唤醒，且当前线程在条件队列中，waitStatus为Node.CONDITION状态，正在被当前线程调用signal方法唤醒
         *      2.CAS失败，说明节点对应线程已经被唤醒，发生于signal方法之前，具体情况如下:
         *          2.1 补充解释:因为signal方法同一时刻只有一个线程执行，且signal一定会调用当前方法，最终成功转移节点到同步队列中，所以CAS失败不可能是其他线程调用signal方法导致的
         *          2.2 节点对应线程已经被唤醒，对应线程执行了相关操作，改变了自身节点状态
         *              由于节点线程已经被唤醒，其正在执行其对应处理逻辑，不必当前线程再进行处理，直接返回false
         */
        if (!compareAndSetWaitStatus(node, Node.CONDITION, 0))
            return false;

        /**
         * TODO:
         *  执行到这里时，说明节点对应线程正在被当前线程调用signal方法进行唤醒，并这里使用enq方法将节点转移到同步队列中。
         *  {@link #enq}方法会将节点入队到同步队列中，并返回前驱节点，这里记录前驱节点的状态，根据前驱节点状态进行后续处理。
         */
        Node p = enq(node);
        int ws = p.waitStatus;
        /**
         * TODO:
         *  条件1: ws > 0，说明前驱节点是被取消状态，直接唤醒节点对应线程
         *  条件2: !compareAndSetWaitStatus(p, ws, Node.SIGNAL)CAS操作失败，说明前驱节点状态已经被其他线程修改了
         *        可能是前驱节点对应线程被唤醒，也可能是前驱节点对应线程被取消了，这里直接唤醒节点对应线程
         */
        if (ws > 0 || !compareAndSetWaitStatus(p, ws, Node.SIGNAL))
            LockSupport.unpark(node.thread);
        return true;
    }

    /**
     * 在取消等待后，如有必要，将节点转移到同步队列。
     * 如果线程在被通知之前已经被取消，则返回true。
     *
     * TODO:
     *  一句话总结，判断当前线程是否在被signal方法唤醒之前被中断
     *  1.如果当前线程在被signal方法唤醒之前被中断，返回true
     *  2.如果当前线程在被signal方法唤醒之后被中断，返回false
     *
     * @param node 节点
     * @return 如果在节点被通知之前已被取消则返回true
     */
    final boolean transferAfterCancelledWait(Node node) {
        /**
         * TODO:
         *  执行这里时，说明当前线程已经被中断了，需要查明中断原因，并根据不同中断原因进行对应处理，根据中断在signal发生前后，中断原因主要有如下两种:
         *      1.在其他线程调用signal或signalAll方法之前，其他线程直接调用interrupt方法中断当前线程，处理方式是抛出异常
         *      2.在其他线程调用signal或signalAll方法之后，其他线程直接调用interrupt方法中断当前线程，处理方式是重新中断当前线程，设置中断标志位
         *  该if语句分析:使用CAS操作更新节点状态，将节点状态从Node.CONDITION转为0
         *      1.如果CAS操作成功，当前线程自己将节点状态从Node.CONDITION转为0，说明当前线程属于在signal方法之前被中断的，此时未被signal唤醒，属于被其他线程直接调用interrupt方法中断的情况，属于非正常情况，此时需要当前线程自己将节点转移到同步队列中
         *      2.如果CAS操作失败，说明当前线程已经被signal方法唤醒了，然后被其他线程直接调用interrupt方法中断，此时不需要当前线程自己将节点转移到同步队列中，只需要自旋等待节点转移到同步队列中即可(该操作由调用signal方法的线程完成)。
         *
         */
        if (compareAndSetWaitStatus(node, Node.CONDITION, 0)) {
            /**
             * TODO:
             *  1.{@link #enq(Node)}方法会将节点入队到同步队列中，操作的是节点的prev和next指针，而不会操作nextWaiter指针，所以节点既在条件队列中，又在同步队列中。
             *  2.当调用{@link ConditionObject#unlinkCancelledWaiters()}方法时，节点会被从条件队列中移除，nextWaiter指针会被设置为null。
             */
            enq(node);
            return true;
        }
        /**
         * TODO:
         *  执行到这里时，说明当前线程已经被signal方法唤醒了，然后被其他线程直接调用interrupt方法中断，此时不需要当前线程自己将节点转移到同步队列中，只需要自旋等待节点转移到同步队列中即可(该操作由调用signal方法的线程完成)。
         */
        while (!isOnSyncQueue(node))
            Thread.yield();
        return false;
    }

    /**
     * 使用当前状态值调用release方法；返回保存的状态。
     * 失败时取消节点并抛出异常。
     *
     * TODO:该方法与 {@link #acquireQueued}方法结构类似，都考虑了使用try，finally结构来处理异常情况，将节点的waitStatus设置为CANCELLED
     * @param node 此等待的条件节点
     * @return 之前的同步状态
     */
    final int fullyRelease(Node node) {
        // 释放资源失败标识
        boolean failed = true;
        try {
            // 获取重入次数
            int savedState = getState();
            // 释放锁资源
            if (release(savedState)) {
                // 更新释放资源失败标识
                failed = false;
                // 返回重入次数
                return savedState;
            } else {
                // 释放锁资源失败，抛出异常
                throw new IllegalMonitorStateException();
            }
        } finally {
            // TODO:释放锁资源失败，将当前节点状态设置为取消
            if (failed)
                node.waitStatus = Node.CANCELLED;
        }
    }

    // Instrumentation methods for conditions

    /**
     * 查询给定的ConditionObject
     * 是否使用此同步器作为其锁。
     *
     * @param condition 条件对象
     * @return {@code true} 如果是被此同步器拥有的
     * @throws NullPointerException 如果条件为null
     */
    public final boolean owns(ConditionObject condition) {
        return condition.isOwnedBy(this);
    }

    /**
     * 查询是否有任何线程正在等待与此同步器相关联的给定条件。
     * 注意，由于超时和中断可能随时发生，因此返回 {@code true} 并不保证未来的 {@code signal} 会唤醒任何线程。
     * 此方法主要设计用于监控系统状态。
     *
     * @param condition 条件
     * @return {@code true} 如果有任何等待线程
     * @throws IllegalMonitorStateException 如果未持有独占同步
     * @throws IllegalArgumentException 如果给定条件不与此同步器关联
     * @throws NullPointerException 如果条件为空
     */
    public final boolean hasWaiters(ConditionObject condition) {
        if (!owns(condition))
            throw new IllegalArgumentException("Not owner");
        return condition.hasWaiters();
    }

    /**
     * 返回与此同步器相关联的给定条件上等待的线程数量的估计值。
     * 请注意，由于超时和中断可能随时发生，因此该估计值仅作为实际等待者数量的上限。
     * 此方法设计用于监控系统状态，而非用于同步控制。
     *
     * @param condition 条件
     * @return 估计的等待线程数
     * @throws IllegalMonitorStateException 如果未持有独占同步
     * @throws IllegalArgumentException 如果给定条件不与此同步器关联
     * @throws NullPointerException 如果条件为空
     */
    public final int getWaitQueueLength(ConditionObject condition) {
        if (!owns(condition))
            throw new IllegalArgumentException("Not owner");
        return condition.getWaitQueueLength();
    }

    /**
     * 返回一个包含可能正在等待与此同步器相关联的给定条件的线程的集合。
     * 由于在构建此结果时实际的线程集可能会动态变化，因此返回的集合只是一个尽力而为的估计。
     * 返回集合中的元素没有特定顺序。
     *
     * @param condition 条件对象
     * @return 线程集合
     * @throws IllegalMonitorStateException 如果未持有独占同步
     * @throws IllegalArgumentException 如果给定条件不与此同步器关联
     * @throws NullPointerException 如果条件为空
     */
    public final Collection<Thread> getWaitingThreads(ConditionObject condition) {
        if (!owns(condition))
            throw new IllegalArgumentException("Not owner");
        return condition.getWaitingThreads();
    }

    /**
     * {@link AbstractQueuedSynchronizer}的Condition实现，作为{@link Lock}实现的基础。
     *
     * <p>此类的方法文档描述的是机制，而非从Lock和Condition用户角度看的行为规范。
     * 此类的导出版本通常需要附带文档，描述依赖于相关{@code AbstractQueuedSynchronizer}的条件语义。
     *
     * <p>此类是可序列化的，但所有字段都是瞬态的，因此反序列化后的条件没有等待者。
     *
     * TODO:
     *  对于Condition的相关方法说明:
     *  1.当前线程需要获取到锁，才能使用Condition的相关方法
     *  2.如果当前线程没有获取到锁，调用Condition的相关方法会抛出异常
     *  3.Condition的相关方法实现没有考虑多线程并发问题，因为使用Condition的线程必须是获取到锁的线程，同一时刻只能有一个线程调用Condition的相关方法
     */
    public class ConditionObject implements Condition, java.io.Serializable {
        private static final long serialVersionUID = 1173984872572414699L;
        /** 条件队列的第一个节点。 */
        private transient Node firstWaiter;
        /** 条件队列的最后一个节点。 */
        private transient Node lastWaiter;

        /**
         * 创建一个新的{@code ConditionObject}实例。
         */
        public ConditionObject() { }

        // Internal methods

        /**
         * 添加一个新的等待者到等待队列中。
         * @return 新的等待节点
         */
        private Node addConditionWaiter() {
            Node t = lastWaiter;
            /**
             * 如果尾节点lastWaiter已经被取消，则从等待队列中移除
             *
             * TODO:
             *  疑问1:unlinkCancelledWaiters方法是遍历整个条件队列，移除所有已取消的等待节点，为啥这里不直接调用unlinkCancelledWaiters方法，而只是判断最后一个节点lastWaiter是否被取消？
             *  回答1:不直接调用unlinkCancelledWaiters()是出于性能考虑。在大多数正常使用场景中，节点不会处于取消状态，因此检查最后一个节点作为快速路径更加高效，避免了不必要的完整队列遍历。
             *
             * TODO:
             *  疑问2:如果只判断lastWaiter状态是为了优化性能，避免每次都遍历整个条件队列，那么中间节点是否存在被取消的情况？如果存在中间节点被取消的情况，为了保持条件队列的正确性，应该及时移除这些被取消的节点，为啥不直接调用unlinkCancelledWaiters方法呢？
             *  回答2:
             *      这种设计是一种折中方案
             *      1.性能优先：不在每次添加等待者时都清理整个队列
             *      2.最终一致性：在关键操作如signal()和await()时，都会调用unlinkCancelledWaiters()确保队列一致性
             *      3.队列中的被取消节点最终会在以下场景被清理:
             *          3.1 当尾节点被发现已取消时
             *          3.2 当signal()方法被调用时，不会显式调用unlinkCancelledWaiters()处理已取消节点，而是通过doSignal()方法处理条件队列中的取消节点
             *          3.3 await()操作需要处理队列时
             *
             * TODO:
             *  疑问3:条件队列中的节点状态是何时设置为取消状态的呢？
             */
            if (t != null && t.waitStatus != Node.CONDITION) {
                unlinkCancelledWaiters();
                t = lastWaiter;
            }
            Node node = new Node(Thread.currentThread(), Node.CONDITION);
            if (t == null)
                firstWaiter = node;
            else
                t.nextWaiter = node;
            lastWaiter = node;
            return node;
        }

        /**
         * 移除并转移节点，直到遇到未取消的节点或null。
         * 从signal方法中分离出来部分是为了鼓励编译器内联无等待者的情况。
         * @param first (非null) 条件队列上的第一个节点
         */
        private void doSignal(Node first) {
            do {
                /**
                 * TODO:循环体对应代码块内容:
                 *  1.将第一个节点从条件队列中移除，断开与条件队列的链接
                 *  2.判断条件队列剩余节点状态，根据不同情况更新同步队列的状态
                 */
                if ( (firstWaiter = first.nextWaiter) == null)
                    lastWaiter = null;
                first.nextWaiter = null;
                /**
                 * TODO:
                 *  当前doSignal方法的作用是从条件队列最开始遍历，成功唤醒一个线程后直接返回，或者条件队列中没有节点可以处理。
                 *  这里do，while的处理逻辑:
                 *  1.如果transferForSignal方法返回true，表示节点成功转移到同步队列中，并唤醒了对应线程，可以直接返回
                 *  2.如果transferForSignal方法返回false，表示节点对应线程已经被其他线程直接调用interrupt方法唤醒了，但其对应节点仍在条件队列中，此时循环体的作用就是将该节点从条件队列中移除，但还需要继续遍历条件队列中的下一个节点进行唤醒，直到成功唤醒一个节点或条件队列为空
                 */
            } while (!transferForSignal(first) &&
                     (first = firstWaiter) != null);
        }

        /**
         * 移除并转移所有节点。
         * @param first （非null）条件队列上的第一个节点
         */
        private void doSignalAll(Node first) {
            lastWaiter = firstWaiter = null;
            do {
                Node next = first.nextWaiter;
                first.nextWaiter = null;
                transferForSignal(first);
                first = next;
            } while (first != null);
        }

        /**
         * 从条件队列中解除已取消的等待节点的链接。
         * 仅在持有锁时调用。当条件等待期间发生取消时调用此方法，以及在插入新的等待者时发现lastWaiter已被取消时也会调用。
         * 此方法对于避免在没有信号的情况下的垃圾保留是必要的。
         * 因此，即使它可能需要完全遍历，它仅在没有信号的情况下发生超时或取消时才会起作用。
         * 它遍历所有节点而不是在特定目标处停止，以解除所有指向垃圾节点的指针，而无需在取消风暴期间进行多次重新遍历。
         *
         * TODO:一句话总结:遍历条件队列，解除所有已取消的等待节点的链接。
         */
        private void unlinkCancelledWaiters() {
            /**
             * TODO
             *  变量说明:
             *      t: 表示当前遍历的节点
             *      trail: 表示遍历过程中最后一个状态为 Node.CONDITION 的有效节点（即未被取消的等待节点）
             *  该方法作用于条件队列，遍历整个条件队列，解除所有已取消的等待节点的链接。
             *  对应条件队列来说，已取消节点的是waitStatus != Node.CONDITION的节点，只要状态不是 Node.CONDITION，就表示该节点已被取消，需要从条件队列中移除。
             */
            Node t = firstWaiter;
            Node trail = null;
            while (t != null) {
                Node next = t.nextWaiter;
                if (t.waitStatus != Node.CONDITION) {
                    t.nextWaiter = null;
                    if (trail == null)
                        firstWaiter = next;
                    else
                        trail.nextWaiter = next;
                    if (next == null)
                        lastWaiter = trail;
                }
                else
                    trail = t;
                t = next;
            }
        }

        // public methods

        /**
         * 将等待时间最长的线程（如果存在）从此条件的等待队列移动到拥有锁的等待队列。
         *
         * @throws IllegalMonitorStateException 如果 {@link #isHeldExclusively}返回 {@code false}
         */
        public final void signal() {
            // 检查当前线程是否持有独占锁，如果没有持有锁却调用了signal方法，则是非法调用，直接抛出异常
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            Node first = firstWaiter;
            if (first != null)
                /**
                 * TODO:
                 *  给第一个等待的线程发出信号，实际具体操作如下:
                 *  1.改变第一个等待节点的状态，将其从条件队列中移除
                 *  2.将第一个等待节点转移到同步队列中
                 *  3.唤醒该节点对应线程
                 */
                doSignal(first);
        }

        /**
         * 将所有线程从此条件的等待队列移动到拥有锁的等待队列。
         *
         * @throws IllegalMonitorStateException 如果 {@link #isHeldExclusively}返回 {@code false}
         */
        public final void signalAll() {
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            Node first = firstWaiter;
            if (first != null)
                doSignalAll(first);
        }

        /**
         * 实现不可中断的条件等待。
         * <ol>
         * <li> 保存由 {@link #getState} 返回的锁状态。
         * <li> 调用 {@link #release} 并传入保存的状态作为参数，如果失败则抛出 IllegalMonitorStateException。
         * <li> 阻塞直到被通知。
         * <li> 通过调用专用版本的 {@link #acquire} 并传入保存的状态作为参数来重新获取。
         * </ol>
         */
        public final void awaitUninterruptibly() {
            Node node = addConditionWaiter();
            int savedState = fullyRelease(node);
            boolean interrupted = false;
            while (!isOnSyncQueue(node)) {
                LockSupport.park(this);
                if (Thread.interrupted())
                    interrupted = true;
            }
            if (acquireQueued(node, savedState) || interrupted)
                selfInterrupt();
        }

        /*
         * 对于可中断的等待，我们需要跟踪是抛出InterruptedException（如果在阻塞于条件时被中断），
         * 还是重新中断当前线程（如果在阻塞等待重新获取时被中断）。
         */

        /** 模式表示在退出等待时重新中断 */
        private static final int REINTERRUPT =  1;
        /** 模式表示在退出等待时抛出InterruptedException */
        private static final int THROW_IE    = -1;

        /**
         * 检查中断，
         * 如果在其他线程发出信号前，当前线程被中断则返回THROW_IE，
         * 如果在其他线程发出信号后，当前线程被中断则返回REINTERRUPT，
         * 如果当前线程未被中断则返回0。
         *
         * TODO:
         *  一句话总结:检查当前线程是否被中断，并根据中断状态返回不同的值。
         *  1.如果当前线程在signal之前被中断，则返回THROW_IE
         *  2.如果当前线程在signal之后被中断，则返回REINTERRUPT
         */
        private int checkInterruptWhileWaiting(Node node) {
            /**
             * TODO:
             *  下面这条代码的分解代码如下:
             *  <pre>
             *  {@code
             *  // 检查并清除当前线程的中断状态
             *  boolean wasInterrupted = Thread.interrupted();
             *  if (wasInterrupted) {
             *      // 如果线程被中断，检查中断是发生在signal之前还是之后
             *      boolean cancelledBeforeSignal = transferAfterCancelledWait(node);
             *      if (cancelledBeforeSignal) {
             *          // 中断发生在signal之前，应当抛出InterruptedException
             *          return THROW_IE;  // -1
             *      } else {
             *          // 中断发生在signal之后，应当仅重置中断状态
             *          return REINTERRUPT;  // 1
             *      }
             *  } else {
             *      // 线程未被中断
             *      return 0;
             *  }}
             *  <pre/>
             */
            return Thread.interrupted() ?
                (transferAfterCancelledWait(node) ? THROW_IE : REINTERRUPT) :
                0;
        }

        /**
         * 根据模式，抛出InterruptedException、重新中断当前线程或不做任何操作。
         */
        private void reportInterruptAfterWait(int interruptMode)
            throws InterruptedException {
            // 如果中断模式是THROW_IE，则抛出InterruptedException
            if (interruptMode == THROW_IE)
                throw new InterruptedException();
            // 如果中断模式是REINTERRUPT，则重新中断当前线程，设置中断标志位
            else if (interruptMode == REINTERRUPT)
                selfInterrupt();
        }

        /**
         * 实现可中断的条件等待。
         * <ol>
         * <li> 如果当前线程被中断，抛出InterruptedException。
         * <li> 保存由{@link #getState}返回的锁状态。
         * <li> 调用{@link #release}并传入保存的状态作为参数，如果失败则抛出IllegalMonitorStateException。
         * <li> 阻塞直到被通知或被中断。
         * <li> 通过调用专用版本的{@link #acquire}并传入保存的状态作为参数来重新获取锁。
         * <li> 如果在步骤4中被阻塞时被中断，则抛出InterruptedException。
         * </ol>
         */
        public final void await() throws InterruptedException {
            // 响应中断，直接抛异常
            if (Thread.interrupted())
                throw new InterruptedException();
            // 在条件队列尾部添加节点
            Node node = addConditionWaiter();
            // 释放同步状态，TODO:这里记录的savedState是当前线程获取锁的重入次数，因为当前线程使用该方法进行阻塞，当线程被唤醒后，在重新获取锁过程中需要恢复锁的重入次数
            int savedState = fullyRelease(node);
            int interruptMode = 0;
            /**
             * TODO:
             *  通过判断节点是否在同步队列中来进行自旋，循环中进行实际阻塞操作
             *  疑问:node节点不是在条件队列中吗？为什么要判断是否在同步队列中？
             *  回答:
             *      当前线程调用await方法时，当前线程会被阻塞，直到被唤醒或超时
             *      其他线程调用signal或signalAll方法时，会将当前线程对应node从条件队列转移到同步队列中
             */
            while (!isOnSyncQueue(node)) {
                LockSupport.park(this);
                /**
                 * TODO:
                 *  在循环体中，使用LockSupport.park方法进行阻塞等待，执行到这里时，说明当前线程已经被唤醒了，但唤醒原因可能有多种情况，具体情况如下：
                 *      1.当前线程被其他线程调用signal或signalAll方法单纯唤醒，属于正常情况
                 *      2.当前线程被其他线程直接调用unpark方法唤醒，属于非正常情况!!!注意，AQS框架没有考虑这种情况，因为这种情况是非正常情况，属于不规范的使用方式，属于程序员的错误
                 *      3.当前线程被其他线程直接调用interrupt方法中断唤醒，属于非正常情况
                 *  当前线程被唤醒后，需要根据AQS框架考虑的线程中断情况，需要进行中断检查，如果发生中断需要查明中断原因，并根据不同中断原因进行对应处理，根据线程被其他线程调用signal方法前后，中断情况有如下两种:
                 *      1.在其他线程调用signal或signalAll方法之前，其他线程直接调用interrupt方法中断当前线程，处理方式是抛出异常
                 *      2.在其他线程调用signal或signalAll方法之后，其他线程直接调用interrupt方法中断当前线程，处理方式是重新中断当前线程，设置中断标志位
                 *  下面if语句块的分析:
                 *      checkInterruptWhileWaiting方法会检查当前线程是否被中断，并根据中断情况进行处理
                 *      如果没有发生中断，说明是被其他线程调用signal或signalAll方法唤醒的，属于正常情况，无需处理
                 */
                if ((interruptMode = checkInterruptWhileWaiting(node)) != 0)
                    break;
            }
            /**
             * TODO:
             *  条件1: acquireQueued(node, savedState)，不论线程是被signal唤醒还是被中断唤醒，都会尝试重新获取锁，因为线程需要重新获取锁才能继续执行自己方法体的内容，如果不获取锁，线程就无法继续执行，完成其对应任务
             *        {@link #acquireQueued(Node, int)}方法的返回值是一个boolean值，表示当前线程是否在获取锁时被中断
             *        1.1 如果返回true，表示当前线程在获取锁时被中断了，此时需要继续判断条件2
             *        1.2 如果返回false，表示当前线程在获取锁时没有被中断，无需处理
             *  条件2: interruptMode != THROW_IE，判断当前线程在signal方法之前是否被中断
             *        2.1 如果结果为true，说明当前线程在signal方法之后被中断，需要重新中断当前线程，设置中断标志位
             *        2.2 如果结果为false，说明当前线程在signal方法之前被中断，需要抛出InterruptedException异常
             */
            if (acquireQueued(node, savedState) && interruptMode != THROW_IE)
                interruptMode = REINTERRUPT;
            /**
             * TODO:
             *  执行到这里时，说明当前线程已经被唤醒了，且已经通过acquireQueued方法获取到了锁，根据不同的唤醒情况进行处理:
             *      1.如果当前线程在signal方法之前被中断唤醒，根据checkInterruptWhileWaiting方法里面的内容，当前线程会将节点移动到同步队列中，但不会从条件队列中移除节点。
             *        此时条件node.nextWaiter != null就为true，需要调用unlinkCancelledWaiters方法将节点从条件队列中移除，从而使条件队列满足最终一致性。
             *      2.如果当前线程在signal方法之后被中断唤醒，根据checkInterruptWhileWaiting方法里面的内容，当前线程会将节点移动到同步队列中，并且从条件队列中移除节点。
             *        此时条件node.nextWaiter != null就为false，无需调用unlinkCancelledWaiters方法。
             *      3.特殊情况:
             *        当前线程在signal方法之前被中断唤醒，片刻后，存在其他线程调用了signal方法，将当前线程的节点已经被从条件队列中移除(实际移除动作发生在{@link ConditionObject#doSignal(Node)}方法的循环体中)，此时node.nextWaiter != null，无需调用unlinkCancelledWaiters方法。
             *        分析并发安全性问题:
             *          执行下面逻辑的时候，当前线程已经获取到了锁，所以在执行到这里之前一直在阻塞等待。
             *          由于signal方法不会释放锁，所以调用signal方法的线程会在完成转移节点到同步队列的操作之前，当前线程是会一直阻塞等待的，所以改变条件队列的操作是线程安全的。
             */
            if (node.nextWaiter != null)
                unlinkCancelledWaiters();
            // 如果线程被中断，则需要报告中断，reportInterruptAfterWait方法内部会根据不同的中断情况进行处理
            if (interruptMode != 0)
                reportInterruptAfterWait(interruptMode);
        }

        /**
         * 实现定时条件等待。
         * <ol>
         * <li> 如果当前线程被中断，抛出InterruptedException。
         * <li> 保存由{@link #getState}返回的锁状态。
         * <li> 调用{@link #release}并传入保存的状态作为参数，如果失败则抛出IllegalMonitorStateException。
         * <li> 阻塞直到被通知、被中断或超时。
         * <li> 通过调用专用版本的{@link #acquire}并传入保存的状态作为参数来重新获取锁。
         * <li> 如果在步骤4中被阻塞时被中断，则抛出InterruptedException。
         * </ol>
         */
        public final long awaitNanos(long nanosTimeout)
                throws InterruptedException {
            if (Thread.interrupted())
                throw new InterruptedException();
            Node node = addConditionWaiter();
            int savedState = fullyRelease(node);
            final long deadline = System.nanoTime() + nanosTimeout;
            int interruptMode = 0;
            while (!isOnSyncQueue(node)) {
                if (nanosTimeout <= 0L) {
                    transferAfterCancelledWait(node);
                    break;
                }
                if (nanosTimeout >= spinForTimeoutThreshold)
                    LockSupport.parkNanos(this, nanosTimeout);
                if ((interruptMode = checkInterruptWhileWaiting(node)) != 0)
                    break;
                nanosTimeout = deadline - System.nanoTime();
            }
            if (acquireQueued(node, savedState) && interruptMode != THROW_IE)
                interruptMode = REINTERRUPT;
            if (node.nextWaiter != null)
                unlinkCancelledWaiters();
            if (interruptMode != 0)
                reportInterruptAfterWait(interruptMode);
            return deadline - System.nanoTime();
        }

        /**
         * 实现绝对定时条件等待。
         * <ol>
         * <li> 如果当前线程被中断，抛出InterruptedException。
         * <li> 保存由{@link #getState}返回的锁状态。
         * <li> 调用{@link #release}并传入保存的状态作为参数，如果失败则抛出IllegalMonitorStateException。
         * <li> 阻塞直到被通知、被中断或超时。
         * <li> 通过调用专用版本的{@link #acquire}并传入保存的状态作为参数来重新获取锁。
         * <li> 如果在步骤4中被阻塞时被中断，则抛出InterruptedException。
         * <li> 如果在步骤4中被阻塞时超时，则返回false，否则返回true。
         * </ol>
         */
        public final boolean awaitUntil(Date deadline)
                throws InterruptedException {
            long abstime = deadline.getTime();
            if (Thread.interrupted())
                throw new InterruptedException();
            Node node = addConditionWaiter();
            int savedState = fullyRelease(node);
            boolean timedout = false;
            int interruptMode = 0;
            while (!isOnSyncQueue(node)) {
                if (System.currentTimeMillis() > abstime) {
                    timedout = transferAfterCancelledWait(node);
                    break;
                }
                LockSupport.parkUntil(this, abstime);
                if ((interruptMode = checkInterruptWhileWaiting(node)) != 0)
                    break;
            }
            if (acquireQueued(node, savedState) && interruptMode != THROW_IE)
                interruptMode = REINTERRUPT;
            if (node.nextWaiter != null)
                unlinkCancelledWaiters();
            if (interruptMode != 0)
                reportInterruptAfterWait(interruptMode);
            return !timedout;
        }

        /**
         * 实现定时条件等待。
         * <ol>
         * <li> 如果当前线程被中断，抛出InterruptedException。
         * <li> 保存由{@link #getState}返回的锁状态。
         * <li> 调用{@link #release}并传入保存的状态作为参数，如果失败则抛出IllegalMonitorStateException。
         * <li> 阻塞直到被通知、被中断或超时。
         * <li> 通过调用专用版本的{@link #acquire}并传入保存的状态作为参数来重新获取锁。
         * <li> 如果在步骤4中被阻塞时被中断，则抛出InterruptedException。
         * <li> 如果在步骤4中被阻塞时超时，则返回false，否则返回true。
         * </ol>
         */
        public final boolean await(long time, TimeUnit unit)
                throws InterruptedException {
            long nanosTimeout = unit.toNanos(time);
            if (Thread.interrupted())
                throw new InterruptedException();
            Node node = addConditionWaiter();
            int savedState = fullyRelease(node);
            final long deadline = System.nanoTime() + nanosTimeout;
            boolean timedout = false;
            int interruptMode = 0;
            while (!isOnSyncQueue(node)) {
                if (nanosTimeout <= 0L) {
                    timedout = transferAfterCancelledWait(node);
                    break;
                }
                if (nanosTimeout >= spinForTimeoutThreshold)
                    LockSupport.parkNanos(this, nanosTimeout);
                if ((interruptMode = checkInterruptWhileWaiting(node)) != 0)
                    break;
                nanosTimeout = deadline - System.nanoTime();
            }
            if (acquireQueued(node, savedState) && interruptMode != THROW_IE)
                interruptMode = REINTERRUPT;
            if (node.nextWaiter != null)
                unlinkCancelledWaiters();
            if (interruptMode != 0)
                reportInterruptAfterWait(interruptMode);
            return !timedout;
        }

        //  support for instrumentation

        /**
         * 如果此条件是由给定的同步对象创建的，则返回true。
         *
         * @return {@code true} 如果被拥有
         */
        final boolean isOwnedBy(AbstractQueuedSynchronizer sync) {
            return sync == AbstractQueuedSynchronizer.this;
        }

        /**
         * 查询是否有任何线程正在等待此条件。
         * 实现 {@link AbstractQueuedSynchronizer#hasWaiters(ConditionObject)}。
         *
         * @return {@code true} 如果有任何等待线程
         * @throws IllegalMonitorStateException 如果 {@link #isHeldExclusively}返回 {@code false}
         */
        protected final boolean hasWaiters() {
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            for (Node w = firstWaiter; w != null; w = w.nextWaiter) {
                if (w.waitStatus == Node.CONDITION)
                    return true;
            }
            return false;
        }

        /**
         * 返回等待此条件的线程数量的估计值。
         * 实现 {@link AbstractQueuedSynchronizer#getWaitQueueLength(ConditionObject)}。
         *
         * @return 估计的等待线程数
         * @throws IllegalMonitorStateException 如果 {@link #isHeldExclusively}返回 {@code false}
         */
        protected final int getWaitQueueLength() {
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            int n = 0;
            for (Node w = firstWaiter; w != null; w = w.nextWaiter) {
                if (w.waitStatus == Node.CONDITION)
                    ++n;
            }
            return n;
        }

        /**
         * 返回一个包含可能正在等待此条件的线程的集合。
         * 实现 {@link AbstractQueuedSynchronizer#getWaitingThreads(ConditionObject)}。
         *
         * @return 线程集合
         * @throws IllegalMonitorStateException 如果 {@link #isHeldExclusively}返回 {@code false}
         */
        protected final Collection<Thread> getWaitingThreads() {
            if (!isHeldExclusively())
                throw new IllegalMonitorStateException();
            ArrayList<Thread> list = new ArrayList<Thread>();
            for (Node w = firstWaiter; w != null; w = w.nextWaiter) {
                if (w.waitStatus == Node.CONDITION) {
                    Thread t = w.thread;
                    if (t != null)
                        list.add(t);
                }
            }
            return list;
        }
    }

    /**
     * 设置以支持compareAndSet。我们需要在此处进行原生实现：
     * 为了允许未来的增强，我们不能显式地继承AtomicInteger，否则这会是高效且有用的。
     * 所以，作为较小的恶果，我们使用hotspot内部API进行原生实现。
     * 同时，我们对其他可CAS操作的字段也做了同样处理（否则可以使用原子字段更新器来完成）。
     */
    private static final Unsafe unsafe = Unsafe.getUnsafe();
    private static final long stateOffset;
    private static final long headOffset;
    private static final long tailOffset;
    private static final long waitStatusOffset;
    private static final long nextOffset;

    static {
        try {
            stateOffset = unsafe.objectFieldOffset
                (AbstractQueuedSynchronizer.class.getDeclaredField("state"));
            headOffset = unsafe.objectFieldOffset
                (AbstractQueuedSynchronizer.class.getDeclaredField("head"));
            tailOffset = unsafe.objectFieldOffset
                (AbstractQueuedSynchronizer.class.getDeclaredField("tail"));
            waitStatusOffset = unsafe.objectFieldOffset
                (Node.class.getDeclaredField("waitStatus"));
            nextOffset = unsafe.objectFieldOffset
                (Node.class.getDeclaredField("next"));

        } catch (Exception ex) { throw new Error(ex); }
    }

    /**
     * CAS操作head字段。仅由enq方法使用。
     */
    private final boolean compareAndSetHead(Node update) {
        return unsafe.compareAndSwapObject(this, headOffset, null, update);
    }

    /**
     * CAS操作tail字段。仅由enq方法使用。
     */
    private final boolean compareAndSetTail(Node expect, Node update) {
        return unsafe.compareAndSwapObject(this, tailOffset, expect, update);
    }

    /**
     * CAS操作节点的waitStatus字段。
     */
    private static final boolean compareAndSetWaitStatus(Node node,
                                                         int expect,
                                                         int update) {
        return unsafe.compareAndSwapInt(node, waitStatusOffset,
                                        expect, update);
    }

    /**
     * CAS操作节点的next字段。
     */
    private static final boolean compareAndSetNext(Node node,
                                                   Node expect,
                                                   Node update) {
        return unsafe.compareAndSwapObject(node, nextOffset, expect, update);
    }
}
