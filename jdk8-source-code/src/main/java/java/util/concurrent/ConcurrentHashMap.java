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

import java.io.ObjectStreamField;
import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterator;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.LongBinaryOperator;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntBiFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongBiFunction;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/**
 * 一个支持检索完全并发和更新高并发的哈希表。
 * 该类遵循与{@link java.util.Hashtable}相同的功能规范，并包含对应于{@code Hashtable}每个方法的版本。
 * 然而，尽管所有操作都是线程安全的，检索操作并<em>不</em>需要锁定，并且<em>不</em>支持以阻止所有访问方式锁定整个表。
 * 对于依赖其线程安全性但不依赖其同步细节的程序，此类与{@code Hashtable}完全可互操作。
 *
 * <p>检索操作（包括{@code get}）通常不会阻塞，因此可能与更新操作（包括{@code put}和{@code remove}）重叠。
 * 检索反映最近<em>已完成</em>的更新操作在其开始时所持有的结果。
 * （更正式地说，对于给定键的更新操作与任何报告更新值的（非空）检索操作之间存在<em>happens-before</em>关系。）
 * 对于诸如{@code putAll}和{@code clear}之类的聚合操作，并发检索可能只反映部分条目的插入或删除。
 * 类似地，迭代器、分割迭代器和枚举返回的元素反映了哈希表在迭代器/枚举创建时或之后某个时刻的状态。
 * 它们<em>不会</em>抛出
 * {@link java.util.ConcurrentModificationException ConcurrentModificationException}。
 * 然而，迭代器设计为一次只能由一个线程使用。
 * 请记住，聚合状态方法的结果，包括{@code size}、{@code isEmpty}和{@code containsValue}，
 * 通常只在映射没有在其他线程中进行并发更新时才有用。
 * 否则，这些方法的结果反映瞬态，这可能足够用于监控或估计目的，但不适用于程序控制。
 *
 * <p>当发生太多碰撞时（即，具有不同哈希码但落入相同槽位的键，取模于表大小），表会动态扩展，
 * 预期平均效果是每个映射保持大约两个桶（对应于调整大小的0.75负载因子阈值）。
 * 随着映射的添加和删除，这个平均值周围可能会有很大的变化，但总体而言，这维持了哈希表普遍接受的时间/空间折衷。
 * 然而，调整这种或任何其他类型的哈希表的大小可能是一个相对较慢的操作。
 * 如果可能，最好提供一个大小估计作为可选的{@code initialCapacity}构造函数参数。
 * 另一个可选的{@code loadFactor}构造函数参数提供了通过指定表密度来自定义初始表容量的进一步方法，用于计算为给定数量元素分配的空间量。
 * 另外，为了与此类的先前版本兼容，构造函数可以选择指定预期的{@code concurrencyLevel}作为内部大小调整的附加提示。
 * 注意，使用许多完全相同{@code hashCode()}的键是减慢任何哈希表性能的确定方法。
 * 为了减轻影响，当键是{@link Comparable}时，此类可以使用键之间的比较顺序来帮助打破平局。
 *
 * <p>可以创建ConcurrentHashMap的{@link Set}投影（使用{@link #newKeySet()}或{@link #newKeySet(int)}），
 * 或者在只关注键并且映射值（可能是暂时的）不使用或全部采用相同映射值时查看（使用{@link #keySet(Object)}）。
 *
 * <p>ConcurrentHashMap可以通过使用{@link java.util.concurrent.atomic.LongAdder}
 * 值并通过{@link #computeIfAbsent computeIfAbsent}初始化来用作可扩展的频率映射（一种直方图或多重集合形式）。
 * 例如，要向{@code ConcurrentHashMap<String,LongAdder> freqs}添加计数，
 * 你可以使用{@code freqs.computeIfAbsent(k -> new LongAdder()).increment();}
 *
 * <p>此类及其视图和迭代器实现了{@link Map}和{@link Iterator}接口的所有<em>可选</em>方法。
 *
 * <p>与{@link Hashtable}类似但与{@link HashMap}不同，此类<em>不</em>允许使用{@code null}作为键或值。
 *
 * <p>ConcurrentHashMap支持一组顺序和并行批量操作，与大多数{@link Stream}方法不同，
 * 这些操作被设计为安全的，并且通常可以合理地应用于正在被其他线程并发更新的映射；
 * 例如，当计算共享注册表中值的快照摘要时。
 * 有三种类型的操作，每种有四种形式，接受带有键、值、条目和（键，值）参数和/或返回值的函数。
 * 由于ConcurrentHashMap的元素在任何特定方式上都没有排序，并且可能在不同的并行执行中以不同的顺序处理，
 * 所以提供的函数的正确性不应依赖于任何排序，也不应依赖于可能在计算过程中暂时变化的任何其他对象或值；
 * 除了forEach操作外，最好是无副作用的。
 * 对{@link java.util.Map.Entry}对象的批量操作不支持{@code setValue}方法。
 *
 * <ul>
 * <li> forEach: 对每个元素执行给定的操作。
 * 变体形式在执行操作之前对每个元素应用给定的转换。</li>
 *
 * <li> search: 返回在每个元素上应用给定函数的第一个可用的非空结果；
 * 当找到结果时跳过进一步搜索。</li>
 *
 * <li> reduce: 累积每个元素。提供的归约函数不能依赖于排序（更正式地说，它应该是结合的和可交换的）。
 * 有五种变体：
 *
 * <ul>
 *
 * <li> 普通归约。（对于（键，值）函数参数没有这种方法的形式，因为没有相应的返回类型。）</li>
 *
 * <li> 映射归约，累积应用于每个元素的给定函数的结果。</li>
 *
 * <li> 使用给定的基准值归约为标量双精度浮点数、长整数和整数。</li>
 *
 * </ul>
 * </li>
 * </ul>
 *
 * <p>这些批量操作接受一个{@code parallelismThreshold}参数。
 * 如果当前映射大小估计小于给定阈值，方法将顺序进行。
 * 使用{@code Long.MAX_VALUE}值将抑制所有并行性。
 * 使用{@code 1}的值将通过划分为足够的子任务以充分利用，
 * 用于所有并行计算的{@link ForkJoinPool#commonPool()}来实现最大并行性。
 * 通常，你一开始会选择这些极端值之一，然后测量使用介于两者之间的值的性能，这些值在开销与吞吐量之间进行权衡。
 *
 * <p>批量操作的并发属性源自ConcurrentHashMap的特性：
 * 从{@code get(key)}和相关访问方法返回的任何非空结果与相关的插入或更新操作之间存在happens-before关系。
 * 任何批量操作的结果反映了这些按元素关系的组合（但与整个映射相比不一定是原子的，除非已知它是静止的）。
 * 相反，因为映射中的键和值永远不为空，所以null可作为当前缺少任何结果的可靠原子指示符。
 * 为了维护这一特性，null作为所有非标量归约操作的隐式基础。
 * 对于双精度浮点数、长整数和整数版本，基础应该是当与任何其他值组合时返回该其他值的值（更正式地说，它应该是归约的单位元素）。
 * 大多数常见归约都具有这些特性；
 * 例如，使用基础0计算总和或使用基础MAX_VALUE计算最小值。
 *
 * <p>作为参数提供的搜索和转换函数同样应该返回null以表示缺少任何结果（在这种情况下它不被使用）。
 * 在映射归约的情况下，这还使转换可以充当过滤器，如果元素不应该被组合，则返回null（或者在原始特化的情况下，返回单位基础）。
 * 在将它们用于搜索或归约操作之前，你可以在这种"null表示现在没有任何东西"规则下自己组合它们，以创建复合转换和过滤。
 *
 * <p>接受和/或返回Entry参数的方法维持键值关联。
 * 例如，当查找具有最大值的键时，它们可能很有用。
 * 请注意，"plain" Entry参数可以使用{@code new AbstractMap.SimpleEntry(k,v)}提供。
 *
 * <p>批量操作可能会突然完成，抛出在应用提供的函数时遇到的异常。
 * 在处理此类异常时请记住，其他并发执行的函数也可能已经抛出异常，或者如果第一个异常没有发生，它们本来会抛出异常。
 *
 * <p>与顺序形式相比，并行形式的加速是常见的但不保证的。
 * 如果并行化计算的基础工作比计算本身更昂贵，那么涉及简短函数的小型映射上的并行操作可能比顺序形式执行得更慢。
 * 类似地，如果所有处理器都忙于执行不相关的任务，并行化可能不会导致太多实际并行性。
 *
 * <p>所有任务方法的所有参数都必须非空。
 *
 * <p>此类是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @since 1.5
 * @author Doug Lea
 * @param <K> 此映射维护的键的类型
 * @param <V> 映射值的类型
 */
public class ConcurrentHashMap<K,V> extends AbstractMap<K,V>
    implements ConcurrentMap<K,V>, Serializable {
    private static final long serialVersionUID = 7249069246763182397L;

    /**
     * 概述：
     *
     * 这个哈希表的主要设计目标是维持并发可读性（通常是get()方法，以及迭代器和相关方法），同时最小化更新冲突。
     * 次要目标是保持空间消耗与java.util.HashMap相当或更好，并支持多线程在空表上进行高初始插入率。
     *
     * 这个Map通常作为一个分桶（bucketed）哈希表。每个键值映射保存在一个Node中。
     * 大多数节点是基本Node类的实例，具有hash、key、value和next字段。
     * 然而，存在各种子类：TreeNodes排列在平衡树中，而不是链表中。
     * TreeBins保存TreeNodes集合的根。
     * ForwardingNodes在调整大小期间放置在桶的头部。
     * ReservationNodes用作在computeIfAbsent和相关方法中建立值时的占位符。
     * TreeBin、ForwardingNode和ReservationNode类型不持有普通用户键、值或哈希值，
     * 在搜索等过程中容易区分，因为它们有负的哈希字段和空的键值字段。
     * （这些特殊节点要么不常见，要么是临时的，所以携带一些未使用字段的影响可以忽略。）
     *
     * 表在第一次插入时懒初始化为2的幂大小。
     * 表中的每个桶通常包含一个Node链表（最常见的情况下，链表只有零个或一个Node）。
     * 表访问需要volatile/atomic读、写和CAS操作。
     * 因为没有其他方式可以在不添加进一步间接操作的情况下安排这点，我们使用了内部函数（sun.misc.Unsafe）操作。
     *
     * 我们使用Node哈希字段的最高位（符号位）作为控制用途 —— 由于寻址约束，无论如何它都是可用的。
     * 具有负哈希字段的节点在映射方法中被特殊处理或忽略。
     *
     * 向空桶中插入第一个节点（通过put或其变体）仅通过CAS操作将其放入桶中。
     * 这是大多数键/哈希分布下put操作的最常见情况。其他更新操作（插入、删除和替换）需要锁定。
     * 我们不想浪费空间为每个桶关联一个独特的锁对象，因此使用桶链表的第一个节点本身作为锁。
     * 这些锁的锁定支持依赖于内建的"synchronized"监视器。
     *
     * 仅使用链表的第一个节点作为锁是不够的：
     * 当节点被锁定时，任何更新必须首先验证锁定后它仍然是第一个节点，如果不是则重试。
     * 因为新节点总是附加到链表末尾，一旦节点成为桶中的第一个，它就会一直是第一个，直到被删除或桶在调整大小时失效。
     *
     * 每桶锁的主要缺点是，当同一个锁保护的桶链表中其他节点的更新操作可能会停滞，例如当用户equals()或映射函数耗时较长时。
     * 然而，统计上，在随机哈希码下，这不是一个常见问题。
     * 理想情况下，桶中节点的频率遵循泊松分布（http://en.wikipedia.org/wiki/Poisson_distribution），
     * 平均参数约为0.5，考虑到0.75的调整大小阈值，尽管由于调整粒度的原因方差较大。
     * 忽略方差，链表大小k的期望出现次数为
     * (exp(-0.5) * pow(0.5, k) / factorial(k))。
     * 前几个值是：
     *
     * 0:    0.60653066
     * 1:    0.30326533
     * 2:    0.07581633
     * 3:    0.01263606
     * 4:    0.00157952
     * 5:    0.00015795
     * 6:    0.00001316
     * 7:    0.00000094
     * 8:    0.00000006
     * 更多: 不到千万分之一
     *
     * 在随机哈希下，两个线程访问不同元素的锁竞争概率大约为
     * 1 / (8 * #elements)。
     *
     * 实践中遇到的实际哈希码分布有时会显著偏离均匀随机性。
     * 这包括当N > (1<<30)的情况，因此一些键必然会发生碰撞。
     * 类似地，对于愚蠢或恶意用途，多个键被设计为具有相同的哈希码或仅在被屏蔽的高位上有所不同。
     * 因此，我们使用一种次要策略，当桶中的节点数超过阈值时应用。
     * 这些TreeBins使用平衡树来保存节点（一种专门的红黑树形式），将搜索时间限制为O(log N)。
     * TreeBin中的每个搜索步骤至少比常规链表慢两倍，但考虑到N不能超过(1<<64)（否则将耗尽地址），
     * 这将搜索步骤、锁定持有时间等限制在合理的常数范围内（最坏情况下每次操作检查约100个节点），
     * 只要键是可比较的（这很常见 -- String，Long等）。
     * TreeBin节点（TreeNodes）还维护与常规节点相同的"next"遍历指针，因此可以在迭代器中以相同的方式遍历。
     *
     * 当占用率超过百分比阈值时（名义上为0.75，但见下文），表会调整大小。
     * 任何注意到桶已满的线程都可以在启动线程分配并设置替换数组后协助调整大小。
     * 然而，这些其他线程可能会继续插入等，而不是停滞。
     * TreeBins的使用保护我们免受在调整大小过程中过度填充的最坏情况影响。
     * 调整大小通过一个接一个地将桶从表转移到下一个表来进行。
     * 但是，线程在转移前要求小块索引（通过transferIndex字段），从而减少竞争。
     * 字段sizeCtl中的代表标记确保调整大小不会重叠。
     * 因为我们使用2次幂扩展，每个桶中的元素必须保持在相同索引位置，或者以2的幂偏移移动。
     * 我们通过捕获旧节点可以被重用的情况，消除了不必要的节点创建，因为它们的next字段不会改变。
     * 平均而言，当表容量加倍时，只有约六分之一的节点需要克隆。
     * 它们替换的节点将在不再被可能正在并发遍历表的任何读取线程引用后立即可垃圾回收。
     * 转移后，旧表桶仅包含一个特殊的转发节点（hash字段为"MOVED"），其键是下一个表。
     * 当遇到转发节点时，访问和更新操作重新启动，使用新表。
     *
     * 每个桶转移需要其桶锁，在调整大小时可能会因等待锁而停滞。
     * 然而，因为其他线程可以加入并帮助调整大小，而不是竞争锁，随着调整进展，平均聚合等待时间变短。
     * 转移操作还必须确保任何遍历可以使用旧表和新表中所有可访问的桶。
     * 这部分通过从最后一个桶（table.length - 1）向上朝第一个桶进行来安排。
     * 当看到转发节点时，遍历（参见Traverser类）安排移动到新表，而不重新访问节点。
     * 为确保即使在无序移动时也不会跳过中间节点，在遍历过程中首次遇到转发节点时会创建一个栈（参见TableStack类），以便在稍后处理当前表时维护其位置。
     * 这些保存/恢复机制的需求相对较少，但当遇到一个转发节点时，通常会遇到更多。
     * 因此，Traverser使用简单的缓存方案来避免创建太多新的TableStack节点。
     * （感谢Peter Levart建议在这里使用栈。）
     *
     * 遍历方案还适用于桶范围的部分遍历（通过备用Traverser构造函数），以支持分区聚合操作。
     * 此外，只读操作如果曾转发到空表就会放弃，这为关闭式清除提供支持，目前尚未实现。
     *
     * 延迟表初始化最小化首次使用前的占用空间，并避免第一个操作来自putAll、带映射参数的构造函数或反序列化时的调整大小。
     * 这些情况尝试覆盖初始容量设置，但在竞争情况下无害地失效。
     *
     * 元素计数使用LongAdder的一种特殊化。
     * 我们需要合并一个特殊化，而不仅仅使用LongAdder，以访问导致创建多个CounterCells的隐式竞争感知。
     * 计数器机制避免更新时的竞争，但在并发访问期间如果频繁读取，可能会遇到缓存抖动。
     * 为避免过于频繁的读取，只有当向已经包含两个或更多节点的桶添加时，才会尝试在竞争下调整大小。
     * 在均匀哈希分布下，这在阈值处发生的概率约为13%，意味着仅约1/8的put操作检查阈值（且调整大小后，更少的操作会这样做）。
     *
     * TreeBins对搜索和相关操作使用特殊形式的比较（这是我们不能使用现有集合如TreeMaps的主要原因）。
     * TreeBins包含可比较元素，但也可能包含其他元素，以及可比较但不一定为同一T可比较的元素，因此我们无法在它们之间调用compareTo。
     * 为解决这个问题，树主要按哈希值排序，然后在适用的情况下按Comparable.compareTo顺序排序。
     * 在节点查找时，如果元素不可比较或比较结果为0，则在哈希值相等的情况下可能需要搜索左右子节点。
     * （这对应于如果所有元素都不可比较并且有相等哈希值时所需的完整链表搜索。）
     * 在插入时，为保持重新平衡过程中的总体排序（或此处所需的接近度），我们比较类和identityHashCodes作为决胜手段。
     * 红黑平衡代码更新自pre-jdk-collections
     * （http://gee.cs.oswego.edu/dl/classes/collections/RBCell.java），
     * 基于Cormen，Leiserson和Rivest的《算法导论》（CLR）。
     *
     * TreeBins还需要额外的锁定机制。虽然即使在更新期间读取者总能遍历链表，
     * 树的遍历则不然，主要是因为可能改变根节点和/或其链接的树旋转。
     * TreeBins包含一个简单的读写锁机制，寄生于主要的桶同步策略上：
     * 与插入或删除相关的结构调整已经是桶锁定的（因此不能与其他写者冲突），但必须等待进行中的读者完成。
     * 由于只能有一个这样的等待者，我们使用一个简单的方案，使用单个"waiter"字段来阻塞写者。然而，读者从不需要阻塞。
     * 如果持有根锁，它们沿着慢速遍历路径（通过next指针）前进，直到锁变为可用或链表耗尽，以先到者为准。
     * 这些情况不快，但最大化了总体预期吞吐量。
     *
     * 维护与此类之前版本的API和序列化兼容性引入了几个奇怪之处。
     * 主要是：我们保留了未使用但涉及concurrencyLevel的构造函数参数不变。
     * 我们接受loadFactor构造函数参数，但仅将其应用于初始表容量（这是我们能保证履行它的唯一时机）。
     * 我们还声明了一个未使用的"Segment"类，仅在序列化时以最小形式实例化。
     *
     * 此外，仅为与此类之前版本兼容，它扩展了AbstractMap，尽管其所有方法都被重写，所以这只是无用的包袱。
     *
     * 这个文件的组织方式使阅读时比其他方式更容易跟踪：
     * 首先是主要静态声明和实用工具，然后是字段，
     * 然后是主要公共方法（将多个公共方法因子分解为内部方法），
     * 然后是大小调整方法、树、遍历器和批量操作。
     */

    /* ---------------- Constants -------------- */

    /**
     * 可能的最大表容量。这个值必须恰好是1<<30，
     * 以保持在2的幂大小的Java数组分配和索引边界之内，
     * 并且是必需的，因为32位哈希字段的最高两位用于控制目的。
     */
    private static final int MAXIMUM_CAPACITY = 1 << 30;

    /**
     * 默认初始表容量。
     * 必须是2的幂(即，至少为1)且最多为MAXIMUM_CAPACITY。
     */
    private static final int DEFAULT_CAPACITY = 16;

    /**
     * 最大可能的（非2的幂）数组大小。
     * toArray和相关方法需要使用。
     */
    static final int MAX_ARRAY_SIZE = Integer.MAX_VALUE - 8;

    /**
     * 此表的默认并发级别。
     * 未被使用，但为了与此类的早期版本兼容而定义。
     */
    private static final int DEFAULT_CONCURRENCY_LEVEL = 16;

    /**
     * 此表的负载因子。在构造函数中覆盖此值仅影响初始表容量。
     * 通常不使用实际浮点值 -- 使用诸如 {@code n - (n >>> 2)}
     * 这样的表达式来表示相关的调整大小阈值会更简单。
     */
    private static final float LOAD_FACTOR = 0.75f;

    /**
     * 使用树而非链表作为桶的节点数阈值。
     * 当向一个至少包含这么多节点的桶中添加元素时，桶会被转换为树结构。
     * 该值必须大于2，并且应该至少为8，以配合树在收缩时转换回普通桶的相关假设。
     */
    static final int TREEIFY_THRESHOLD = 8;

    /**
     * 在调整大小操作期间取消树化（拆分）桶的节点数阈值。
     * 应该小于TREEIFY_THRESHOLD，并且最多为6，以便与移除操作下的收缩检测相匹配。
     */
    static final int UNTREEIFY_THRESHOLD = 6;

    /**
     * 可能树化的最小表容量。
     * （否则，如果一个桶中有太多节点，就会调整表的大小。）
     * 该值应该至少为4 * TREEIFY_THRESHOLD，以避免调整大小和树化阈值之间的冲突。
     */
    static final int MIN_TREEIFY_CAPACITY = 64;

    /**
     * 每个转移步骤的最小重新装箱数量。范围被细分以允许多个调整大小线程。
     * 该值作为下界，以避免调整大小的线程遇到过度的内存争用。
     * 该值应该至少为 DEFAULT_CAPACITY。
     */
    private static final int MIN_TRANSFER_STRIDE = 16;

    /**
     * 在sizeCtl中用于生成戳的位数。
     * 对于32位数组，必须至少为6位。
     */
    private static int RESIZE_STAMP_BITS = 16;

    /**
     * 可以帮助调整大小的最大线程数量。
     * 必须适合 32 - RESIZE_STAMP_BITS 位。
     */
    private static final int MAX_RESIZERS = (1 << (32 - RESIZE_STAMP_BITS)) - 1;

    /**
     * 在sizeCtl中记录大小标记的位移量。
     */
    private static final int RESIZE_STAMP_SHIFT = 32 - RESIZE_STAMP_BITS;

    /**
     * 节点哈希字段的编码。具体解释见上文。
     */
    static final int MOVED     = -1; // 用于迁移节点使用的哈希值
    static final int TREEBIN   = -2; // 树的根节点的哈希值
    static final int RESERVED  = -3; // 用于临时保留的哈希值
    /**
     * TODO:
     *  计算普通节点的哈希值时使用的掩码，最高位为0，其余位全为1。
     *  在{@link #spread(int)}中计算普通节点hash值时进行了与运算，保证运算结果为正数。
     *  因为负数hash值有其他含义，见上述{@link #MOVED}，{@link #TREEBIN}，{@link #RESERVED}特殊变量。
     */
    static final int HASH_BITS = 0x7fffffff;

    /** CPU的数量，用于对某些大小进行限制 */
    static final int NCPU = Runtime.getRuntime().availableProcessors();

    /** 为了序列化兼容性。*/
    private static final ObjectStreamField[] serialPersistentFields = {
        new ObjectStreamField("segments", Segment[].class),
        new ObjectStreamField("segmentMask", Integer.TYPE),
        new ObjectStreamField("segmentShift", Integer.TYPE)
    };

    /* ---------------- Nodes -------------- */

    /**
     * 键值条目。
     * 此类永远不会作为用户可变的Map.Entry导出（即支持setValue的那种；参见下面的MapEntry），
     * 但可用于批量任务中的只读遍历。
     * Node的具有负哈希字段的子类是特殊的，包含null键和值（但永远不会被导出）。
     * 否则，键和值永远不为null。
     */
    static class Node<K,V> implements Map.Entry<K,V> {
        final int hash;
        final K key;
        volatile V val;
        volatile Node<K,V> next;

        Node(int hash, K key, V val, Node<K,V> next) {
            this.hash = hash;
            this.key = key;
            this.val = val;
            this.next = next;
        }

        public final K getKey()       { return key; }
        public final V getValue()     { return val; }
        public final int hashCode()   { return key.hashCode() ^ val.hashCode(); }
        public final String toString(){ return key + "=" + val; }
        public final V setValue(V value) {
            throw new UnsupportedOperationException();
        }

        public final boolean equals(Object o) {
            Object k, v, u; Map.Entry<?,?> e;
            return ((o instanceof Map.Entry) &&
                    (k = (e = (Map.Entry<?,?>)o).getKey()) != null &&
                    (v = e.getValue()) != null &&
                    (k == key || k.equals(key)) &&
                    (v == (u = val) || v.equals(u)));
        }

        /**
         * 对map.get()的虚拟化支持；在子类中被重写。
         */
        Node<K,V> find(int h, Object k) {
            Node<K,V> e = this;
            if (k != null) {
                do {
                    K ek;
                    if (e.hash == h &&
                        ((ek = e.key) == k || (ek != null && k.equals(ek))))
                        return e;
                } while ((e = e.next) != null);
            }
            return null;
        }
    }

    /* ---------------- Static utilities -------------- */

    /**
     * 将哈希值的高位比特向下扩散（通过异或运算）到低位，并强制最高位为0。
     * 由于表使用2的幂掩码，仅在当前掩码以上位置有差异的哈希集合将始终发生冲突。
     * （已知的例子包括在小型表中持有连续整数的Float键集合。）
     * 因此，我们应用一种变换，将高位比特的影响向下扩散。
     * 在速度、实用性和比特扩散质量之间存在权衡。
     * 由于许多常见的哈希集合已经具有合理的分布（因此不会从扩散中受益），并且由于我们使用树结构处理桶中的大量冲突，
     * 我们只是以最简单的方式异或一些移位的位，以减少系统性的损失，
     * 同时还能将原本因表边界限制而永远不会用于索引计算的最高位的影响纳入考虑。
     */
    static final int spread(int h) {
        return (h ^ (h >>> 16)) & HASH_BITS;
    }

    /**
     * 返回给定所需容量的二次幂表大小。
     * 参见《Hacker's Delight》，第3.2节
     */
    private static final int tableSizeFor(int c) {
        int n = c - 1;
        n |= n >>> 1;
        n |= n >>> 2;
        n |= n >>> 4;
        n |= n >>> 8;
        n |= n >>> 16;
        return (n < 0) ? 1 : (n >= MAXIMUM_CAPACITY) ? MAXIMUM_CAPACITY : n + 1;
    }

    /**
     * 如果x的形式为"class C implements Comparable<C>"，则返回x的Class，否则返回null。
     */
    static Class<?> comparableClassFor(Object x) {
        if (x instanceof Comparable) {
            Class<?> c; Type[] ts, as; Type t; ParameterizedType p;
            if ((c = x.getClass()) == String.class) // bypass checks
                return c;
            if ((ts = c.getGenericInterfaces()) != null) {
                for (int i = 0; i < ts.length; ++i) {
                    if (((t = ts[i]) instanceof ParameterizedType) &&
                        ((p = (ParameterizedType)t).getRawType() ==
                         Comparable.class) &&
                        (as = p.getActualTypeArguments()) != null &&
                        as.length == 1 && as[0] == c) // type arg is c
                        return c;
                }
            }
        }
        return null;
    }

    /**
     * 如果x匹配kc（k的筛选后的可比较类），则返回k.compareTo(x)，否则返回0。
     */
    @SuppressWarnings({"rawtypes","unchecked"}) // for cast to Comparable
    static int compareComparables(Class<?> kc, Object k, Object x) {
        return (x == null || x.getClass() != kc ? 0 :
                ((Comparable)k).compareTo(x));
    }

    /* ---------------- Table element access -------------- */

    /**
     * 用于表元素以及在调整大小时正在进行中的下一个表的元素都使用了Volatile访问方法。
     * 对tab参数的所有使用都必须由调用者进行空值检查。
     * 所有调用者还会偏执地预先检查tab的长度不为零（或等效检查），
     * 从而确保任何采用哈希值与(length - 1)相与形式的索引参数是有效索引。
     * 请注意，为了在用户任意并发错误方面保持正确，这些检查必须在局部变量上操作，这解释了下面一些看起来奇怪的内联赋值。
     * 注意，对setTabAt的调用总是发生在锁定区域内，
     * 因此原则上只需要释放顺序，而不是完整的volatile语义，
     * 但目前被编码为volatile写入，以保持保守性。
     */

    @SuppressWarnings("unchecked")
    // TODO:一句话总结，获取表中指定索引位置的节点，即获取 Node[]中第 i个 Node
    static final <K,V> Node<K,V> tabAt(Node<K,V>[] tab, int i) {
        return (Node<K,V>)U.getObjectVolatile(tab, ((long)i << ASHIFT) + ABASE);
    }

    // TODO:一句话总结，比较并交换表中指定索引位置的节点，即cas修改Node[]中第i个Node的值，c为旧值，v为新值
    static final <K,V> boolean casTabAt(Node<K,V>[] tab, int i,
                                        Node<K,V> c, Node<K,V> v) {
        return U.compareAndSwapObject(tab, ((long)i << ASHIFT) + ABASE, c, v);
    }

    // TODO:一句话总结，设置表中指定索引位置的节点，即直接修改Node[]中第i个Node的值，v为新值
    static final <K,V> void setTabAt(Node<K,V>[] tab, int i, Node<K,V> v) {
        U.putObjectVolatile(tab, ((long)i << ASHIFT) + ABASE, v);
    }

    /* ---------------- Fields -------------- */

    /**
     * 存储桶的数组。在第一次插入时延迟初始化。
     * 大小始终是2的幂。可被迭代器直接访问。
     *
     * TODO:一句话总结，散列表。
     */
    transient volatile Node<K,V>[] table;

    /**
     * 要使用的下一个表; 仅在调整大小期间非空。
     *
     * TODO:一句话总结，扩容时的新表。
     */
    private transient volatile Node<K,V>[] nextTable;

    /**
     * 基础计数器值，主要在没有竞争时使用，但也作为表初始化竞争期间的后备选项。通过CAS更新。
     */
    private transient volatile long baseCount;

    /**
     * 表初始化和调整大小控制。当为负数时，表正在初始化或调整大小：
     * -1表示初始化，否则为-(1 + 活动调整大小线程的数量)。
     * 当table为null时，保存创建时使用的初始表大小，或者为0表示默认大小。
     * 初始化后，保存下一个元素计数值，超过该值时将调整表的大小。
     *
     * TODO:
     *  总结内容如下:
     *      1.sizeCtl = -1时，表示正在初始化散列表。
     *      2.sizeCtl < -1时，表示正在进行扩容操作。
     *      3.sizeCtl = 0时，表示散列表没有初始化。
     *      4.sizeCtl > 0时，散列表已经初始化，则表示散列表的扩容阈值。
     */
    private transient volatile int sizeCtl;

    /**
     * 调整大小时要分割的下一个表索引（加一）。
     */
    private transient volatile int transferIndex;

    /**
     * 自旋锁（通过CAS锁定），用于调整大小和/或创建CounterCells时使用。
     */
    private transient volatile int cellsBusy;

    /**
     * 计数单元格的表。当非空时，大小是2的幂。
     */
    private transient volatile CounterCell[] counterCells;

    // views
    private transient KeySetView<K,V> keySet;
    private transient ValuesView<K,V> values;
    private transient EntrySetView<K,V> entrySet;


    /* ---------------- Public operations -------------- */

    /**
     * 创建一个新的、空的映射，使用默认的初始表大小（16）。
     */
    public ConcurrentHashMap() {
    }

    /**
     * 创建一个新的、空的映射，初始表大小能够容纳指定数量的元素，而无需动态调整大小。
     *
     * @param initialCapacity 实现执行内部大小调整以容纳这么多元素。
     * @throws IllegalArgumentException 如果元素的初始容量为负数
     */
    public ConcurrentHashMap(int initialCapacity) {
        if (initialCapacity < 0)
            throw new IllegalArgumentException();
        int cap = ((initialCapacity >= (MAXIMUM_CAPACITY >>> 1)) ?
                   MAXIMUM_CAPACITY :
                   tableSizeFor(initialCapacity + (initialCapacity >>> 1) + 1));
        this.sizeCtl = cap;
    }

    /**
     * 创建一个具有与给定映射相同映射关系的新映射。
     *
     * @param m 给定的映射
     */
    public ConcurrentHashMap(Map<? extends K, ? extends V> m) {
        this.sizeCtl = DEFAULT_CAPACITY;
        putAll(m);
    }

    /**
     * 创建一个新的、空的映射，其初始表大小基于给定的元素数量（{@code initialCapacity}）和初始表密度（{@code loadFactor}）。
     *
     * @param initialCapacity 初始容量。实现会根据指定的负载因子执行内部大小调整以容纳这么多元素。
     * @param loadFactor 负载因子（表密度），用于确定初始表大小
     * @throws IllegalArgumentException 如果元素的初始容量为负数或负载因子不是正数
     *
     * @since 1.6
     */
    public ConcurrentHashMap(int initialCapacity, float loadFactor) {
        this(initialCapacity, loadFactor, 1);
    }

    /**
     * 创建一个新的、空的映射，其初始表大小基于给定的元素数量（{@code initialCapacity}）、表密度（{@code loadFactor}），
     * 以及并发更新线程的数量（{@code concurrencyLevel}）。
     *
     * @param initialCapacity 初始容量。实现会根据指定的负载因子执行内部大小调整以容纳这么多元素。
     * @param loadFactor 负载因子（表密度），用于确定初始表大小
     * @param concurrencyLevel 估计的并发更新线程数量。实现可能会将此值用作大小调整提示。
     * @throws IllegalArgumentException 如果初始容量为负数或负载因子或并发级别不是正数
     */
    public ConcurrentHashMap(int initialCapacity,
                             float loadFactor, int concurrencyLevel) {
        if (!(loadFactor > 0.0f) || initialCapacity < 0 || concurrencyLevel <= 0)
            throw new IllegalArgumentException();
        if (initialCapacity < concurrencyLevel)   // Use at least as many bins
            initialCapacity = concurrencyLevel;   // as estimated threads
        long size = (long)(1.0 + (long)initialCapacity / loadFactor);
        int cap = (size >= (long)MAXIMUM_CAPACITY) ?
            MAXIMUM_CAPACITY : tableSizeFor((int)size);
        this.sizeCtl = cap;
    }

    // Original (since JDK1.2) Map methods

    /**
     * {@inheritDoc}
     */
    public int size() {
        long n = sumCount();
        return ((n < 0L) ? 0 :
                (n > (long)Integer.MAX_VALUE) ? Integer.MAX_VALUE :
                (int)n);
    }

    /**
     * {@inheritDoc}
     */
    public boolean isEmpty() {
        return sumCount() <= 0L; // ignore transient negative values
    }

    /**
     * 返回指定键所映射到的值，如果此映射不包含该键的映射关系，则返回 {@code null}。
     *
     * <p>更正式地说，如果此映射包含从键{@code k} 到值 {@code v} 的映射关系，
     * 使得 {@code key.equals(k)}，则此方法返回 {@code v}；否则返回{@code null}。（最多只能有一个这样的映射关系。）
     *
     * @throws NullPointerException 如果指定的键为 null
     */
    public V get(Object key) {
        /**
         * TODO:
         *  变量说明:
         *      tab: 当前的散列表
         *      e: 当前桶中的第一个节点
         *      p: 查询到的节点
         *      n: 散列表的长度
         *      eh: 当前桶中第一个节点的哈希值
         *      ek: 当前桶中第一个节点的键
         */
        Node<K,V>[] tab; Node<K,V> e, p; int n, eh; K ek;
        // 计算哈希值
        int h = spread(key.hashCode());
        // TODO:计算当前key的桶索引位置，获取当前桶中的第一个节点e，判断第一个节点是否为null
        if ((tab = table) != null && (n = tab.length) > 0 &&
            (e = tabAt(tab, (n - 1) & h)) != null) {
            /**
             * TODO:
             *  疑问:该if条件为什么要判断eh == h呢？通过传入key的哈希值计算到当前桶的索引位置，那么当前桶的所有节点的哈希值不应该是相同的吗？
             *  回答:因为存在不同hash值的key可能会被映射到同一个桶中，所以这里需要判断第一个节点e的哈希值eh是否等于当前key的哈希值h。
             */
            if ((eh = e.hash) == h) {
                // TODO:进一步判断当前桶的第一个节点e的key是否等于传入的key，因为存在不同key的hash值相同的情况，所以需要进一步判断key是否相等。
                if ((ek = e.key) == key || (ek != null && key.equals(ek)))
                    return e.val;
            }
            // TODO:如果第一个节点e的哈希值eh小于0，说明当前桶是一个转发节点ForwardingNode或树头节点TreeBin，需要调用特殊节点的find方法查找对应的值。
            else if (eh < 0)
                return (p = e.find(h, key)) != null ? p.val : null;
            // TODO:执行到这里时，说明当前桶是正常链表结构，直接遍历链表查找对应的值。
            while ((e = e.next) != null) {
                if (e.hash == h &&
                    ((ek = e.key) == key || (ek != null && key.equals(ek))))
                    return e.val;
            }
        }
        return null;
    }

    /**
     * 测试指定的对象是否是此表中的键。
     *
     * @param  key 可能的键
     * @return {@code true} 当且仅当指定的对象是此表中的键（由{@code equals}方法确定）时返回true；否则返回{@code false}
     * @throws NullPointerException 如果指定的键为null
     */
    public boolean containsKey(Object key) {
        return get(key) != null;
    }

    /**
     * 如果此映射将一个或多个键映射到指定的值，则返回{@code true}。
     * 注意：此方法可能需要对映射进行完整遍历，比方法{@code containsKey}慢得多。
     *
     * @param value 测试在此映射中存在的值
     * @return {@code true} 如果此映射将一个或多个键映射到指定的值
     * @throws NullPointerException 如果指定的值为null
     */
    public boolean containsValue(Object value) {
        if (value == null)
            throw new NullPointerException();
        Node<K,V>[] t;
        if ((t = table) != null) {
            Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
            for (Node<K,V> p; (p = it.advance()) != null; ) {
                V v;
                if ((v = p.val) == value || (v != null && value.equals(v)))
                    return true;
            }
        }
        return false;
    }

    /**
     * 将指定的键映射到此表中的指定值。
     * 键和值都不能为null。
     *
     * <p>可以通过使用等于原始键的键调用{@code get}方法来检索该值。
     *
     * @param key 与指定值相关联的键
     * @param value 要与指定键相关联的值
     * @return 先前与{@code key}关联的值，如果{@code key}没有映射关系，则返回{@code null}
     * @throws NullPointerException 如果指定的键或值为null
     */
    public V put(K key, V value) {
        return putVal(key, value, false);
    }

    /**
     * put 和 putIfAbsent 方法的具体实现。
     * TODO:当put操作是更新操作时，如果onlyIfAbsent为false，则会用新值覆盖旧值；如果onlyIfAbsent为true，则不会覆盖旧值。
     */
    final V putVal(K key, V value, boolean onlyIfAbsent) {
        // 参数检验
        if (key == null || value == null) throw new NullPointerException();
        // 计算哈希值，其中spread方法会综合高位低位，具有更好的 hash性
        int hash = spread(key.hashCode());
        int binCount = 0;
        for (Node<K,V>[] tab = table;;) {
            /**
             * TODO:
             *  疑问:为啥tab变量只在循环前赋值？而不是同其他变量一样在循环体内部每次都赋值？在循环体内部赋值不是更好应对并发情况吗？
             *  变量说明:
             *      tab: 当前的表数组
             *      n: 当前散列表的长度
             *      i: 根据当前键值对Entry，计算其在散列表中的桶索引位置
             *      f: 当前桶中的第一个节点
             *      fh: 当前桶中第一个节点的哈希值
             */
            Node<K,V> f; int n, i, fh;
            // TODO:如果if条件为true，说明当前散列表未初始化或长度为0，则需要初始化散列表
            if (tab == null || (n = tab.length) == 0)
                tab = initTable();
            // TODO:执行到这里时，说明散列表已经初始化且长度不为0，则接下来进行插入操作
            /**
             * TODO:
             *  该else if分支的逻辑:
             *      1.首先计算当前键值对的桶索引位置i
             *      2.然后使用{@link #tabAt}方法获取当前桶位置i的第一个节点f
             *      3.最后判断当前桶位置i的第一个节点f是否为null。
             *        如果f为null，则内部尝试使用CAS方式，将当前键值对作为新节点插入到桶位置i中。如果插入成功，则跳出循环。如果插入失败，则继续循环。
             */
            else if ((f = tabAt(tab, i = (n - 1) & hash)) == null) {
                if (casTabAt(tab, i, null,
                             new Node<K,V>(hash, key, value, null)))
                    break;                   // no lock when adding to empty bin
            }
            /**
             * TODO:
             *  如果当前桶的第一个节点f不为null，且f的hash值为MOVED，说明其他线程正在进行扩容操作，正在转移节点。
             *  当前线程可以调用helpTransfer方法，帮助完成转移节点操作。完成之后，继续循环。
             */
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                // TODO:执行到这里时，说明当前桶位置存在节点，且其他线程没有进行扩容操作。此时不能确定当前桶是正常链表结构，还是树结构。
                V oldVal = null;
                // TODO:锁住当前桶，防止其他线程对该桶进行操作。
                synchronized (f) {
                    // TODO:双重检查，可能存在其他线程改变了当前桶位置i的第一个节点f。
                    if (tabAt(tab, i) == f) {
                        // TODO:如第一个节点的hash值fh>=0，则是整数，说明节点是正常链表节点。
                        if (fh >= 0) {
                            binCount = 1;
                            for (Node<K,V> e = f;; ++binCount) {
                                K ek;
                                // TODO:如果该if条件为true，说明是更新操作。
                                if (e.hash == hash &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    oldVal = e.val;
                                    if (!onlyIfAbsent)
                                        e.val = value;
                                    break;
                                }
                                Node<K,V> pred = e;
                                // TODO:如果该if条件为true，说明已经遍历到链表末尾，当前put操作是添加操作。
                                if ((e = e.next) == null) {
                                    pred.next = new Node<K,V>(hash, key,
                                                              value, null);
                                    break;
                                }
                            }
                        }
                        // TODO:判断当前桶的第一个节点f是否是树结构。
                        else if (f instanceof TreeBin) {
                            Node<K,V> p;
                            binCount = 2;
                            /**
                             * TODO:
                             *  调用树节点的putTreeVal方法，尝试将键值对插入到树中，其返回值是树节点类型。
                             *  如果返回值为null，说明是添加操作，插入成功。
                             *  如果返回值不为null，说明是更新操作，返回值p是key对应的树节点。
                             */
                            if ((p = ((TreeBin<K,V>)f).putTreeVal(hash, key,
                                                           value)) != null) {
                                oldVal = p.val;
                                if (!onlyIfAbsent)
                                    p.val = value;
                            }
                        }
                    }
                }
                if (binCount != 0) {
                    // TODO:如果当前桶的节点数大于等于TREEIFY_THRESHOLD，则将当前桶转换为树结构。
                    if (binCount >= TREEIFY_THRESHOLD)
                        treeifyBin(tab, i);
                    if (oldVal != null)
                        return oldVal;
                    break;
                }
            }
        }
        // 增加size计数
        addCount(1L, binCount);
        return null;
    }

    /**
     * 将指定映射中的所有映射关系复制到此映射中。
     * 这些映射关系会替换此映射中与指定映射中当前键相对应的所有映射关系。
     *
     * @param m 要存储在此映射中的映射关系
     */
    public void putAll(Map<? extends K, ? extends V> m) {
        tryPresize(m.size());
        for (Map.Entry<? extends K, ? extends V> e : m.entrySet())
            putVal(e.getKey(), e.getValue(), false);
    }

    /**
     * 从此映射中移除键（及其对应的值）。
     * 如果键不在映射中，则此方法不执行任何操作。
     *
     * @param  key 需要被移除的键
     * @return 先前与{@code key}关联的值，如果{@code key}没有映射关系，则返回{@code null}
     * @throws NullPointerException 如果指定的键为null
     */
    public V remove(Object key) {
        return replaceNode(key, null, null);
    }

    /**
     * 四个公共移除/替换方法的实现：
     * 将节点值替换为v，条件是如果cv非空则与cv匹配。
     * 如果替换后的值为null，则删除该节点。
     */
    final V replaceNode(Object key, V value, Object cv) {
        int hash = spread(key.hashCode());
        for (Node<K,V>[] tab = table;;) {
            Node<K,V> f; int n, i, fh;
            if (tab == null || (n = tab.length) == 0 ||
                (f = tabAt(tab, i = (n - 1) & hash)) == null)
                break;
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                V oldVal = null;
                boolean validated = false;
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        if (fh >= 0) {
                            validated = true;
                            for (Node<K,V> e = f, pred = null;;) {
                                K ek;
                                if (e.hash == hash &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    V ev = e.val;
                                    if (cv == null || cv == ev ||
                                        (ev != null && cv.equals(ev))) {
                                        oldVal = ev;
                                        if (value != null)
                                            e.val = value;
                                        else if (pred != null)
                                            pred.next = e.next;
                                        else
                                            setTabAt(tab, i, e.next);
                                    }
                                    break;
                                }
                                pred = e;
                                if ((e = e.next) == null)
                                    break;
                            }
                        }
                        else if (f instanceof TreeBin) {
                            validated = true;
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> r, p;
                            if ((r = t.root) != null &&
                                (p = r.findTreeNode(hash, key, null)) != null) {
                                V pv = p.val;
                                if (cv == null || cv == pv ||
                                    (pv != null && cv.equals(pv))) {
                                    oldVal = pv;
                                    if (value != null)
                                        p.val = value;
                                    else if (t.removeTreeNode(p))
                                        setTabAt(tab, i, untreeify(t.first));
                                }
                            }
                        }
                    }
                }
                if (validated) {
                    if (oldVal != null) {
                        if (value == null)
                            addCount(-1L, -1);
                        return oldVal;
                    }
                    break;
                }
            }
        }
        return null;
    }

    /**
     * 移除此映射中的所有映射关系。
     */
    public void clear() {
        long delta = 0L; // negative number of deletions
        int i = 0;
        Node<K,V>[] tab = table;
        while (tab != null && i < tab.length) {
            int fh;
            Node<K,V> f = tabAt(tab, i);
            if (f == null)
                ++i;
            else if ((fh = f.hash) == MOVED) {
                tab = helpTransfer(tab, f);
                i = 0; // restart
            }
            else {
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        Node<K,V> p = (fh >= 0 ? f :
                                       (f instanceof TreeBin) ?
                                       ((TreeBin<K,V>)f).first : null);
                        while (p != null) {
                            --delta;
                            p = p.next;
                        }
                        setTabAt(tab, i++, null);
                    }
                }
            }
        }
        if (delta != 0L)
            addCount(delta, -1);
    }

    /**
     * 返回此映射中包含的键的 {@link Set} 视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 该集合支持元素移除，通过
     * {@code Iterator.remove}、{@code Set.remove}、{@code removeAll}、{@code retainAll} 和 {@code clear}
     * 操作来移除映射中相应的映射关系。
     * 它不支持 {@code add} 或 {@code addAll} 操作。
     *
     * <p>视图的迭代器和分割迭代器是
     * <a href="package-summary.html#Weakly"><i>弱一致性的</i></a>。
     *
     * <p>视图的 {@code spliterator} 报告 {@link Spliterator#CONCURRENT}、
     * {@link Spliterator#DISTINCT} 和 {@link Spliterator#NONNULL} 特性。
     *
     * @return 集合视图
     */
    public KeySetView<K,V> keySet() {
        KeySetView<K,V> ks;
        return (ks = keySet) != null ? ks : (keySet = new KeySetView<K,V>(this, null));
    }

    /**
     * 返回此映射中包含的值的 {@link Collection} 视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 该集合支持元素移除，通过
     * {@code Iterator.remove}、{@code Collection.remove}、{@code removeAll}、{@code retainAll} 和 {@code clear}
     * 操作来移除映射中相应的映射关系。
     * 它不支持{@code add} 或 {@code addAll} 操作。
     *
     * <p>视图的迭代器和分割迭代器是
     * <a href="package-summary.html#Weakly"><i>弱一致性的</i></a>。
     *
     * <p>视图的 {@code spliterator} 报告 {@link Spliterator#CONCURRENT}和 {@link Spliterator#NONNULL} 特性。
     *
     * @return 集合视图
     */
    public Collection<V> values() {
        ValuesView<K,V> vs;
        return (vs = values) != null ? vs : (values = new ValuesView<K,V>(this));
    }

    /**
     * 返回此映射中包含的映射关系的 {@link Set} 视图。
     * 该集合由映射支持，因此对映射的更改会反映在集合中，反之亦然。
     * 该集合支持元素移除，通过
     * {@code Iterator.remove}、{@code Set.remove}、{@code removeAll}、{@code retainAll} 和 {@code clear}
     * 操作来移除映射中相应的映射关系。
     *
     * <p>视图的迭代器和分割迭代器是
     * <a href="package-summary.html#Weakly"><i>弱一致性的</i></a>。
     *
     * <p>视图的 {@code spliterator} 报告 {@link Spliterator#CONCURRENT}、{@link Spliterator#DISTINCT} 和 {@link Spliterator#NONNULL} 特性。
     *
     * @return 集合视图
     */
    public Set<Map.Entry<K,V>> entrySet() {
        EntrySetView<K,V> es;
        return (es = entrySet) != null ? es : (entrySet = new EntrySetView<K,V>(this));
    }

    /**
     * 返回此 {@link Map} 的哈希码值，即对于映射中的每个键值对，
     * 计算{@code key.hashCode() ^ value.hashCode()} 的总和。
     *
     * @return 此映射的哈希码值
     */
    public int hashCode() {
        int h = 0;
        Node<K,V>[] t;
        if ((t = table) != null) {
            Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
            for (Node<K,V> p; (p = it.advance()) != null; )
                h += p.key.hashCode() ^ p.val.hashCode();
        }
        return h;
    }

    /**
     * 返回此映射的字符串表示形式。
     * 该字符串表示形式由括号（"{@code {}}"）括起的键值映射列表（无特定顺序）组成。
     * 相邻映射由字符 {@code ", "}（逗号和空格）分隔。
     * 每个键值映射呈现为键后跟等号（"{@code =}"）再跟关联的值。
     *
     * @return 此映射的字符串表示形式
     */
    public String toString() {
        Node<K,V>[] t;
        int f = (t = table) == null ? 0 : t.length;
        Traverser<K,V> it = new Traverser<K,V>(t, f, 0, f);
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        Node<K,V> p;
        if ((p = it.advance()) != null) {
            for (;;) {
                K k = p.key;
                V v = p.val;
                sb.append(k == this ? "(this Map)" : k);
                sb.append('=');
                sb.append(v == this ? "(this Map)" : v);
                if ((p = it.advance()) == null)
                    break;
                sb.append(',').append(' ');
            }
        }
        return sb.append('}').toString();
    }

    /**
     * 将指定对象与此映射进行相等性比较。
     * 如果给定对象是具有与此映射相同映射关系的映射，则返回 {@code true}。
     * 如果在执行此方法期间任一映射被并发修改，此操作可能返回误导性结果。
     *
     * @param o 要与此映射进行相等性比较的对象
     * @return {@code true} 如果指定对象等于此映射
     */
    public boolean equals(Object o) {
        if (o != this) {
            if (!(o instanceof Map))
                return false;
            Map<?,?> m = (Map<?,?>) o;
            Node<K,V>[] t;
            int f = (t = table) == null ? 0 : t.length;
            Traverser<K,V> it = new Traverser<K,V>(t, f, 0, f);
            for (Node<K,V> p; (p = it.advance()) != null; ) {
                V val = p.val;
                Object v = m.get(p.key);
                if (v == null || (v != val && !v.equals(val)))
                    return false;
            }
            for (Map.Entry<?,?> e : m.entrySet()) {
                Object mk, mv, v;
                if ((mk = e.getKey()) == null ||
                    (mv = e.getValue()) == null ||
                    (v = get(mk)) == null ||
                    (mv != v && !mv.equals(v)))
                    return false;
            }
        }
        return true;
    }

    /**
     * 用于前一版本的帮助类的精简版本，为了保持序列化兼容性而声明
     */
    static class Segment<K,V> extends ReentrantLock implements Serializable {
        private static final long serialVersionUID = 2249069246763182397L;
        final float loadFactor;
        Segment(float lf) { this.loadFactor = lf; }
    }

    /**
     * 保存 {@code ConcurrentHashMap} 实例的状态到流中（即，序列化它）。
     * @param s 流
     * @throws java.io.IOException 如果发生 I/O 错误
     * @serialData 每个键值映射的键 (Object) 和值 (Object)，后跟一个 null 对。键值映射的输出顺序不确定。
     */
    private void writeObject(java.io.ObjectOutputStream s)
        throws java.io.IOException {
        // For serialization compatibility
        // Emulate segment calculation from previous version of this class
        int sshift = 0;
        int ssize = 1;
        while (ssize < DEFAULT_CONCURRENCY_LEVEL) {
            ++sshift;
            ssize <<= 1;
        }
        int segmentShift = 32 - sshift;
        int segmentMask = ssize - 1;
        @SuppressWarnings("unchecked")
        Segment<K,V>[] segments = (Segment<K,V>[])
            new Segment<?,?>[DEFAULT_CONCURRENCY_LEVEL];
        for (int i = 0; i < segments.length; ++i)
            segments[i] = new Segment<K,V>(LOAD_FACTOR);
        s.putFields().put("segments", segments);
        s.putFields().put("segmentShift", segmentShift);
        s.putFields().put("segmentMask", segmentMask);
        s.writeFields();

        Node<K,V>[] t;
        if ((t = table) != null) {
            Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
            for (Node<K,V> p; (p = it.advance()) != null; ) {
                s.writeObject(p.key);
                s.writeObject(p.val);
            }
        }
        s.writeObject(null);
        s.writeObject(null);
        segments = null; // throw away
    }

    /**
     * 从流中重构实例（即，反序列化它）。
     * @param s 流
     * @throws ClassNotFoundException 如果无法找到序列化对象的类
     * @throws java.io.IOException 如果发生 I/O 错误
     */
    private void readObject(java.io.ObjectInputStream s)
        throws java.io.IOException, ClassNotFoundException {
        /**
         * 为了提高典型情况下的性能，我们在读取时创建节点，然后一旦知道大小就将它们放入表中。
         * 然而，在这样做的同时我们还必须验证唯一性并处理过度填充的桶，这需要使用专门版本的putVal机制。
         */
        sizeCtl = -1; // force exclusion for table construction
        s.defaultReadObject();
        long size = 0L;
        Node<K,V> p = null;
        for (;;) {
            @SuppressWarnings("unchecked")
            K k = (K) s.readObject();
            @SuppressWarnings("unchecked")
            V v = (V) s.readObject();
            if (k != null && v != null) {
                p = new Node<K,V>(spread(k.hashCode()), k, v, p);
                ++size;
            }
            else
                break;
        }
        if (size == 0L)
            sizeCtl = 0;
        else {
            int n;
            if (size >= (long)(MAXIMUM_CAPACITY >>> 1))
                n = MAXIMUM_CAPACITY;
            else {
                int sz = (int)size;
                n = tableSizeFor(sz + (sz >>> 1) + 1);
            }
            @SuppressWarnings("unchecked")
            Node<K,V>[] tab = (Node<K,V>[])new Node<?,?>[n];
            int mask = n - 1;
            long added = 0L;
            while (p != null) {
                boolean insertAtFront;
                Node<K,V> next = p.next, first;
                int h = p.hash, j = h & mask;
                if ((first = tabAt(tab, j)) == null)
                    insertAtFront = true;
                else {
                    K k = p.key;
                    if (first.hash < 0) {
                        TreeBin<K,V> t = (TreeBin<K,V>)first;
                        if (t.putTreeVal(h, k, p.val) == null)
                            ++added;
                        insertAtFront = false;
                    }
                    else {
                        int binCount = 0;
                        insertAtFront = true;
                        Node<K,V> q; K qk;
                        for (q = first; q != null; q = q.next) {
                            if (q.hash == h &&
                                ((qk = q.key) == k ||
                                 (qk != null && k.equals(qk)))) {
                                insertAtFront = false;
                                break;
                            }
                            ++binCount;
                        }
                        if (insertAtFront && binCount >= TREEIFY_THRESHOLD) {
                            insertAtFront = false;
                            ++added;
                            p.next = first;
                            TreeNode<K,V> hd = null, tl = null;
                            for (q = p; q != null; q = q.next) {
                                TreeNode<K,V> t = new TreeNode<K,V>
                                    (q.hash, q.key, q.val, null, null);
                                if ((t.prev = tl) == null)
                                    hd = t;
                                else
                                    tl.next = t;
                                tl = t;
                            }
                            setTabAt(tab, j, new TreeBin<K,V>(hd));
                        }
                    }
                }
                if (insertAtFront) {
                    ++added;
                    p.next = first;
                    setTabAt(tab, j, p);
                }
                p = next;
            }
            table = tab;
            sizeCtl = n - (n >>> 2);
            baseCount = added;
        }
    }

    // ConcurrentMap methods

    /**
     * {@inheritDoc}
     *
     * @return 与指定键关联的先前值，如果键没有映射关系，则返回 {@code null}
     * @throws NullPointerException 如果指定的键或值为 null
     */
    public V putIfAbsent(K key, V value) {
        return putVal(key, value, true);
    }

    /**
     * {@inheritDoc}
     *
     * @throws NullPointerException 如果指定的键为 null
     */
    public boolean remove(Object key, Object value) {
        if (key == null)
            throw new NullPointerException();
        return value != null && replaceNode(key, null, value) != null;
    }

    /**
     * {@inheritDoc}
     *
     * @throws NullPointerException 如果任何参数为 null
     */
    public boolean replace(K key, V oldValue, V newValue) {
        if (key == null || oldValue == null || newValue == null)
            throw new NullPointerException();
        return replaceNode(key, newValue, oldValue) != null;
    }

    /**
     * {@inheritDoc}
     *
     * @return 与指定键关联的先前值，如果键没有映射关系，则返回 {@code null}
     * @throws NullPointerException 如果指定的键或值为 null
     */
    public V replace(K key, V value) {
        if (key == null || value == null)
            throw new NullPointerException();
        return replaceNode(key, value, null);
    }

    // Overrides of JDK8+ Map extension method defaults

    /**
     * 返回指定键映射到的值，如果此映射不包含该键的映射关系，则返回给定的默认值。
     *
     * @param key 要返回其关联值的键
     * @param defaultValue 如果此映射不包含给定键的映射关系，则返回此值
     * @return 键的映射，如果存在；否则返回默认值
     * @throws NullPointerException 如果指定的键为 null
     */
    public V getOrDefault(Object key, V defaultValue) {
        V v;
        return (v = get(key)) == null ? defaultValue : v;
    }

    public void forEach(BiConsumer<? super K, ? super V> action) {
        if (action == null) throw new NullPointerException();
        Node<K,V>[] t;
        if ((t = table) != null) {
            Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
            for (Node<K,V> p; (p = it.advance()) != null; ) {
                action.accept(p.key, p.val);
            }
        }
    }

    public void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        if (function == null) throw new NullPointerException();
        Node<K,V>[] t;
        if ((t = table) != null) {
            Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
            for (Node<K,V> p; (p = it.advance()) != null; ) {
                V oldValue = p.val;
                for (K key = p.key;;) {
                    V newValue = function.apply(key, oldValue);
                    if (newValue == null)
                        throw new NullPointerException();
                    if (replaceNode(key, newValue, oldValue) != null ||
                        (oldValue = get(key)) == null)
                        break;
                }
            }
        }
    }

    /**
     * 如果指定的键尚未与值关联，则尝试使用给定的映射函数计算其值，并将其添加到此映射中，除非结果为 {@code null}。
     * 整个方法调用是原子性执行的，因此该函数对每个键最多应用一次。
     * 当计算正在进行时，其他线程对此映射的某些更新操作可能会被阻塞，
     * 所以计算应该简短而简单，且不得尝试更新此映射的任何其他映射关系。
     *
     * @param key 要与指定值相关联的键
     * @param mappingFunction 用于计算值的函数
     * @return 与指定键关联的当前值（现有的或计算的），如果计算的值为 null，则返回 null
     * @throws NullPointerException 如果指定的键或映射函数为 null
     * @throws IllegalStateException 如果计算被检测到尝试对此映射进行递归更新，这将导致永远无法完成
     * @throws RuntimeException 或 Error 如果映射函数抛出异常，在这种情况下，映射关系不会被建立
     */
    public V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
        if (key == null || mappingFunction == null)
            throw new NullPointerException();
        int h = spread(key.hashCode());
        V val = null;
        int binCount = 0;
        for (Node<K,V>[] tab = table;;) {
            Node<K,V> f; int n, i, fh;
            if (tab == null || (n = tab.length) == 0)
                tab = initTable();
            else if ((f = tabAt(tab, i = (n - 1) & h)) == null) {
                Node<K,V> r = new ReservationNode<K,V>();
                synchronized (r) {
                    if (casTabAt(tab, i, null, r)) {
                        binCount = 1;
                        Node<K,V> node = null;
                        try {
                            if ((val = mappingFunction.apply(key)) != null)
                                node = new Node<K,V>(h, key, val, null);
                        } finally {
                            setTabAt(tab, i, node);
                        }
                    }
                }
                if (binCount != 0)
                    break;
            }
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                boolean added = false;
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        if (fh >= 0) {
                            binCount = 1;
                            for (Node<K,V> e = f;; ++binCount) {
                                K ek; V ev;
                                if (e.hash == h &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    val = e.val;
                                    break;
                                }
                                Node<K,V> pred = e;
                                if ((e = e.next) == null) {
                                    if ((val = mappingFunction.apply(key)) != null) {
                                        added = true;
                                        pred.next = new Node<K,V>(h, key, val, null);
                                    }
                                    break;
                                }
                            }
                        }
                        else if (f instanceof TreeBin) {
                            binCount = 2;
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> r, p;
                            if ((r = t.root) != null &&
                                (p = r.findTreeNode(h, key, null)) != null)
                                val = p.val;
                            else if ((val = mappingFunction.apply(key)) != null) {
                                added = true;
                                t.putTreeVal(h, key, val);
                            }
                        }
                    }
                }
                if (binCount != 0) {
                    if (binCount >= TREEIFY_THRESHOLD)
                        treeifyBin(tab, i);
                    if (!added)
                        return val;
                    break;
                }
            }
        }
        if (val != null)
            addCount(1L, binCount);
        return val;
    }

    /**
     * 如果指定键的值存在，则尝试使用给定的键及其当前映射的值计算新的映射。
     * 整个方法调用是原子性执行的。
     * 当计算正在进行时，其他线程对此映射的某些更新操作可能会被阻塞，
     * 所以计算应该简短而简单，且不得尝试更新此映射的任何其他映射关系。
     *
     * @param key 可能与值关联的键
     * @param remappingFunction 用于计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws NullPointerException 如果指定的键或重映射函数为 null
     * @throws IllegalStateException 如果计算被检测到尝试对此映射进行递归更新，这将导致永远无法完成
     * @throws RuntimeException 或 Error 如果重映射函数抛出异常，在这种情况下，映射关系不会被改变
     */
    public V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        if (key == null || remappingFunction == null)
            throw new NullPointerException();
        int h = spread(key.hashCode());
        V val = null;
        int delta = 0;
        int binCount = 0;
        for (Node<K,V>[] tab = table;;) {
            Node<K,V> f; int n, i, fh;
            if (tab == null || (n = tab.length) == 0)
                tab = initTable();
            else if ((f = tabAt(tab, i = (n - 1) & h)) == null)
                break;
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        if (fh >= 0) {
                            binCount = 1;
                            for (Node<K,V> e = f, pred = null;; ++binCount) {
                                K ek;
                                if (e.hash == h &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    val = remappingFunction.apply(key, e.val);
                                    if (val != null)
                                        e.val = val;
                                    else {
                                        delta = -1;
                                        Node<K,V> en = e.next;
                                        if (pred != null)
                                            pred.next = en;
                                        else
                                            setTabAt(tab, i, en);
                                    }
                                    break;
                                }
                                pred = e;
                                if ((e = e.next) == null)
                                    break;
                            }
                        }
                        else if (f instanceof TreeBin) {
                            binCount = 2;
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> r, p;
                            if ((r = t.root) != null &&
                                (p = r.findTreeNode(h, key, null)) != null) {
                                val = remappingFunction.apply(key, p.val);
                                if (val != null)
                                    p.val = val;
                                else {
                                    delta = -1;
                                    if (t.removeTreeNode(p))
                                        setTabAt(tab, i, untreeify(t.first));
                                }
                            }
                        }
                    }
                }
                if (binCount != 0)
                    break;
            }
        }
        if (delta != 0)
            addCount((long)delta, binCount);
        return val;
    }

    /**
     * 尝试为指定键及其当前映射的值（如果没有当前映射则为 {@code null}）
     * 计算新的映射关系。整个方法调用是原子性执行的。
     * 当计算正在进行时，其他线程对此映射的某些更新操作可能会被阻塞，
     * 所以计算应该简短而简单，且不得尝试更新此映射的任何其他映射关系。
     *
     * @param key 要与指定值相关联的键
     * @param remappingFunction 用于计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws NullPointerException 如果指定的键或重映射函数为 null
     * @throws IllegalStateException 如果计算被检测到尝试对此映射进行递归更新，这将导致永远无法完成
     * @throws RuntimeException 或 Error 如果重映射函数抛出异常，在这种情况下，映射关系不会被改变
     */
    public V compute(K key,
                     BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        if (key == null || remappingFunction == null)
            throw new NullPointerException();
        int h = spread(key.hashCode());
        V val = null;
        int delta = 0;
        int binCount = 0;
        for (Node<K,V>[] tab = table;;) {
            Node<K,V> f; int n, i, fh;
            if (tab == null || (n = tab.length) == 0)
                tab = initTable();
            else if ((f = tabAt(tab, i = (n - 1) & h)) == null) {
                Node<K,V> r = new ReservationNode<K,V>();
                synchronized (r) {
                    if (casTabAt(tab, i, null, r)) {
                        binCount = 1;
                        Node<K,V> node = null;
                        try {
                            if ((val = remappingFunction.apply(key, null)) != null) {
                                delta = 1;
                                node = new Node<K,V>(h, key, val, null);
                            }
                        } finally {
                            setTabAt(tab, i, node);
                        }
                    }
                }
                if (binCount != 0)
                    break;
            }
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        if (fh >= 0) {
                            binCount = 1;
                            for (Node<K,V> e = f, pred = null;; ++binCount) {
                                K ek;
                                if (e.hash == h &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    val = remappingFunction.apply(key, e.val);
                                    if (val != null)
                                        e.val = val;
                                    else {
                                        delta = -1;
                                        Node<K,V> en = e.next;
                                        if (pred != null)
                                            pred.next = en;
                                        else
                                            setTabAt(tab, i, en);
                                    }
                                    break;
                                }
                                pred = e;
                                if ((e = e.next) == null) {
                                    val = remappingFunction.apply(key, null);
                                    if (val != null) {
                                        delta = 1;
                                        pred.next =
                                            new Node<K,V>(h, key, val, null);
                                    }
                                    break;
                                }
                            }
                        }
                        else if (f instanceof TreeBin) {
                            binCount = 1;
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> r, p;
                            if ((r = t.root) != null)
                                p = r.findTreeNode(h, key, null);
                            else
                                p = null;
                            V pv = (p == null) ? null : p.val;
                            val = remappingFunction.apply(key, pv);
                            if (val != null) {
                                if (p != null)
                                    p.val = val;
                                else {
                                    delta = 1;
                                    t.putTreeVal(h, key, val);
                                }
                            }
                            else if (p != null) {
                                delta = -1;
                                if (t.removeTreeNode(p))
                                    setTabAt(tab, i, untreeify(t.first));
                            }
                        }
                    }
                }
                if (binCount != 0) {
                    if (binCount >= TREEIFY_THRESHOLD)
                        treeifyBin(tab, i);
                    break;
                }
            }
        }
        if (delta != 0)
            addCount((long)delta, binCount);
        return val;
    }

    /**
     * 如果指定的键尚未与（非空）值关联，则将其与给定值关联。
     * 否则，使用给定的重映射函数的结果替换该值，如果结果为 {@code null} 则移除。
     * 整个方法调用是原子性执行的。
     * 当计算正在进行时，其他线程对此映射的某些更新操作可能会被阻塞，
     * 所以计算应该简短而简单，且不得尝试更新此映射的任何其他映射关系。
     *
     * @param key 要与指定值相关联的键
     * @param value 在键不存在时使用的值
     * @param remappingFunction 在键已存在时用于重新计算值的函数
     * @return 与指定键关联的新值，如果没有则返回 null
     * @throws NullPointerException 如果指定的键或重映射函数为 null
     * @throws RuntimeException 或 Error 如果重映射函数抛出异常，在这种情况下，映射关系不会被改变
     */
    public V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        if (key == null || value == null || remappingFunction == null)
            throw new NullPointerException();
        int h = spread(key.hashCode());
        V val = null;
        int delta = 0;
        int binCount = 0;
        for (Node<K,V>[] tab = table;;) {
            Node<K,V> f; int n, i, fh;
            if (tab == null || (n = tab.length) == 0)
                tab = initTable();
            else if ((f = tabAt(tab, i = (n - 1) & h)) == null) {
                if (casTabAt(tab, i, null, new Node<K,V>(h, key, value, null))) {
                    delta = 1;
                    val = value;
                    break;
                }
            }
            else if ((fh = f.hash) == MOVED)
                tab = helpTransfer(tab, f);
            else {
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        if (fh >= 0) {
                            binCount = 1;
                            for (Node<K,V> e = f, pred = null;; ++binCount) {
                                K ek;
                                if (e.hash == h &&
                                    ((ek = e.key) == key ||
                                     (ek != null && key.equals(ek)))) {
                                    val = remappingFunction.apply(e.val, value);
                                    if (val != null)
                                        e.val = val;
                                    else {
                                        delta = -1;
                                        Node<K,V> en = e.next;
                                        if (pred != null)
                                            pred.next = en;
                                        else
                                            setTabAt(tab, i, en);
                                    }
                                    break;
                                }
                                pred = e;
                                if ((e = e.next) == null) {
                                    delta = 1;
                                    val = value;
                                    pred.next =
                                        new Node<K,V>(h, key, val, null);
                                    break;
                                }
                            }
                        }
                        else if (f instanceof TreeBin) {
                            binCount = 2;
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> r = t.root;
                            TreeNode<K,V> p = (r == null) ? null :
                                r.findTreeNode(h, key, null);
                            val = (p == null) ? value :
                                remappingFunction.apply(p.val, value);
                            if (val != null) {
                                if (p != null)
                                    p.val = val;
                                else {
                                    delta = 1;
                                    t.putTreeVal(h, key, val);
                                }
                            }
                            else if (p != null) {
                                delta = -1;
                                if (t.removeTreeNode(p))
                                    setTabAt(tab, i, untreeify(t.first));
                            }
                        }
                    }
                }
                if (binCount != 0) {
                    if (binCount >= TREEIFY_THRESHOLD)
                        treeifyBin(tab, i);
                    break;
                }
            }
        }
        if (delta != 0)
            addCount((long)delta, binCount);
        return val;
    }

    // Hashtable legacy methods

    /**
     * 传统方法，测试在此表中是否有一些键映射到指定的值。
     * 此方法在功能上与{@link #containsValue(Object)}完全相同，
     * 其存在仅是为了确保与{@link java.util.Hashtable}类的完全兼容性，
     * 该类在引入Java集合框架之前就支持此方法。
     *
     * @param  value 要搜索的值
     * @return {@code true} 当且仅当此表中有某个键映射到{@code value}参数（由{@code equals}方法确定）时返回true；否则返回{@code false}
     * @throws NullPointerException 如果指定的值为null
     */
    public boolean contains(Object value) {
        return containsValue(value);
    }

    /**
     * 返回此表中键的枚举。
     *
     * @return 此表中键的枚举
     * @see #keySet()
     */
    public Enumeration<K> keys() {
        Node<K,V>[] t;
        int f = (t = table) == null ? 0 : t.length;
        return new KeyIterator<K,V>(t, f, 0, f, this);
    }

    /**
     * 返回此表中值的枚举。
     *
     * @return 此表中值的枚举
     * @see #values()
     */
    public Enumeration<V> elements() {
        Node<K,V>[] t;
        int f = (t = table) == null ? 0 : t.length;
        return new ValueIterator<K,V>(t, f, 0, f, this);
    }

    // ConcurrentHashMap-only methods

    /**
     * 返回映射关系的数量。
     * 应使用此方法而不是 {@link #size}，因为 ConcurrentHashMap 可能包含的映射关系数量超过了 int 所能表示的范围。
     * 返回的值是一个估计值；如果有并发的插入或删除操作，实际计数可能会有所不同。
     *
     * @return 映射关系的数量
     * @since 1.8
     */
    public long mappingCount() {
        long n = sumCount();
        return (n < 0L) ? 0L : n; // ignore transient negative values
    }

    /**
     * 创建一个由ConcurrentHashMap支持的新{@link Set}，从给定类型到{@code Boolean.TRUE}的映射。
     *
     * @param <K> 返回集合的元素类型
     * @return 新集合
     * @since 1.8
     */
    public static <K> KeySetView<K,Boolean> newKeySet() {
        return new KeySetView<K,Boolean>
            (new ConcurrentHashMap<K,Boolean>(), Boolean.TRUE);
    }

    /**
     * 创建一个由ConcurrentHashMap支持的新{@link Set}，从给定类型到{@code Boolean.TRUE}的映射。
     *
     * @param initialCapacity 实现会执行内部大小调整以容纳这么多元素。
     * @param <K> 返回集合的元素类型
     * @return 新集合
     * @throws IllegalArgumentException 如果元素的初始容量为负数
     * @since 1.8
     */
    public static <K> KeySetView<K,Boolean> newKeySet(int initialCapacity) {
        return new KeySetView<K,Boolean>
            (new ConcurrentHashMap<K,Boolean>(initialCapacity), Boolean.TRUE);
    }

    /**
     * 返回此映射中键的 {@link Set} 视图，对于任何添加操作
     * （即 {@link Collection#add} 和 {@link Collection#addAll(Collection)}）
     * 使用给定的通用映射值。
     * 当然，这仅适用于可以接受对此视图的所有添加操作使用相同值的情况。
     *
     * @param mappedValue 用于任何添加操作的映射值
     * @return 集合视图
     * @throws NullPointerException 如果 mappedValue 为 null
     */
    public KeySetView<K,V> keySet(V mappedValue) {
        if (mappedValue == null)
            throw new NullPointerException();
        return new KeySetView<K,V>(this, mappedValue);
    }

    /* ---------------- Special Nodes -------------- */

    /**
     * 在转移操作期间插入到桶头的节点。
     *
     * TODO:一句话总结，扩容时如果某个bin迁移完毕，用ForwardingNode作为旧tablebin的头结点。
     */
    static final class ForwardingNode<K,V> extends Node<K,V> {
        final Node<K,V>[] nextTable;
        ForwardingNode(Node<K,V>[] tab) {
            super(MOVED, null, null, null);
            this.nextTable = tab;
        }

        Node<K,V> find(int h, Object k) {
            // loop to avoid arbitrarily deep recursion on forwarding nodes
            outer: for (Node<K,V>[] tab = nextTable;;) {
                Node<K,V> e; int n;
                if (k == null || tab == null || (n = tab.length) == 0 ||
                    (e = tabAt(tab, (n - 1) & h)) == null)
                    return null;
                for (;;) {
                    int eh; K ek;
                    if ((eh = e.hash) == h &&
                        ((ek = e.key) == k || (ek != null && k.equals(ek))))
                        return e;
                    if (eh < 0) {
                        if (e instanceof ForwardingNode) {
                            tab = ((ForwardingNode<K,V>)e).nextTable;
                            continue outer;
                        }
                        else
                            return e.find(h, k);
                    }
                    if ((e = e.next) == null)
                        return null;
                }
            }
        }
    }

    /**
     * 一个在computeIfAbsent和compute中使用的占位节点
     *
     * TODO:一句话总结，用在compute以及computeIfAbsent时，用来占位，计算完成后替换为普通Node
     */
    static final class ReservationNode<K,V> extends Node<K,V> {
        ReservationNode() {
            super(RESERVED, null, null, null);
        }

        Node<K,V> find(int h, Object k) {
            return null;
        }
    }

    /* ---------------- Table Initialization and Resizing -------------- */

    /**
     * 返回用于调整大小为n的表的标记位。
     * 当左移RESIZE_STAMP_SHIFT位时必须为负数。
     *
     * TODO:
     *  该方法用来生成一个和扩容有关的扩容戳
     */
    static final int resizeStamp(int n) {
        /**
         * TODO:
         *  1.Integer.numberOfLeadingZeros(n)方法是计算n对应二进制数的前导0的个数。
         *  2.(1 << (RESIZE_STAMP_BITS - 1)在指定位设置一个标记位。
         *    RESIZE_STAMP_BITS是一个常量，表示用于扩容戳的位数。
         *    这个表达式会将二进制数的倒数第RESIZE_STAMP_BITS位设置为1。
         *    计算结果对应的二进制数为1000 0000 0000 0000。
         *  3.通过按位或操作，将前导0的个数和标记位结合起来，形成一个唯一的扩容戳。组合起来后，这个扩容戳有两部分信息：
         *      3.1低位部分：记录表大小的特征（前导零数量）
         *      3.2高位部分：包含标记位，表明这是扩容操作
         *      3.3这个扩容戳在后续会被用于：
         *          3.3.1标识特定大小表的扩容操作
         *          3.3.2协调多线程并发扩容过程
         *          3.3.3防止错误的线程参与到不匹配的扩容操作中
         */
        return Integer.numberOfLeadingZeros(n) | (1 << (RESIZE_STAMP_BITS - 1));
    }

    /**
     * 初始化表，使用记录在sizeCtl中的大小。
     */
    private final Node<K,V>[] initTable() {
        /**
         * TODO:
         *  变量说明:
         *      tab: 当前散列表的快照
         *      sc: sizeCtl的快照
         */
        Node<K,V>[] tab; int sc;
        // TODO:自旋，不断对相关变量进行赋值操作，获取最新快照。在自旋中，不断判断散列表是否已经初始化。
        while ((tab = table) == null || tab.length == 0) {
            // TODO:如果sizeCtl小于0，说明其他线程正在进行散列表的初始化操作，则当前线程让步。
            if ((sc = sizeCtl) < 0)
                Thread.yield(); // lost initialization race; just spin
            // TODO:执行到这里时，当前线程获取的sizeCtl快照不是-1，散列表没有初始化，则当前线程尝试使用CAS操作改变sizeCtl的值为-1，获取散列表的初始化权限。
            else if (U.compareAndSwapInt(this, SIZECTL, sc, -1)) {
                try {
                    // TODO:双重检查，如果其他线程在当前线程获取初始化权限前已经完成了散列表的初始化，则不再进行初始化操作。
                    if ((tab = table) == null || tab.length == 0) {
                        // 获取数组初始化的长度，如果sc>0，以sc作为长度，如果sc为0，就默认16
                        int n = (sc > 0) ? sc : DEFAULT_CAPACITY;
                        @SuppressWarnings("unchecked")
                        Node<K,V>[] nt = (Node<K,V>[])new Node<?,?>[n];
                        table = tab = nt;
                        // 计算下次扩容的阈值，赋值给sc
                        sc = n - (n >>> 2);
                    }
                } finally {
                    /**
                     * TODO:
                     *  1.如果当前线程成功初始化散列表，sc是散列表的下次扩容阈值，需要将sc赋值给sizeCtl。
                     *  2.如果当前线程未成功初始化散列表，sc是其他线程正在进行的扩容操作的标记位，需要将sc赋值给sizeCtl，是一种回退操作。
                     */
                    sizeCtl = sc;
                }
                break;
            }
        }
        return tab;
    }

    /**
     * 增加计数，如果表太小且尚未调整大小，则启动转移。
     * 如果已经在调整大小，则在有可用工作时帮助执行转移。
     * 在转移后重新检查占用情况，看是否需要另一次调整大小，因为调整大小可能滞后于添加操作。
     *
     * @param x 要添加的计数
     * @param check 如果 <0，不检查调整大小，如果 <= 1 只在无竞争时检查
     */
    private final void addCount(long x, int check) {
        /**
         * TODO:
         *  该方法相关源码与LongAdder内容相似，主要是为了实现高并发下的计数器。
         *  变量说明:
         *      as: counterCells数组的快照，存储每个线程的计数器单元
         *      b: baseCount字段的快照
         *      s: baseCount + x的快照
         */
        CounterCell[] as; long b, s;
        /**
         * TODO:
         *  条件分析:
         *      1.(as = counterCells) != null
         *          1.1如果为true，说明counterCells数组已经被初始化，则if分支内部逻辑便是在counterCells数组中进行累加操作。
         *          1.2如果为false，说明counterCells数组未被初始化，则需要判断条件2
         *      2.!U.compareAndSwapLong(this, BASECOUNT, b = baseCount, s = b + x)
         *          2.1该条件会执行CAS操作，尝试将baseCount的值加上x，并将结果赋值给s。
         *          2.2如果为true，说明CAS操作失败，需要进入if分支内部逻辑进行处理。
         *          2.3如果为false，说明CAS操作成功，则说明当前线程可以直接将baseCount的值加上x，不执行内部逻辑。
         */
        if ((as = counterCells) != null ||
            !U.compareAndSwapLong(this, BASECOUNT, b = baseCount, s = b + x)) {
            /**
             * TODO:
             *  变量说明:
             *      a: 当前线程对应的CounterCell单元
             *      v: 当前线程对应的CounterCell单元的值
             *      m: counterCells数组的长度减1
             *      uncontended: 表示线程间的累加操作没有发生竞争。
             *                   默认为true，无竞争；false表示竞争激烈，多个线程hash到同一个Cell，可能要扩容。
             *                   uncontended的含义是基于Cell单元格的，而不是基于base基础值的。
             */
            CounterCell a; long v; int m;
            boolean uncontended = true;
            /**
             * TODO:
             *  条件分析:
             *      1.as == null || (m = as.length - 1) < 0
             *          1.1如果为true，说明counterCells数组未被初始化，或者数组长度小于等于0。
             *          1.2如果为false，说明counterCells数组已经被初始化，且长度大于0。需要继续判断条件2。
             *      2.(a = as[ThreadLocalRandom.getProbe() & m]) == null
             *          2.1首先通过ThreadLocalRandom.getProbe()获取当前线程的探测值，然后通过计算获取当前线程对应的CounterCell单元的索引位置。
             *             再通过索引直接获取对应CounterCell单元对象，最后判断是否为null。
             *          2.2如果为true，说明当前线程对应的CounterCell单元未被初始化。
             *          2.3如果为false，说明当前线程对应的CounterCell单元已经被初始化。需要继续判断条件3。
             *      3.!(uncontended = U.compareAndSwapLong(a, CELLVALUE, v = a.value, v + x))
             *          3.1首先执行CAS操作，尝试将当前线程对应的CounterCell单元的值加上x，然后将CAS的返回值赋值给uncontended，再判断!uncontended的值。
             *          3.2如果为true，说明uncontended为false，说明线程间的累加操作发生了竞争，需要进入if分支内部逻辑进行处理，调用fullAddCount方法。
             *          3.3如果为false，说明uncontended为true，说明线程间的累加操作没有发生竞争，则无需处理。
             */
            if (as == null || (m = as.length - 1) < 0 ||
                (a = as[ThreadLocalRandom.getProbe() & m]) == null ||
                !(uncontended =
                  U.compareAndSwapLong(a, CELLVALUE, v = a.value, v + x))) {
                // TODO:该方法主要作用:创建或者扩容累加单元数组，为当前线程创建累加单元或寻找累加单元，在Base字段或累加单元上进行累加操作。
                fullAddCount(x, uncontended);
                return;
            }
            if (check <= 1)
                return;
            // TODO:获取计数器的总和，这也是获取当前散列表的元素个数的方式。
            s = sumCount();
        }
        // TODO:check就是binCount，该值在putVal()里面一定是>=0的，所以这个条件一定会为true
        if (check >= 0) {
            /**
             * TODO:
             *  变量说明:
             *      s: 当前散列表的元素个数
             *      tab: 当前散列表的快照
             *      nt: 下一个散列表
             *      n: 当前散列表的长度
             *      sc: sizeCtl的快照
             */
            Node<K,V>[] tab, nt; int n, sc;
            /**
             * TODO:
             *  条件分析:
             *      1.s >= (long)(sc = sizeCtl)，判断当前散列表的元素个数是否大于等于扩容阈值
             *          1.1如果为true，说明当前散列表的元素个数大于等于扩容阈值，需要进一步判断条件2，最后在if分支内部逻辑进行扩容操作。
             *          1.2如果为false，说明当前散列表的元素个数小于扩容阈值，则不进行扩容操作。
             *      2.(tab = table) != null，判断当前散列表是否已经初始化。
             *          2.1如果为true，说明当前散列表已经初始化，则继续判断条件3。
             *          2.2如果为false，说明当前散列表未初始化，则不进行扩容操作。
             *      3.(n = tab.length) < MAXIMUM_CAPACITY，判断当前散列表的长度是否小于最大容量。
             *          3.1如果为true，说明当前散列表的长度小于最大容量，则可以进入if分支内部逻辑进行扩容操作。
             *          3.2如果为false，说明当前散列表的长度已经达到最大容量，则不进行扩容操作。
             */
            while (s >= (long)(sc = sizeCtl) && (tab = table) != null &&
                   (n = tab.length) < MAXIMUM_CAPACITY) {
                // 获取扩容戳
                int rs = resizeStamp(n);
                /**
                 * TODO:
                 *  扩容协作机制详解如下:
                 *  1.sizeCtl的负值编码：在扩容过程中，sizeCtl的负值含有两部分信息
                 *      1.1高16位：存储扩容标识符rs，用于识别特定的扩容操作
                 *      1.2低16位：存储参与扩容的线程数+2（初始值为rs左移16位+2）
                 *  2.线程协调：
                 *      2.1第一个触发扩容的线程会初始化nextTable并设置sizeCtl为(rs << RESIZE_STAMP_SHIFT) + 2
                 *      2.2后续帮助扩容的线程会将sizeCtl值加1
                 *      2.3每个线程完成扩容任务后会将sizeCtl值减1
                 *      2.4当所有扩容任务完成后，最后一个线程会重置sizeCtl为正值
                 */
                // TODO:如果if条件为true，说明有其他线程正在进行扩容，则当前线程帮助扩容。
                if (sc < 0) {
                    /**
                     * TODO:
                     *  扩容兼容性检查：通过以下条件判断当前线程是否可以参与协助扩容
                     *  1.(sc >>> RESIZE_STAMP_SHIFT) != rs：检查当前扩容的标识戳是否匹配，不匹配则不参与
                     *  2.sc == rs + 1：表示扩容结束
                     *  3.sc == rs + MAX_RESIZERS：表示已达到最大并发扩容线程数
                     *  4.(nt = nextTable) == null：nextTable为空，尚未准备好新表
                     *  5.transferIndex <= 0：没有剩余的转移任务
                     */
                    if ((sc >>> RESIZE_STAMP_SHIFT) != rs || sc == rs + 1 ||
                        sc == rs + MAX_RESIZERS || (nt = nextTable) == null ||
                        transferIndex <= 0)
                        break;
                    // TODO:如果以上条件都不满足，说明当前线程可以参与扩容，则尝试使用CAS操作将sizeCtl加1。
                    if (U.compareAndSwapInt(this, SIZECTL, sc, sc + 1))
                        transfer(tab, nt);
                }
                /**
                 * TODO:
                 *  执行到这里时，说明没有其他线程进行扩容，当前线程尝试使用CAS操作设置sizeCtl标记，获取扩容权限
                 *  第一个触发扩容的线程会初始化nextTable并设置sizeCtl为(rs << RESIZE_STAMP_SHIFT) + 2
                 */
                else if (U.compareAndSwapInt(this, SIZECTL, sc,
                                             (rs << RESIZE_STAMP_SHIFT) + 2))
                    transfer(tab, null);
                s = sumCount();
            }
        }
    }

    /**
     * 如果正在进行调整大小，则帮助转移节点。
     */
    final Node<K,V>[] helpTransfer(Node<K,V>[] tab, Node<K,V> f) {
        Node<K,V>[] nextTab; int sc;
        if (tab != null && (f instanceof ForwardingNode) &&
            (nextTab = ((ForwardingNode<K,V>)f).nextTable) != null) {
            int rs = resizeStamp(tab.length);
            while (nextTab == nextTable && table == tab &&
                   (sc = sizeCtl) < 0) {
                if ((sc >>> RESIZE_STAMP_SHIFT) != rs || sc == rs + 1 ||
                    sc == rs + MAX_RESIZERS || transferIndex <= 0)
                    break;
                if (U.compareAndSwapInt(this, SIZECTL, sc, sc + 1)) {
                    transfer(tab, nextTab);
                    break;
                }
            }
            return nextTab;
        }
        return table;
    }

    /**
     * 尝试预先调整表的大小以容纳给定数量的元素。
     *
     * @param size 元素数量（不需要完全精确）
     */
    private final void tryPresize(int size) {
        // 计算扩容后的新表大小，保证是2次幂
        int c = (size >= (MAXIMUM_CAPACITY >>> 1)) ? MAXIMUM_CAPACITY :
            tableSizeFor(size + (size >>> 1) + 1);
        int sc;
        /**
         * TODO:
         *  自旋，不断判断sizeCtl>=0，如果为true，可能情况如下:
         *      1.可能存在sizeCtl = 0，散列表未初始化的情况。
         *      2.还可能存在sizeCtl > 0，散列表已经初始化的情况。
         *  疑问:调用该方法时，为啥未出现没有初始化散列表的情况呢？
         *  回答:当调用{@link #putAll}方法时，其内部就会首先执行tryPresize方法，初始化散列表。
         */
        while ((sc = sizeCtl) >= 0) {
            Node<K,V>[] tab = table; int n;
            // TODO:该if分支说初始化散列表的操作逻辑
            if (tab == null || (n = tab.length) == 0) {
                n = (sc > c) ? sc : c;
                if (U.compareAndSwapInt(this, SIZECTL, sc, -1)) {
                    try {
                        if (table == tab) {
                            @SuppressWarnings("unchecked")
                            Node<K,V>[] nt = (Node<K,V>[])new Node<?,?>[n];
                            table = nt;
                            sc = n - (n >>> 2);
                        }
                    } finally {
                        sizeCtl = sc;
                    }
                }
            }
            // TODO:如果c <= sc为true，说明新表大小 <= 扩容阈值，不进行扩容。如果n >= MAXIMUM_CAPACITY为true，说明已经达到最大容量，不进行扩容。
            else if (c <= sc || n >= MAXIMUM_CAPACITY)
                break;
            // TODO:双重检查散列表table是否被改变
            else if (tab == table) {
                // 得到一个扩容戳（长度32位的数值，高16位做扩容标识，低16位做扩容线程数）
                int rs = resizeStamp(n);
                /**
                 * TODO:
                 *  扩容协作机制详解如下:
                 *  1.sizeCtl的负值编码：在扩容过程中，sizeCtl的负值含有两部分信息
                 *      1.1高16位：存储扩容标识符rs，用于识别特定的扩容操作
                 *      1.2低16位：存储参与扩容的线程数+2（初始值为rs左移16位+2）
                 *  2.线程协调：
                 *      2.1第一个触发扩容的线程会初始化nextTable并设置sizeCtl为(rs << RESIZE_STAMP_SHIFT) + 2
                 *      2.2后续帮助扩容的线程会将sizeCtl值加1
                 *      2.3每个线程完成扩容任务后会将sizeCtl值减1
                 *      2.4当所有扩容任务完成后，最后一个线程会重置sizeCtl为正值
                 */
                // TODO:如果if条件为true，说明sizeCtl<=-1，又因为进入该方法时sizeCtl>=0，所以说明sizeCtl被其他线程已经改变，说明其他线程正在进行扩容，则当前线程帮助扩容。
                if (sc < 0) {
                    Node<K,V>[] nt;
                    /**
                     * TODO:
                     *  扩容兼容性检查：通过以下条件判断当前线程是否可以参与协助扩容
                     *  1.(sc >>> RESIZE_STAMP_SHIFT) != rs：检查当前扩容的标识戳是否匹配，不匹配则不参与
                     *  2.sc == rs + 1：表示扩容结束
                     *  3.sc == rs + MAX_RESIZERS：表示已达到最大并发扩容线程数
                     *  4.(nt = nextTable) == null：nextTable为空，尚未准备好新表
                     *  5.transferIndex <= 0：没有剩余的转移任务
                     */
                    if ((sc >>> RESIZE_STAMP_SHIFT) != rs || sc == rs + 1 ||
                        sc == rs + MAX_RESIZERS || (nt = nextTable) == null ||
                        transferIndex <= 0)
                        break;
                    // TODO:如果以上条件都不满足，说明当前线程可以参与扩容，则尝试使用CAS操作将sizeCtl加1。
                    if (U.compareAndSwapInt(this, SIZECTL, sc, sc + 1))
                        transfer(tab, nt);
                }
                /**
                 * TODO:
                 *  执行到这里时，说明没有其他线程进行扩容，当前线程尝试使用CAS操作设置sizeCtl标记，获取扩容权限
                 *  第一个触发扩容的线程会初始化nextTable并设置sizeCtl为(rs << RESIZE_STAMP_SHIFT) + 2
                 */
                else if (U.compareAndSwapInt(this, SIZECTL, sc,
                                             (rs << RESIZE_STAMP_SHIFT) + 2))
                    transfer(tab, null);
            }
        }
    }

    /**
     * 将每个桶中的节点移动和/或复制到新表中。
     * 参见上文解释。
     */
    private final void transfer(Node<K,V>[] tab, Node<K,V>[] nextTab) {
        /**
         * TODO:
         *  变量说明:
         *      n: 当前散列表的长度
         *      stride: 每个线程处理的桶数量。
         *      tab: 当前散列表的快照
         *      nextTab: 下一个散列表
         */
        int n = tab.length, stride;
        /**
         * TODO:
         *  通过计算 CPU 核心数和 Map 数组的长度得到每个线程（CPU）要帮助处理多少个桶，并且这里每个线程处理都是平均的。
         *  默认每个线程处理 16 个桶。因此，如果长度是 16 的时候，扩容的时候只会有一个线程扩容。
         */
        if ((stride = (NCPU > 1) ? (n >>> 3) / NCPU : n) < MIN_TRANSFER_STRIDE)
            stride = MIN_TRANSFER_STRIDE; // subdivide range
        // TODO:如果nextTab为null，说明当前线程是第一个进行扩容的线程，则初始化nextTab。
        if (nextTab == null) {            // initiating
            try {
                // TODO:初始化下一个散列表的长度为当前散列表的两倍
                @SuppressWarnings("unchecked")
                Node<K,V>[] nt = (Node<K,V>[])new Node<?,?>[n << 1];
                nextTab = nt;
            } catch (Throwable ex) {      // try to cope with OOME
                // TODO:数组扩容的时候有可能出现OOM异常，这时需要将sizeCtl设置为Integer.MAX_VALUE，以表示异常
                sizeCtl = Integer.MAX_VALUE;
                return;
            }
            // 扩容完成后，设置nextTable为nextTab
            nextTable = nextTab;
            /**
             * TODO:
             *  transferIndex用以标识扩容总的进度，默认设置为原数组长度。
             *  因为扩容时候的元素迁移是从最末的元素开始的，所以迁移的时候下标是递减的，从下面的--i操作就能看出来
             */
            transferIndex = n;
        }
        /**
         * TODO:
         *  变量说明:
         *      nextn: 下一个散列表的长度
         *      fwd: 扩容时准备的特殊节点，ForwardingNode类型，在转移旧表桶时会将其作为旧表桶的头结点，用于标识该桶已经被转移到新表中，方便其他线程的相关操作。
         *      advance: 该参数指的是是否继续递减转移下一个桶，如果为 true，表示可以继续向后推进，反之，说明还没有处理好当前桶，不能推进。
         *      finishing: 用于表示table里面的所有元素是否迁移完毕。
         */
        int nextn = nextTab.length;
        ForwardingNode<K,V> fwd = new ForwardingNode<K,V>(nextTab);
        boolean advance = true;
        boolean finishing = false; // to ensure sweep before committing nextTab
        // TODO:死循环开始转移。多线程并发转移就是在这个死循环中，根据一个 finishing 变量来判断，该变量为 true 表示扩容结束，否则继续扩容。
        for (int i = 0, bound = 0;;) {
            Node<K,V> f; int fh;
            // TODO:如果当前线程可以向后推进；这个循环就是控制 i 递减。同时，每个线程都会进入这里取得自己需要转移的桶的区间
            while (advance) {
                /**
                 * TODO:
                 *  变量说明:
                 *      i: 当前线程处理的桶(bucket)的索引。扩容过程中，线程从高位桶向低位桶迁移(从数组尾部向头部方向)
                 *      bound: 这个参数指的是当前线程此次可以处理的区间的最小下标，超过这个下标，就需要重新领取区间或者结束扩容
                 *      nextIndex: 下一批任务的起始索引
                 *      nextBound: 下一批任务的下界，表示下一轮任务的结束索引
                 */
                int nextIndex, nextBound;
                /**
                 * TODO:
                 *  条件分析:
                 *      1.(--i >= bound)，判断当前线程负责的桶转移任务是否全部完成，根据i和bound的关系来判断，然后决定是否可以向下推进。
                 *          1.1如果为true，说明当前线程的桶转移任务还没有完成，需要继续处理当前桶，不能向下推进。
                 *          1.2如果为false，说明当前线程的桶转移任务已经完成，需要判断条件2决定是否可以向下推进。
                 *      2.finishing，判断整个散列表的转移是否已经完成。
                 *          2.1如果为true，说明整个散列表的转移已经完成，则不能向下推进。
                 *          2.2如果为false，说明整个散列表的转移还没有完成，则当前线程可以向下推进，领取下一批任务。
                 *      3.当前线程第一次进入该while循环时，该if分支不会执行，而是会进入最后一个else if分支初始化相关变量。
                 */
                if (--i >= bound || finishing)
                    advance = false;
                /**
                 * TODO:
                 *  条件分析:
                 *      (nextIndex = transferIndex) <= 0，首先将transferIndex赋值给nextIndex，然后判断整个散列表的转移任务是否已经完成。
                 *      1.如果为true，说明整个散列表的转移任务已经完成，则不能向下推进。
                 *      2.如果为false，说明整个散列表的转移任务还没有完成，则当前线程可以向下推进，领取下一批任务。
                 */
                else if ((nextIndex = transferIndex) <= 0) {
                    i = -1;
                    advance = false;
                }
                /**
                 * TODO:
                 *  当前线程使用CAS操作尝试修改 transferIndex，剩余的区间值供后面的线程使用。
                 *  如果CAS成功，说明当前线程已经成功领取了一批任务，更新 bound 和 i 的值。
                 *  如果CAS失败，说明其他线程已经领取了这批任务，则当前线程需要重新领取任务。
                 */
                else if (U.compareAndSwapInt
                         (this, TRANSFERINDEX, nextIndex,
                          nextBound = (nextIndex > stride ?
                                       nextIndex - stride : 0))) {
                    bound = nextBound;
                    i = nextIndex - 1;
                    advance = false;
                }
            }
            /**
             * TODO:
             *  条件分析:
             *      1.i < 0，如果为true，说明当前线程是处理最后一段连续区域桶的线程，说明扩容已经结束。
             *      2.i >= n，目前不知道为什么会出现这种情况，可能是处理异常情况。
             *      3.i + n >= nextn，目前不知道为什么会出现这种情况，可能是处理异常情况。
             */
            if (i < 0 || i >= n || i + n >= nextn) {
                // TODO:一般来说，执行到这里时，说明当前线程是处理最后一段连续区域桶的线程。
                int sc;
                // TODO:如果finishing为true，说明整个散列表的转移已经完成，更新相关变量，直接返回。
                if (finishing) {
                    nextTable = null;
                    table = nextTab;
                    sizeCtl = (n << 1) - (n >>> 1);
                    return;
                }
                // TODO:如果finishing为false，说明整个散列表的转移还没有完成，其他线程还在继续转移，当前线程需要更新相关变量，决定是否直接退出，或再次回退i变量继续帮助转移。
                if (U.compareAndSwapInt(this, SIZECTL, sc = sizeCtl, sc - 1)) {
                    if ((sc - 2) != resizeStamp(n) << RESIZE_STAMP_SHIFT)
                        return;
                    finishing = advance = true;
                    i = n; // recheck before commit
                }
            }
            /**
             * TODO:
             *  处理当前桶为空的情况，尝试使用CAS操作在该索引设置ForwardingNode节点。
             *  CAS操作的返回值赋值给advance变量，表示是否可以继续向下推进。
             *  如果CAS操作成功，说明当前桶已经被转移到新表中，可以继续向下推进。
             *  如果CAS操作失败，说明存在其他线程改变了该桶，不能继续向下推进，当前线程需要重新处理该桶。
             */
            else if ((f = tabAt(tab, i)) == null)
                advance = casTabAt(tab, i, null, fwd);
            // TODO:处理当前桶为ForwardingNode类型的情况，说明该桶已经被转移到新表中。
            else if ((fh = f.hash) == MOVED)
                advance = true; // already processed
            else {
                // TODO:锁住该桶进行实际转移操作
                synchronized (f) {
                    if (tabAt(tab, i) == f) {
                        Node<K,V> ln, hn;
                        if (fh >= 0) {
                            int runBit = fh & n;
                            Node<K,V> lastRun = f;
                            for (Node<K,V> p = f.next; p != null; p = p.next) {
                                int b = p.hash & n;
                                if (b != runBit) {
                                    runBit = b;
                                    lastRun = p;
                                }
                            }
                            if (runBit == 0) {
                                ln = lastRun;
                                hn = null;
                            }
                            else {
                                hn = lastRun;
                                ln = null;
                            }
                            for (Node<K,V> p = f; p != lastRun; p = p.next) {
                                int ph = p.hash; K pk = p.key; V pv = p.val;
                                if ((ph & n) == 0)
                                    ln = new Node<K,V>(ph, pk, pv, ln);
                                else
                                    hn = new Node<K,V>(ph, pk, pv, hn);
                            }
                            setTabAt(nextTab, i, ln);
                            setTabAt(nextTab, i + n, hn);
                            setTabAt(tab, i, fwd);
                            advance = true;
                        }
                        else if (f instanceof TreeBin) {
                            TreeBin<K,V> t = (TreeBin<K,V>)f;
                            TreeNode<K,V> lo = null, loTail = null;
                            TreeNode<K,V> hi = null, hiTail = null;
                            int lc = 0, hc = 0;
                            for (Node<K,V> e = t.first; e != null; e = e.next) {
                                int h = e.hash;
                                TreeNode<K,V> p = new TreeNode<K,V>
                                    (h, e.key, e.val, null, null);
                                if ((h & n) == 0) {
                                    if ((p.prev = loTail) == null)
                                        lo = p;
                                    else
                                        loTail.next = p;
                                    loTail = p;
                                    ++lc;
                                }
                                else {
                                    if ((p.prev = hiTail) == null)
                                        hi = p;
                                    else
                                        hiTail.next = p;
                                    hiTail = p;
                                    ++hc;
                                }
                            }
                            ln = (lc <= UNTREEIFY_THRESHOLD) ? untreeify(lo) :
                                (hc != 0) ? new TreeBin<K,V>(lo) : t;
                            hn = (hc <= UNTREEIFY_THRESHOLD) ? untreeify(hi) :
                                (lc != 0) ? new TreeBin<K,V>(hi) : t;
                            setTabAt(nextTab, i, ln);
                            setTabAt(nextTab, i + n, hn);
                            setTabAt(tab, i, fwd);
                            advance = true;
                        }
                    }
                }
            }
        }
    }

    /* ---------------- Counter support -------------- */

    /**
     * 用于分布式计数的填充单元。
     * 改编自LongAdder和Striped64。
     * 有关解释，请参见它们的内部文档。
     */
    @sun.misc.Contended static final class CounterCell {
        volatile long value;
        CounterCell(long x) { value = x; }
    }

    final long sumCount() {
        CounterCell[] as = counterCells; CounterCell a;
        long sum = baseCount;
        if (as != null) {
            for (int i = 0; i < as.length; ++i) {
                if ((a = as[i]) != null)
                    sum += a.value;
            }
        }
        return sum;
    }

    /**
     * TODO:
     *  该方法与{@link java.util.concurrent.atomic.LongAdder#longAccumulate}方法非常类似。
     *  相关说明请参见{@link java.util.concurrent.atomic.LongAdder}的内部文档。
     *  该方法主要作用:创建或者扩容累加单元数组，为当前线程创建累加单元或寻找累加单元，在Base字段或累加单元上进行累加操作。
     */
    private final void fullAddCount(long x, boolean wasUncontended) {
        int h;
        if ((h = ThreadLocalRandom.getProbe()) == 0) {
            ThreadLocalRandom.localInit();      // force initialization
            h = ThreadLocalRandom.getProbe();
            wasUncontended = true;
        }
        boolean collide = false;                // True if last slot nonempty
        for (;;) {
            CounterCell[] as; CounterCell a; int n; long v;
            if ((as = counterCells) != null && (n = as.length) > 0) {
                if ((a = as[(n - 1) & h]) == null) {
                    if (cellsBusy == 0) {            // Try to attach new Cell
                        CounterCell r = new CounterCell(x); // Optimistic create
                        if (cellsBusy == 0 &&
                            U.compareAndSwapInt(this, CELLSBUSY, 0, 1)) {
                            boolean created = false;
                            try {               // Recheck under lock
                                CounterCell[] rs; int m, j;
                                if ((rs = counterCells) != null &&
                                    (m = rs.length) > 0 &&
                                    rs[j = (m - 1) & h] == null) {
                                    rs[j] = r;
                                    created = true;
                                }
                            } finally {
                                cellsBusy = 0;
                            }
                            if (created)
                                break;
                            continue;           // Slot is now non-empty
                        }
                    }
                    collide = false;
                }
                else if (!wasUncontended)       // CAS already known to fail
                    wasUncontended = true;      // Continue after rehash
                else if (U.compareAndSwapLong(a, CELLVALUE, v = a.value, v + x))
                    break;
                else if (counterCells != as || n >= NCPU)
                    collide = false;            // At max size or stale
                else if (!collide)
                    collide = true;
                else if (cellsBusy == 0 &&
                         U.compareAndSwapInt(this, CELLSBUSY, 0, 1)) {
                    try {
                        if (counterCells == as) {// Expand table unless stale
                            CounterCell[] rs = new CounterCell[n << 1];
                            for (int i = 0; i < n; ++i)
                                rs[i] = as[i];
                            counterCells = rs;
                        }
                    } finally {
                        cellsBusy = 0;
                    }
                    collide = false;
                    continue;                   // Retry with expanded table
                }
                h = ThreadLocalRandom.advanceProbe(h);
            }
            else if (cellsBusy == 0 && counterCells == as &&
                     U.compareAndSwapInt(this, CELLSBUSY, 0, 1)) {
                boolean init = false;
                try {                           // Initialize table
                    if (counterCells == as) {
                        CounterCell[] rs = new CounterCell[2];
                        rs[h & 1] = new CounterCell(x);
                        counterCells = rs;
                        init = true;
                    }
                } finally {
                    cellsBusy = 0;
                }
                if (init)
                    break;
            }
            else if (U.compareAndSwapLong(this, BASECOUNT, v = baseCount, v + x))
                break;                          // Fall back on using base
        }
    }

    /* ---------------- Conversion from/to TreeBins -------------- */

    /**
     * 替换给定索引处桶中的所有链接节点，除非表太小，在这种情况下，会调整表的大小。
     */
    private final void treeifyBin(Node<K,V>[] tab, int index) {
        Node<K,V> b; int n, sc;
        if (tab != null) {
            // TODO:如果if条件为ture，说明当前散列表长度太小，需要进行扩容操作。
            if ((n = tab.length) < MIN_TREEIFY_CAPACITY)
                tryPresize(n << 1);
            // TODO:如果else if条件为true，说明当前桶仍是正常链表，需要将该桶进行树化。
            else if ((b = tabAt(tab, index)) != null && b.hash >= 0) {
                // 锁住当前桶
                synchronized (b) {
                    // TODO:双重检查，可能存在其他线程改变了当前桶的第一个节点。
                    if (tabAt(tab, index) == b) {
                        TreeNode<K,V> hd = null, tl = null;
                        for (Node<K,V> e = b; e != null; e = e.next) {
                            TreeNode<K,V> p =
                                new TreeNode<K,V>(e.hash, e.key, e.val,
                                                  null, null);
                            if ((p.prev = tl) == null)
                                hd = p;
                            else
                                tl.next = p;
                            tl = p;
                        }
                        setTabAt(tab, index, new TreeBin<K,V>(hd));
                    }
                }
            }
        }
    }

    /**
     * 返回一个非TreeNode节点的列表，替换给定列表中的节点。
     */
    static <K,V> Node<K,V> untreeify(Node<K,V> b) {
        Node<K,V> hd = null, tl = null;
        for (Node<K,V> q = b; q != null; q = q.next) {
            Node<K,V> p = new Node<K,V>(q.hash, q.key, q.val, null);
            if (tl == null)
                hd = p;
            else
                tl.next = p;
            tl = p;
        }
        return hd;
    }

    /* ---------------- TreeNodes -------------- */

    /**
     * 用于TreeBins的节点
     *
     * TODO:一句话总结，作为 treebin 的节点，存储 parent，left,right
     */
    static final class TreeNode<K,V> extends Node<K,V> {
        TreeNode<K,V> parent;  // red-black tree links
        TreeNode<K,V> left;
        TreeNode<K,V> right;
        TreeNode<K,V> prev;    // needed to unlink next upon deletion
        boolean red;

        TreeNode(int hash, K key, V val, Node<K,V> next,
                 TreeNode<K,V> parent) {
            super(hash, key, val, next);
            this.parent = parent;
        }

        Node<K,V> find(int h, Object k) {
            return findTreeNode(h, k, null);
        }

        /**
         * 返回从给定根节点开始查找给定键对应的TreeNode（如果未找到则返回null）。
         */
        final TreeNode<K,V> findTreeNode(int h, Object k, Class<?> kc) {
            if (k != null) {
                TreeNode<K,V> p = this;
                do  {
                    int ph, dir; K pk; TreeNode<K,V> q;
                    TreeNode<K,V> pl = p.left, pr = p.right;
                    if ((ph = p.hash) > h)
                        p = pl;
                    else if (ph < h)
                        p = pr;
                    else if ((pk = p.key) == k || (pk != null && k.equals(pk)))
                        return p;
                    else if (pl == null)
                        p = pr;
                    else if (pr == null)
                        p = pl;
                    else if ((kc != null ||
                              (kc = comparableClassFor(k)) != null) &&
                             (dir = compareComparables(kc, k, pk)) != 0)
                        p = (dir < 0) ? pl : pr;
                    else if ((q = pr.findTreeNode(h, k, kc)) != null)
                        return q;
                    else
                        p = pl;
                } while (p != null);
            }
            return null;
        }
    }

    /* ---------------- TreeBins -------------- */

    /**
     * 用于桶头的TreeNodes。TreeBins不存储用户键或值，而是指向TreeNodes列表及其根节点。
     * 它们还维护一个寄生式读写锁，迫使写入者（持有桶锁）等待读取者（不持有锁）在进行树重构操作之前完成操作。
     *
     * TODO:一句话总结，作为树桶的头节点，存储root和first
     */
    static final class TreeBin<K,V> extends Node<K,V> {
        TreeNode<K,V> root;
        volatile TreeNode<K,V> first;
        volatile Thread waiter;
        volatile int lockState;
        // values for lockState
        static final int WRITER = 1; // set while holding write lock
        static final int WAITER = 2; // set when waiting for write lock
        static final int READER = 4; // increment value for setting read lock

        /**
         * 用于在哈希码相等且不可比较时对插入进行排序的决胜工具。
         * 我们不需要完全排序，只需要一个一致的插入规则来维护重新平衡时的等价性。
         * 进行超出必要程度的决胜可以简化一些测试工作。
         */
        static int tieBreakOrder(Object a, Object b) {
            int d;
            if (a == null || b == null ||
                (d = a.getClass().getName().
                 compareTo(b.getClass().getName())) == 0)
                d = (System.identityHashCode(a) <= System.identityHashCode(b) ?
                     -1 : 1);
            return d;
        }

        /**
         * 创建以 b 为头的初始节点集的桶。
         */
        TreeBin(TreeNode<K,V> b) {
            super(TREEBIN, null, null, null);
            this.first = b;
            TreeNode<K,V> r = null;
            for (TreeNode<K,V> x = b, next; x != null; x = next) {
                next = (TreeNode<K,V>)x.next;
                x.left = x.right = null;
                if (r == null) {
                    x.parent = null;
                    x.red = false;
                    r = x;
                }
                else {
                    K k = x.key;
                    int h = x.hash;
                    Class<?> kc = null;
                    for (TreeNode<K,V> p = r;;) {
                        int dir, ph;
                        K pk = p.key;
                        if ((ph = p.hash) > h)
                            dir = -1;
                        else if (ph < h)
                            dir = 1;
                        else if ((kc == null &&
                                  (kc = comparableClassFor(k)) == null) ||
                                 (dir = compareComparables(kc, k, pk)) == 0)
                            dir = tieBreakOrder(k, pk);
                            TreeNode<K,V> xp = p;
                        if ((p = (dir <= 0) ? p.left : p.right) == null) {
                            x.parent = xp;
                            if (dir <= 0)
                                xp.left = x;
                            else
                                xp.right = x;
                            r = balanceInsertion(r, x);
                            break;
                        }
                    }
                }
            }
            this.root = r;
            assert checkInvariants(root);
        }

        /**
         * 获取用于树重构的写锁。
         */
        private final void lockRoot() {
            if (!U.compareAndSwapInt(this, LOCKSTATE, 0, WRITER))
                contendedLock(); // offload to separate method
        }

        /**
         * 释放用于树重构的写锁。
         */
        private final void unlockRoot() {
            lockState = 0;
        }

        /**
         * 可能会阻塞等待根锁。
         */
        private final void contendedLock() {
            boolean waiting = false;
            for (int s;;) {
                if (((s = lockState) & ~WAITER) == 0) {
                    if (U.compareAndSwapInt(this, LOCKSTATE, s, WRITER)) {
                        if (waiting)
                            waiter = null;
                        return;
                    }
                }
                else if ((s & WAITER) == 0) {
                    if (U.compareAndSwapInt(this, LOCKSTATE, s, s | WAITER)) {
                        waiting = true;
                        waiter = Thread.currentThread();
                    }
                }
                else if (waiting)
                    LockSupport.park(this);
            }
        }

        /**
         * 返回匹配的节点，如果没有则返回null。
         * 尝试使用从根开始的树比较进行搜索，但当锁不可用时继续进行线性搜索。
         */
        final Node<K,V> find(int h, Object k) {
            if (k != null) {
                for (Node<K,V> e = first; e != null; ) {
                    int s; K ek;
                    if (((s = lockState) & (WAITER|WRITER)) != 0) {
                        if (e.hash == h &&
                            ((ek = e.key) == k || (ek != null && k.equals(ek))))
                            return e;
                        e = e.next;
                    }
                    else if (U.compareAndSwapInt(this, LOCKSTATE, s,
                                                 s + READER)) {
                        TreeNode<K,V> r, p;
                        try {
                            p = ((r = root) == null ? null :
                                 r.findTreeNode(h, k, null));
                        } finally {
                            Thread w;
                            if (U.getAndAddInt(this, LOCKSTATE, -READER) ==
                                (READER|WAITER) && (w = waiter) != null)
                                LockSupport.unpark(w);
                        }
                        return p;
                    }
                }
            }
            return null;
        }

        /**
         * 查找或添加节点。
         * @return 如果添加了节点则返回null
         */
        final TreeNode<K,V> putTreeVal(int h, K k, V v) {
            Class<?> kc = null;
            boolean searched = false;
            for (TreeNode<K,V> p = root;;) {
                int dir, ph; K pk;
                if (p == null) {
                    first = root = new TreeNode<K,V>(h, k, v, null, null);
                    break;
                }
                else if ((ph = p.hash) > h)
                    dir = -1;
                else if (ph < h)
                    dir = 1;
                else if ((pk = p.key) == k || (pk != null && k.equals(pk)))
                    return p;
                else if ((kc == null &&
                          (kc = comparableClassFor(k)) == null) ||
                         (dir = compareComparables(kc, k, pk)) == 0) {
                    if (!searched) {
                        TreeNode<K,V> q, ch;
                        searched = true;
                        if (((ch = p.left) != null &&
                             (q = ch.findTreeNode(h, k, kc)) != null) ||
                            ((ch = p.right) != null &&
                             (q = ch.findTreeNode(h, k, kc)) != null))
                            return q;
                    }
                    dir = tieBreakOrder(k, pk);
                }

                TreeNode<K,V> xp = p;
                if ((p = (dir <= 0) ? p.left : p.right) == null) {
                    TreeNode<K,V> x, f = first;
                    first = x = new TreeNode<K,V>(h, k, v, f, xp);
                    if (f != null)
                        f.prev = x;
                    if (dir <= 0)
                        xp.left = x;
                    else
                        xp.right = x;
                    if (!xp.red)
                        x.red = true;
                    else {
                        lockRoot();
                        try {
                            root = balanceInsertion(root, x);
                        } finally {
                            unlockRoot();
                        }
                    }
                    break;
                }
            }
            assert checkInvariants(root);
            return null;
        }

        /**
         * 移除给定的节点，该节点在调用前必须存在。
         * 这比典型的红黑树删除代码更加复杂，因为我们不能交换内部节点的内容和一个被"next"指针固定的叶子继承者，这些指针可以独立于锁进行访问。
         * 所以我们转而交换树的链接关系。
         *
         * @return 如果现在太小，则返回true，应该取消树化
         */
        final boolean removeTreeNode(TreeNode<K,V> p) {
            TreeNode<K,V> next = (TreeNode<K,V>)p.next;
            TreeNode<K,V> pred = p.prev;  // unlink traversal pointers
            TreeNode<K,V> r, rl;
            if (pred == null)
                first = next;
            else
                pred.next = next;
            if (next != null)
                next.prev = pred;
            if (first == null) {
                root = null;
                return true;
            }
            if ((r = root) == null || r.right == null || // too small
                (rl = r.left) == null || rl.left == null)
                return true;
            lockRoot();
            try {
                TreeNode<K,V> replacement;
                TreeNode<K,V> pl = p.left;
                TreeNode<K,V> pr = p.right;
                if (pl != null && pr != null) {
                    TreeNode<K,V> s = pr, sl;
                    while ((sl = s.left) != null) // find successor
                        s = sl;
                    boolean c = s.red; s.red = p.red; p.red = c; // swap colors
                    TreeNode<K,V> sr = s.right;
                    TreeNode<K,V> pp = p.parent;
                    if (s == pr) { // p was s's direct parent
                        p.parent = s;
                        s.right = p;
                    }
                    else {
                        TreeNode<K,V> sp = s.parent;
                        if ((p.parent = sp) != null) {
                            if (s == sp.left)
                                sp.left = p;
                            else
                                sp.right = p;
                        }
                        if ((s.right = pr) != null)
                            pr.parent = s;
                    }
                    p.left = null;
                    if ((p.right = sr) != null)
                        sr.parent = p;
                    if ((s.left = pl) != null)
                        pl.parent = s;
                    if ((s.parent = pp) == null)
                        r = s;
                    else if (p == pp.left)
                        pp.left = s;
                    else
                        pp.right = s;
                    if (sr != null)
                        replacement = sr;
                    else
                        replacement = p;
                }
                else if (pl != null)
                    replacement = pl;
                else if (pr != null)
                    replacement = pr;
                else
                    replacement = p;
                if (replacement != p) {
                    TreeNode<K,V> pp = replacement.parent = p.parent;
                    if (pp == null)
                        r = replacement;
                    else if (p == pp.left)
                        pp.left = replacement;
                    else
                        pp.right = replacement;
                    p.left = p.right = p.parent = null;
                }

                root = (p.red) ? r : balanceDeletion(r, replacement);

                if (p == replacement) {  // detach pointers
                    TreeNode<K,V> pp;
                    if ((pp = p.parent) != null) {
                        if (p == pp.left)
                            pp.left = null;
                        else if (p == pp.right)
                            pp.right = null;
                        p.parent = null;
                    }
                }
            } finally {
                unlockRoot();
            }
            assert checkInvariants(root);
            return false;
        }

        /* ------------------------------------------------------------ */
        // Red-black tree methods, all adapted from CLR

        static <K,V> TreeNode<K,V> rotateLeft(TreeNode<K,V> root,
                                              TreeNode<K,V> p) {
            TreeNode<K,V> r, pp, rl;
            if (p != null && (r = p.right) != null) {
                if ((rl = p.right = r.left) != null)
                    rl.parent = p;
                if ((pp = r.parent = p.parent) == null)
                    (root = r).red = false;
                else if (pp.left == p)
                    pp.left = r;
                else
                    pp.right = r;
                r.left = p;
                p.parent = r;
            }
            return root;
        }

        static <K,V> TreeNode<K,V> rotateRight(TreeNode<K,V> root,
                                               TreeNode<K,V> p) {
            TreeNode<K,V> l, pp, lr;
            if (p != null && (l = p.left) != null) {
                if ((lr = p.left = l.right) != null)
                    lr.parent = p;
                if ((pp = l.parent = p.parent) == null)
                    (root = l).red = false;
                else if (pp.right == p)
                    pp.right = l;
                else
                    pp.left = l;
                l.right = p;
                p.parent = l;
            }
            return root;
        }

        static <K,V> TreeNode<K,V> balanceInsertion(TreeNode<K,V> root,
                                                    TreeNode<K,V> x) {
            x.red = true;
            for (TreeNode<K,V> xp, xpp, xppl, xppr;;) {
                if ((xp = x.parent) == null) {
                    x.red = false;
                    return x;
                }
                else if (!xp.red || (xpp = xp.parent) == null)
                    return root;
                if (xp == (xppl = xpp.left)) {
                    if ((xppr = xpp.right) != null && xppr.red) {
                        xppr.red = false;
                        xp.red = false;
                        xpp.red = true;
                        x = xpp;
                    }
                    else {
                        if (x == xp.right) {
                            root = rotateLeft(root, x = xp);
                            xpp = (xp = x.parent) == null ? null : xp.parent;
                        }
                        if (xp != null) {
                            xp.red = false;
                            if (xpp != null) {
                                xpp.red = true;
                                root = rotateRight(root, xpp);
                            }
                        }
                    }
                }
                else {
                    if (xppl != null && xppl.red) {
                        xppl.red = false;
                        xp.red = false;
                        xpp.red = true;
                        x = xpp;
                    }
                    else {
                        if (x == xp.left) {
                            root = rotateRight(root, x = xp);
                            xpp = (xp = x.parent) == null ? null : xp.parent;
                        }
                        if (xp != null) {
                            xp.red = false;
                            if (xpp != null) {
                                xpp.red = true;
                                root = rotateLeft(root, xpp);
                            }
                        }
                    }
                }
            }
        }

        static <K,V> TreeNode<K,V> balanceDeletion(TreeNode<K,V> root,
                                                   TreeNode<K,V> x) {
            for (TreeNode<K,V> xp, xpl, xpr;;)  {
                if (x == null || x == root)
                    return root;
                else if ((xp = x.parent) == null) {
                    x.red = false;
                    return x;
                }
                else if (x.red) {
                    x.red = false;
                    return root;
                }
                else if ((xpl = xp.left) == x) {
                    if ((xpr = xp.right) != null && xpr.red) {
                        xpr.red = false;
                        xp.red = true;
                        root = rotateLeft(root, xp);
                        xpr = (xp = x.parent) == null ? null : xp.right;
                    }
                    if (xpr == null)
                        x = xp;
                    else {
                        TreeNode<K,V> sl = xpr.left, sr = xpr.right;
                        if ((sr == null || !sr.red) &&
                            (sl == null || !sl.red)) {
                            xpr.red = true;
                            x = xp;
                        }
                        else {
                            if (sr == null || !sr.red) {
                                if (sl != null)
                                    sl.red = false;
                                xpr.red = true;
                                root = rotateRight(root, xpr);
                                xpr = (xp = x.parent) == null ?
                                    null : xp.right;
                            }
                            if (xpr != null) {
                                xpr.red = (xp == null) ? false : xp.red;
                                if ((sr = xpr.right) != null)
                                    sr.red = false;
                            }
                            if (xp != null) {
                                xp.red = false;
                                root = rotateLeft(root, xp);
                            }
                            x = root;
                        }
                    }
                }
                else { // symmetric
                    if (xpl != null && xpl.red) {
                        xpl.red = false;
                        xp.red = true;
                        root = rotateRight(root, xp);
                        xpl = (xp = x.parent) == null ? null : xp.left;
                    }
                    if (xpl == null)
                        x = xp;
                    else {
                        TreeNode<K,V> sl = xpl.left, sr = xpl.right;
                        if ((sl == null || !sl.red) &&
                            (sr == null || !sr.red)) {
                            xpl.red = true;
                            x = xp;
                        }
                        else {
                            if (sl == null || !sl.red) {
                                if (sr != null)
                                    sr.red = false;
                                xpl.red = true;
                                root = rotateLeft(root, xpl);
                                xpl = (xp = x.parent) == null ?
                                    null : xp.left;
                            }
                            if (xpl != null) {
                                xpl.red = (xp == null) ? false : xp.red;
                                if ((sl = xpl.left) != null)
                                    sl.red = false;
                            }
                            if (xp != null) {
                                xp.red = false;
                                root = rotateRight(root, xp);
                            }
                            x = root;
                        }
                    }
                }
            }
        }

        /**
         * 递归不变性检查
         */
        static <K,V> boolean checkInvariants(TreeNode<K,V> t) {
            TreeNode<K,V> tp = t.parent, tl = t.left, tr = t.right,
                tb = t.prev, tn = (TreeNode<K,V>)t.next;
            if (tb != null && tb.next != t)
                return false;
            if (tn != null && tn.prev != t)
                return false;
            if (tp != null && t != tp.left && t != tp.right)
                return false;
            if (tl != null && (tl.parent != t || tl.hash > t.hash))
                return false;
            if (tr != null && (tr.parent != t || tr.hash < t.hash))
                return false;
            if (t.red && tl != null && tl.red && tr != null && tr.red)
                return false;
            if (tl != null && !checkInvariants(tl))
                return false;
            if (tr != null && !checkInvariants(tr))
                return false;
            return true;
        }

        private static final sun.misc.Unsafe U;
        private static final long LOCKSTATE;
        static {
            try {
                U = sun.misc.Unsafe.getUnsafe();
                Class<?> k = TreeBin.class;
                LOCKSTATE = U.objectFieldOffset
                    (k.getDeclaredField("lockState"));
            } catch (Exception e) {
                throw new Error(e);
            }
        }
    }

    /* ----------------Table Traversal -------------- */

    /**
     * 记录表格、其长度和当前遍历索引，用于那些在处理当前表格之前必须先处理转发表格区域的遍历器。
     */
    static final class TableStack<K,V> {
        int length;
        int index;
        Node<K,V>[] tab;
        TableStack<K,V> next;
    }

    /**
     * 封装了用于诸如containsValue之类方法的遍历逻辑；
     * 同时也作为其他迭代器和分割迭代器的基类。
     *
     * advance方法访问在迭代器构造时可达的每个仍然有效的节点，每个节点只访问一次。
     * 它可能会遗漏一些在访问该桶之后添加到桶中的节点，这对于一致性保证来说是可以接受的。
     * 在可能持续调整大小的情况下维护这一特性需要相当多的状态记录，这些状态记录在频繁的volatile访问中难以优化掉。
     * 即便如此，遍历仍保持合理的吞吐量。
     *
     * 通常，迭代过程是逐桶进行的，遍历链表。
     * 然而，如果表格已经调整了大小，那么所有未来的步骤必须同时遍历当前索引的桶以及(索引 + 基本大小)处的桶；
     * 对于进一步的大小调整也是如此。
     * 为了谨慎地处理多线程中用户共享迭代器的潜在情况，当表格读取的边界检查失败时，迭代会终止。
     */
    static class Traverser<K,V> {
        Node<K,V>[] tab;        // current table; updated if resized
        Node<K,V> next;         // the next entry to use
        TableStack<K,V> stack, spare; // to save/restore on ForwardingNodes
        int index;              // index of bin to use next
        int baseIndex;          // current index of initial table
        int baseLimit;          // index bound for initial table
        final int baseSize;     // initial table size

        Traverser(Node<K,V>[] tab, int size, int index, int limit) {
            this.tab = tab;
            this.baseSize = size;
            this.baseIndex = this.index = index;
            this.baseLimit = limit;
            this.next = null;
        }

        /**
         * 如果可能则前进，返回下一个有效节点，如果没有则返回null。
         */
        final Node<K,V> advance() {
            Node<K,V> e;
            if ((e = next) != null)
                e = e.next;
            for (;;) {
                Node<K,V>[] t; int i, n;  // must use locals in checks
                if (e != null)
                    return next = e;
                if (baseIndex >= baseLimit || (t = tab) == null ||
                    (n = t.length) <= (i = index) || i < 0)
                    return next = null;
                if ((e = tabAt(t, i)) != null && e.hash < 0) {
                    if (e instanceof ForwardingNode) {
                        tab = ((ForwardingNode<K,V>)e).nextTable;
                        e = null;
                        pushState(t, i, n);
                        continue;
                    }
                    else if (e instanceof TreeBin)
                        e = ((TreeBin<K,V>)e).first;
                    else
                        e = null;
                }
                if (stack != null)
                    recoverState(n);
                else if ((index = i + baseSize) >= n)
                    index = ++baseIndex; // visit upper slots if present
            }
        }

        /**
         * 在遇到转发节点时保存遍历状态。
         */
        private void pushState(Node<K,V>[] t, int i, int n) {
            TableStack<K,V> s = spare;  // reuse if possible
            if (s != null)
                spare = s.next;
            else
                s = new TableStack<K,V>();
            s.tab = t;
            s.length = n;
            s.index = i;
            s.next = stack;
            stack = s;
        }

        /**
         * 可能弹出遍历状态。
         *
         * @param n 当前表的长度
         */
        private void recoverState(int n) {
            TableStack<K,V> s; int len;
            while ((s = stack) != null && (index += (len = s.length)) >= n) {
                n = len;
                index = s.index;
                tab = s.tab;
                s.tab = null;
                TableStack<K,V> next = s.next;
                s.next = spare; // save for reuse
                stack = next;
                spare = s;
            }
            if (s == null && (index += baseSize) >= n)
                index = ++baseIndex;
        }
    }

    /**
     * 键、值和条目迭代器的基类。
     * 向Traverser添加字段以支持iterator.remove操作。
     */
    static class BaseIterator<K,V> extends Traverser<K,V> {
        final ConcurrentHashMap<K,V> map;
        Node<K,V> lastReturned;
        BaseIterator(Node<K,V>[] tab, int size, int index, int limit,
                    ConcurrentHashMap<K,V> map) {
            super(tab, size, index, limit);
            this.map = map;
            advance();
        }

        public final boolean hasNext() { return next != null; }
        public final boolean hasMoreElements() { return next != null; }

        public final void remove() {
            Node<K,V> p;
            if ((p = lastReturned) == null)
                throw new IllegalStateException();
            lastReturned = null;
            map.replaceNode(p.key, null, null);
        }
    }

    static final class KeyIterator<K,V> extends BaseIterator<K,V>
        implements Iterator<K>, Enumeration<K> {
        KeyIterator(Node<K,V>[] tab, int index, int size, int limit,
                    ConcurrentHashMap<K,V> map) {
            super(tab, index, size, limit, map);
        }

        public final K next() {
            Node<K,V> p;
            if ((p = next) == null)
                throw new NoSuchElementException();
            K k = p.key;
            lastReturned = p;
            advance();
            return k;
        }

        public final K nextElement() { return next(); }
    }

    static final class ValueIterator<K,V> extends BaseIterator<K,V>
        implements Iterator<V>, Enumeration<V> {
        ValueIterator(Node<K,V>[] tab, int index, int size, int limit,
                      ConcurrentHashMap<K,V> map) {
            super(tab, index, size, limit, map);
        }

        public final V next() {
            Node<K,V> p;
            if ((p = next) == null)
                throw new NoSuchElementException();
            V v = p.val;
            lastReturned = p;
            advance();
            return v;
        }

        public final V nextElement() { return next(); }
    }

    static final class EntryIterator<K,V> extends BaseIterator<K,V>
        implements Iterator<Map.Entry<K,V>> {
        EntryIterator(Node<K,V>[] tab, int index, int size, int limit,
                      ConcurrentHashMap<K,V> map) {
            super(tab, index, size, limit, map);
        }

        public final Map.Entry<K,V> next() {
            Node<K,V> p;
            if ((p = next) == null)
                throw new NoSuchElementException();
            K k = p.key;
            V v = p.val;
            lastReturned = p;
            advance();
            return new MapEntry<K,V>(k, v, map);
        }
    }

    /**
     * EntryIterator的导出Entry
     */
    static final class MapEntry<K,V> implements Map.Entry<K,V> {
        final K key; // non-null
        V val;       // non-null
        final ConcurrentHashMap<K,V> map;
        MapEntry(K key, V val, ConcurrentHashMap<K,V> map) {
            this.key = key;
            this.val = val;
            this.map = map;
        }
        public K getKey()        { return key; }
        public V getValue()      { return val; }
        public int hashCode()    { return key.hashCode() ^ val.hashCode(); }
        public String toString() { return key + "=" + val; }

        public boolean equals(Object o) {
            Object k, v; Map.Entry<?,?> e;
            return ((o instanceof Map.Entry) &&
                    (k = (e = (Map.Entry<?,?>)o).getKey()) != null &&
                    (v = e.getValue()) != null &&
                    (k == key || k.equals(key)) &&
                    (v == val || v.equals(val)));
        }

        /**
         * 设置我们条目的值并写入到映射中。这里要返回的值有些随意。
         * 由于我们不必跟踪异步更改，最近的"之前的"值可能与我们返回的不同（或者可能已被移除，在这种情况下put将重新建立）。
         * 我们不能并且无法保证更多。
         */
        public V setValue(V value) {
            if (value == null) throw new NullPointerException();
            V v = val;
            val = value;
            map.put(key, value);
            return v;
        }
    }

    static final class KeySpliterator<K,V> extends Traverser<K,V>
        implements Spliterator<K> {
        long est;               // size estimate
        KeySpliterator(Node<K,V>[] tab, int size, int index, int limit,
                       long est) {
            super(tab, size, index, limit);
            this.est = est;
        }

        public Spliterator<K> trySplit() {
            int i, f, h;
            return (h = ((i = baseIndex) + (f = baseLimit)) >>> 1) <= i ? null :
                new KeySpliterator<K,V>(tab, baseSize, baseLimit = h,
                                        f, est >>>= 1);
        }

        public void forEachRemaining(Consumer<? super K> action) {
            if (action == null) throw new NullPointerException();
            for (Node<K,V> p; (p = advance()) != null;)
                action.accept(p.key);
        }

        public boolean tryAdvance(Consumer<? super K> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V> p;
            if ((p = advance()) == null)
                return false;
            action.accept(p.key);
            return true;
        }

        public long estimateSize() { return est; }

        public int characteristics() {
            return Spliterator.DISTINCT | Spliterator.CONCURRENT |
                Spliterator.NONNULL;
        }
    }

    static final class ValueSpliterator<K,V> extends Traverser<K,V>
        implements Spliterator<V> {
        long est;               // size estimate
        ValueSpliterator(Node<K,V>[] tab, int size, int index, int limit,
                         long est) {
            super(tab, size, index, limit);
            this.est = est;
        }

        public Spliterator<V> trySplit() {
            int i, f, h;
            return (h = ((i = baseIndex) + (f = baseLimit)) >>> 1) <= i ? null :
                new ValueSpliterator<K,V>(tab, baseSize, baseLimit = h,
                                          f, est >>>= 1);
        }

        public void forEachRemaining(Consumer<? super V> action) {
            if (action == null) throw new NullPointerException();
            for (Node<K,V> p; (p = advance()) != null;)
                action.accept(p.val);
        }

        public boolean tryAdvance(Consumer<? super V> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V> p;
            if ((p = advance()) == null)
                return false;
            action.accept(p.val);
            return true;
        }

        public long estimateSize() { return est; }

        public int characteristics() {
            return Spliterator.CONCURRENT | Spliterator.NONNULL;
        }
    }

    static final class EntrySpliterator<K,V> extends Traverser<K,V>
        implements Spliterator<Map.Entry<K,V>> {
        final ConcurrentHashMap<K,V> map; // To export MapEntry
        long est;               // size estimate
        EntrySpliterator(Node<K,V>[] tab, int size, int index, int limit,
                         long est, ConcurrentHashMap<K,V> map) {
            super(tab, size, index, limit);
            this.map = map;
            this.est = est;
        }

        public Spliterator<Map.Entry<K,V>> trySplit() {
            int i, f, h;
            return (h = ((i = baseIndex) + (f = baseLimit)) >>> 1) <= i ? null :
                new EntrySpliterator<K,V>(tab, baseSize, baseLimit = h,
                                          f, est >>>= 1, map);
        }

        public void forEachRemaining(Consumer<? super Map.Entry<K,V>> action) {
            if (action == null) throw new NullPointerException();
            for (Node<K,V> p; (p = advance()) != null; )
                action.accept(new MapEntry<K,V>(p.key, p.val, map));
        }

        public boolean tryAdvance(Consumer<? super Map.Entry<K,V>> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V> p;
            if ((p = advance()) == null)
                return false;
            action.accept(new MapEntry<K,V>(p.key, p.val, map));
            return true;
        }

        public long estimateSize() { return est; }

        public int characteristics() {
            return Spliterator.DISTINCT | Spliterator.CONCURRENT |
                Spliterator.NONNULL;
        }
    }

    // Parallel bulk operations

    /**
     * 计算批量任务的初始批次值。
     * 返回的值大约是在执行叶子操作之前通过二分法拆分任务的次数（减一）的2的幂。
     * 这个值计算起来更快，作为拆分指南比深度更方便使用，因为无论如何它在除以二的过程中会被使用。
     */
    final int batchFor(long b) {
        long n;
        if (b == Long.MAX_VALUE || (n = sumCount()) <= 1L || n < b)
            return 0;
        int sp = ForkJoinPool.getCommonPoolParallelism() << 2; // slack of 4
        return (b <= 0L || (n /= b) >= sp) ? sp : (int)n;
    }

    /**
     * 对每个（键，值）执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param action 要执行的操作
     * @since 1.8
     */
    public void forEach(long parallelismThreshold,
                        BiConsumer<? super K,? super V> action) {
        if (action == null) throw new NullPointerException();
        new ForEachMappingTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             action).invoke();
    }

    /**
     * 对每个（键，值）的非空转换执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不应用该操作）
     * @param action 要执行的操作
     * @param <U> 转换器的返回类型
     * @since 1.8
     */
    public <U> void forEach(long parallelismThreshold,
                            BiFunction<? super K, ? super V, ? extends U> transformer,
                            Consumer<? super U> action) {
        if (transformer == null || action == null)
            throw new NullPointerException();
        new ForEachTransformedMappingTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             transformer, action).invoke();
    }

    /**
     * 返回对每个（键，值）应用给定搜索函数得到的非空结果，如果没有则返回null。
     * 一旦成功，将抑制进一步的元素处理，并且忽略搜索函数的任何其他并行调用的结果。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param searchFunction 成功时返回非空结果的函数，否则返回null
     * @param <U> 搜索函数的返回类型
     * @return 对每个（键，值）应用给定搜索函数得到的非空结果，如果没有则返回null
     * @since 1.8
     */
    public <U> U search(long parallelismThreshold,
                        BiFunction<? super K, ? super V, ? extends U> searchFunction) {
        if (searchFunction == null) throw new NullPointerException();
        return new SearchMappingsTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             searchFunction, new AtomicReference<U>()).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有(key, value)对的给定转换的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不会被组合）
     * @param reducer 一个可交换的关联组合函数
     * @param <U> 转换器的返回类型
     * @return 所有(key, value)对的给定转换的累积结果
     * @since 1.8
     */
    public <U> U reduce(long parallelismThreshold,
                        BiFunction<? super K, ? super V, ? extends U> transformer,
                        BiFunction<? super U, ? super U, ? extends U> reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceMappingsTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有(key, value)对的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有(key, value)对的给定转换的累积结果
     * @since 1.8
     */
    public double reduceToDouble(long parallelismThreshold,
                                 ToDoubleBiFunction<? super K, ? super V> transformer,
                                 double basis,
                                 DoubleBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceMappingsToDoubleTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有(key, value)对的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有(key, value)对的给定转换的累积结果
     * @since 1.8
     */
    public long reduceToLong(long parallelismThreshold,
                             ToLongBiFunction<? super K, ? super V> transformer,
                             long basis,
                             LongBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceMappingsToLongTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有(key, value)对的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有(key, value)对的给定转换的累积结果
     * @since 1.8
     */
    public int reduceToInt(long parallelismThreshold,
                           ToIntBiFunction<? super K, ? super V> transformer,
                           int basis,
                           IntBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceMappingsToIntTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 对每个键执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param action 要执行的操作
     * @since 1.8
     */
    public void forEachKey(long parallelismThreshold,
                           Consumer<? super K> action) {
        if (action == null) throw new NullPointerException();
        new ForEachKeyTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             action).invoke();
    }

    /**
     * 对每个键的非空转换执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不应用该操作）
     * @param action 要执行的操作
     * @param <U> 转换器的返回类型
     * @since 1.8
     */
    public <U> void forEachKey(long parallelismThreshold,
                               Function<? super K, ? extends U> transformer,
                               Consumer<? super U> action) {
        if (transformer == null || action == null)
            throw new NullPointerException();
        new ForEachTransformedKeyTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             transformer, action).invoke();
    }

    /**
     * 返回对每个键应用给定搜索函数得到的非空结果，如果没有则返回null。
     * 一旦成功，将抑制进一步的元素处理，并且忽略搜索函数的任何其他并行调用的结果。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param searchFunction 成功时返回非空结果的函数，否则返回null
     * @param <U> 搜索函数的返回类型
     * @return 对每个键应用给定搜索函数得到的非空结果，如果没有则返回null
     * @since 1.8
     */
    public <U> U searchKeys(long parallelismThreshold,
                            Function<? super K, ? extends U> searchFunction) {
        if (searchFunction == null) throw new NullPointerException();
        return new SearchKeysTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             searchFunction, new AtomicReference<U>()).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有键的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param reducer 一个可交换的关联组合函数
     * @return 使用给定的reducer组合所有键的累积结果，如果没有则返回null
     * @since 1.8
     */
    public K reduceKeys(long parallelismThreshold,
                        BiFunction<? super K, ? super K, ? extends K> reducer) {
        if (reducer == null) throw new NullPointerException();
        return new ReduceKeysTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有键的给定转换的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不会被组合）
     * @param reducer 一个可交换的关联组合函数
     * @param <U> 转换器的返回类型
     * @return 所有键的给定转换的累积结果
     * @since 1.8
     */
    public <U> U reduceKeys(long parallelismThreshold,
                            Function<? super K, ? extends U> transformer,
         BiFunction<? super U, ? super U, ? extends U> reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceKeysTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有键的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有键的给定转换的累积结果
     * @since 1.8
     */
    public double reduceKeysToDouble(long parallelismThreshold,
                                     ToDoubleFunction<? super K> transformer,
                                     double basis,
                                     DoubleBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceKeysToDoubleTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有键的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有键的给定转换的累积结果
     * @since 1.8
     */
    public long reduceKeysToLong(long parallelismThreshold,
                                 ToLongFunction<? super K> transformer,
                                 long basis,
                                 LongBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceKeysToLongTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有键的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有键的给定转换的累积结果
     * @since 1.8
     */
    public int reduceKeysToInt(long parallelismThreshold,
                               ToIntFunction<? super K> transformer,
                               int basis,
                               IntBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceKeysToIntTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 对每个值执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param action 要执行的操作
     * @since 1.8
     */
    public void forEachValue(long parallelismThreshold,
                             Consumer<? super V> action) {
        if (action == null)
            throw new NullPointerException();
        new ForEachValueTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             action).invoke();
    }

    /**
     * 对每个值的非空转换执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不应用该操作）
     * @param action 要执行的操作
     * @param <U> 转换器的返回类型
     * @since 1.8
     */
    public <U> void forEachValue(long parallelismThreshold,
                                 Function<? super V, ? extends U> transformer,
                                 Consumer<? super U> action) {
        if (transformer == null || action == null)
            throw new NullPointerException();
        new ForEachTransformedValueTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             transformer, action).invoke();
    }

    /**
     * 返回对每个值应用给定搜索函数得到的非空结果，如果没有则返回null。
     * 一旦成功，将抑制进一步的元素处理，并且忽略搜索函数的任何其他并行调用的结果。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param searchFunction 成功时返回非空结果的函数，否则返回null
     * @param <U> 搜索函数的返回类型
     * @return 对每个值应用给定搜索函数得到的非空结果，如果没有则返回null
     * @since 1.8
     */
    public <U> U searchValues(long parallelismThreshold,
                              Function<? super V, ? extends U> searchFunction) {
        if (searchFunction == null) throw new NullPointerException();
        return new SearchValuesTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             searchFunction, new AtomicReference<U>()).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有值的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param reducer 一个可交换的关联组合函数
     * @return 使用给定的reducer组合所有值的累积结果
     * @since 1.8
     */
    public V reduceValues(long parallelismThreshold,
                          BiFunction<? super V, ? super V, ? extends V> reducer) {
        if (reducer == null) throw new NullPointerException();
        return new ReduceValuesTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有值的给定转换的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不会被组合）
     * @param reducer 一个可交换的关联组合函数
     * @param <U> 转换器的返回类型
     * @return 所有值的给定转换的累积结果
     * @since 1.8
     */
    public <U> U reduceValues(long parallelismThreshold,
                              Function<? super V, ? extends U> transformer,
                              BiFunction<? super U, ? super U, ? extends U> reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceValuesTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有值的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有值的给定转换的累积结果
     * @since 1.8
     */
    public double reduceValuesToDouble(long parallelismThreshold,
                                       ToDoubleFunction<? super V> transformer,
                                       double basis,
                                       DoubleBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceValuesToDoubleTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有值的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有值的给定转换的累积结果
     * @since 1.8
     */
    public long reduceValuesToLong(long parallelismThreshold,
                                   ToLongFunction<? super V> transformer,
                                   long basis,
                                   LongBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceValuesToLongTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有值的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有值的给定转换的累积结果
     * @since 1.8
     */
    public int reduceValuesToInt(long parallelismThreshold,
                                 ToIntFunction<? super V> transformer,
                                 int basis,
                                 IntBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceValuesToIntTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 对每个条目执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param action 要执行的操作
     * @since 1.8
     */
    public void forEachEntry(long parallelismThreshold,
                             Consumer<? super Map.Entry<K,V>> action) {
        if (action == null) throw new NullPointerException();
        new ForEachEntryTask<K,V>(null, batchFor(parallelismThreshold), 0, 0, table,
                                  action).invoke();
    }

    /**
     * 对每个条目的非空转换执行给定的操作。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不应用该操作）
     * @param action 要执行的操作
     * @param <U> 转换器的返回类型
     * @since 1.8
     */
    public <U> void forEachEntry(long parallelismThreshold,
                                 Function<Map.Entry<K,V>, ? extends U> transformer,
                                 Consumer<? super U> action) {
        if (transformer == null || action == null)
            throw new NullPointerException();
        new ForEachTransformedEntryTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             transformer, action).invoke();
    }

    /**
     * 返回对每个条目应用给定搜索函数得到的非空结果，如果没有则返回null。
     * 一旦成功，将抑制进一步的元素处理，并且忽略搜索函数的任何其他并行调用的结果。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param searchFunction 成功时返回非空结果的函数，否则返回null
     * @param <U> 搜索函数的返回类型
     * @return 对每个条目应用给定搜索函数得到的非空结果，如果没有则返回null
     * @since 1.8
     */
    public <U> U searchEntries(long parallelismThreshold,
                               Function<Map.Entry<K,V>, ? extends U> searchFunction) {
        if (searchFunction == null) throw new NullPointerException();
        return new SearchEntriesTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             searchFunction, new AtomicReference<U>()).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有条目的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param reducer 一个可交换的关联组合函数
     * @return 所有条目的累积结果
     * @since 1.8
     */
    public Map.Entry<K,V> reduceEntries(long parallelismThreshold,
                                        BiFunction<Map.Entry<K,V>, Map.Entry<K,V>, ? extends Map.Entry<K,V>> reducer) {
        if (reducer == null) throw new NullPointerException();
        return new ReduceEntriesTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有条目的给定转换的累积结果，如果没有则返回null。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数，如果没有转换则返回null（在这种情况下不会被组合）
     * @param reducer 一个可交换的关联组合函数
     * @param <U> 转换器的返回类型
     * @return 所有条目的给定转换的累积结果
     * @since 1.8
     */
    public <U> U reduceEntries(long parallelismThreshold,
                               Function<Map.Entry<K,V>, ? extends U> transformer,
                               BiFunction<? super U, ? super U, ? extends U> reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceEntriesTask<K,V,U>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有条目的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有条目的给定转换的累积结果
     * @since 1.8
     */
    public double reduceEntriesToDouble(long parallelismThreshold,
                                        ToDoubleFunction<Map.Entry<K,V>> transformer,
                                        double basis,
                                        DoubleBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceEntriesToDoubleTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有条目的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有条目的给定转换的累积结果
     * @since 1.8
     */
    public long reduceEntriesToLong(long parallelismThreshold,
                                    ToLongFunction<Map.Entry<K,V>> transformer,
                                    long basis,
                                    LongBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceEntriesToLongTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }

    /**
     * 返回使用给定的reducer组合所有条目的给定转换的累积结果，并使用给定的基准作为恒等值。
     *
     * @param parallelismThreshold 需要并行执行此操作的（估计）元素数量
     * @param transformer 返回元素转换结果的函数
     * @param basis 规约的恒等值（初始默认值）
     * @param reducer 一个可交换的关联组合函数
     * @return 所有条目的给定转换的累积结果
     * @since 1.8
     */
    public int reduceEntriesToInt(long parallelismThreshold,
                                  ToIntFunction<Map.Entry<K,V>> transformer,
                                  int basis,
                                  IntBinaryOperator reducer) {
        if (transformer == null || reducer == null)
            throw new NullPointerException();
        return new MapReduceEntriesToIntTask<K,V>
            (null, batchFor(parallelismThreshold), 0, 0, table,
             null, transformer, basis, reducer).invoke();
    }


    /* ----------------Views -------------- */

    /**
     * 视图的基类。
     */
    abstract static class CollectionView<K,V,E>
        implements Collection<E>, java.io.Serializable {
        private static final long serialVersionUID = 7249069246763182397L;
        final ConcurrentHashMap<K,V> map;
        CollectionView(ConcurrentHashMap<K,V> map)  { this.map = map; }

        /**
         * 返回支持此视图的映射。
         *
         * @return 支持此视图的映射
         */
        public ConcurrentHashMap<K,V> getMap() { return map; }

        /**
         * 通过移除支持此视图的映射中的所有映射，从此视图中删除所有元素。
         */
        public final void clear()      { map.clear(); }
        public final int size()        { return map.size(); }
        public final boolean isEmpty() { return map.isEmpty(); }

        // implementations below rely on concrete classes supplying these
        // abstract methods
        /**
         * 返回此集合中元素的迭代器。
         *
         * <p>返回的迭代器是
         * <a href="package-summary.html#Weakly"><i>弱一致性</i></a>.
         *
         * @return 此集合中元素的迭代器
         */
        public abstract Iterator<E> iterator();
        public abstract boolean contains(Object o);
        public abstract boolean remove(Object o);

        private static final String oomeMsg = "Required array size too large";

        public final Object[] toArray() {
            long sz = map.mappingCount();
            if (sz > MAX_ARRAY_SIZE)
                throw new OutOfMemoryError(oomeMsg);
            int n = (int)sz;
            Object[] r = new Object[n];
            int i = 0;
            for (E e : this) {
                if (i == n) {
                    if (n >= MAX_ARRAY_SIZE)
                        throw new OutOfMemoryError(oomeMsg);
                    if (n >= MAX_ARRAY_SIZE - (MAX_ARRAY_SIZE >>> 1) - 1)
                        n = MAX_ARRAY_SIZE;
                    else
                        n += (n >>> 1) + 1;
                    r = Arrays.copyOf(r, n);
                }
                r[i++] = e;
            }
            return (i == n) ? r : Arrays.copyOf(r, i);
        }

        @SuppressWarnings("unchecked")
        public final <T> T[] toArray(T[] a) {
            long sz = map.mappingCount();
            if (sz > MAX_ARRAY_SIZE)
                throw new OutOfMemoryError(oomeMsg);
            int m = (int)sz;
            T[] r = (a.length >= m) ? a :
                (T[])java.lang.reflect.Array
                .newInstance(a.getClass().getComponentType(), m);
            int n = r.length;
            int i = 0;
            for (E e : this) {
                if (i == n) {
                    if (n >= MAX_ARRAY_SIZE)
                        throw new OutOfMemoryError(oomeMsg);
                    if (n >= MAX_ARRAY_SIZE - (MAX_ARRAY_SIZE >>> 1) - 1)
                        n = MAX_ARRAY_SIZE;
                    else
                        n += (n >>> 1) + 1;
                    r = Arrays.copyOf(r, n);
                }
                r[i++] = (T)e;
            }
            if (a == r && i < n) {
                r[i] = null; // null-terminate
                return r;
            }
            return (i == n) ? r : Arrays.copyOf(r, i);
        }

        /**
         * 返回此集合的字符串表示形式。
         * 字符串表示形式由集合元素的字符串表示形式组成，按照它们由迭代器返回的顺序，封闭在方括号（{@code "[]"}）中。
         * 相邻元素由字符 {@code ", "}（逗号和空格）分隔。
         * 元素通过 {@link String#valueOf(Object)} 转换为字符串。
         *
         * @return 此集合的字符串表示形式
         */
        public final String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append('[');
            Iterator<E> it = iterator();
            if (it.hasNext()) {
                for (;;) {
                    Object e = it.next();
                    sb.append(e == this ? "(this Collection)" : e);
                    if (!it.hasNext())
                        break;
                    sb.append(',').append(' ');
                }
            }
            return sb.append(']').toString();
        }

        public final boolean containsAll(Collection<?> c) {
            if (c != this) {
                for (Object e : c) {
                    if (e == null || !contains(e))
                        return false;
                }
            }
            return true;
        }

        public final boolean removeAll(Collection<?> c) {
            if (c == null) throw new NullPointerException();
            boolean modified = false;
            for (Iterator<E> it = iterator(); it.hasNext();) {
                if (c.contains(it.next())) {
                    it.remove();
                    modified = true;
                }
            }
            return modified;
        }

        public final boolean retainAll(Collection<?> c) {
            if (c == null) throw new NullPointerException();
            boolean modified = false;
            for (Iterator<E> it = iterator(); it.hasNext();) {
                if (!c.contains(it.next())) {
                    it.remove();
                    modified = true;
                }
            }
            return modified;
        }

    }

    /**
     * ConcurrentHashMap作为键的{@link Set}视图，其中可以通过映射到一个共同的值来选择性地启用添加操作。
     * 这个类不能直接实例化。
     * 参见
     * {@link #keySet() keySet()}、
     * {@link #keySet(Object) keySet(V)}、
     * {@link #newKeySet() newKeySet()}、
     * {@link #newKeySet(int) newKeySet(int)}。
     *
     * @since 1.8
     */
    public static class KeySetView<K,V> extends CollectionView<K,V,K>
        implements Set<K>, java.io.Serializable {
        private static final long serialVersionUID = 7249069246763182397L;
        private final V value;
        KeySetView(ConcurrentHashMap<K,V> map, V value) {  // non-public
            super(map);
            this.value = value;
        }

        /**
         * 返回添加操作的默认映射值，如果不支持添加操作则返回{@code null}。
         *
         * @return 添加操作的默认映射值，如果不支持则返回{@code null}
         */
        public V getMappedValue() { return value; }

        /**
         * {@inheritDoc}
         * @throws NullPointerException 如果指定的键为null
         */
        public boolean contains(Object o) { return map.containsKey(o); }

        /**
         * 从此映射视图中移除键，通过从后备映射中移除键（及其对应的值）。
         * 如果键不在映射中，此方法不执行任何操作。
         *
         * @param  o 要从后备映射中移除的键
         * @return {@code true} 如果后备映射包含指定的键
         * @throws NullPointerException 如果指定的键为null
         */
        public boolean remove(Object o) { return map.remove(o) != null; }

        /**
         * @return 后备映射键的迭代器
         */
        public Iterator<K> iterator() {
            Node<K,V>[] t;
            ConcurrentHashMap<K,V> m = map;
            int f = (t = m.table) == null ? 0 : t.length;
            return new KeyIterator<K,V>(t, f, 0, f, m);
        }

        /**
         * 通过将键映射到后备映射中定义的默认映射值，将指定的键添加到此集合视图。
         *
         * @param e 要添加的键
         * @return {@code true} 如果此调用导致集合发生变化
         * @throws NullPointerException 如果指定的键为null
         * @throws UnsupportedOperationException 如果没有提供用于添加操作的默认映射值
         */
        public boolean add(K e) {
            V v;
            if ((v = value) == null)
                throw new UnsupportedOperationException();
            return map.putVal(e, v, true) == null;
        }

        /**
         * 将指定集合中的所有元素添加到此集合中，就像对每个元素调用 {@link #add} 一样。
         *
         * @param c 要插入到此集合中的元素
         * @return {@code true} 如果此调用导致集合发生变化
         * @throws NullPointerException 如果集合或其任何元素为 {@code null}
         * @throws UnsupportedOperationException 如果没有提供用于添加操作的默认映射值
         */
        public boolean addAll(Collection<? extends K> c) {
            boolean added = false;
            V v;
            if ((v = value) == null)
                throw new UnsupportedOperationException();
            for (K e : c) {
                if (map.putVal(e, v, true) == null)
                    added = true;
            }
            return added;
        }

        public int hashCode() {
            int h = 0;
            for (K e : this)
                h += e.hashCode();
            return h;
        }

        public boolean equals(Object o) {
            Set<?> c;
            return ((o instanceof Set) &&
                    ((c = (Set<?>)o) == this ||
                     (containsAll(c) && c.containsAll(this))));
        }

        public Spliterator<K> spliterator() {
            Node<K,V>[] t;
            ConcurrentHashMap<K,V> m = map;
            long n = m.sumCount();
            int f = (t = m.table) == null ? 0 : t.length;
            return new KeySpliterator<K,V>(t, f, 0, f, n < 0L ? 0L : n);
        }

        public void forEach(Consumer<? super K> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V>[] t;
            if ((t = map.table) != null) {
                Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
                for (Node<K,V> p; (p = it.advance()) != null; )
                    action.accept(p.key);
            }
        }
    }

    /**
     * ConcurrentHashMap作为值的{@link Collection}视图，其中添加操作被禁用。这个类不能直接实例化。
     * 参见{@link #values()}。
     */
    static final class ValuesView<K,V> extends CollectionView<K,V,V>
        implements Collection<V>, java.io.Serializable {
        private static final long serialVersionUID = 2249069246763182397L;
        ValuesView(ConcurrentHashMap<K,V> map) { super(map); }
        public final boolean contains(Object o) {
            return map.containsValue(o);
        }

        public final boolean remove(Object o) {
            if (o != null) {
                for (Iterator<V> it = iterator(); it.hasNext();) {
                    if (o.equals(it.next())) {
                        it.remove();
                        return true;
                    }
                }
            }
            return false;
        }

        public final Iterator<V> iterator() {
            ConcurrentHashMap<K,V> m = map;
            Node<K,V>[] t;
            int f = (t = m.table) == null ? 0 : t.length;
            return new ValueIterator<K,V>(t, f, 0, f, m);
        }

        public final boolean add(V e) {
            throw new UnsupportedOperationException();
        }
        public final boolean addAll(Collection<? extends V> c) {
            throw new UnsupportedOperationException();
        }

        public Spliterator<V> spliterator() {
            Node<K,V>[] t;
            ConcurrentHashMap<K,V> m = map;
            long n = m.sumCount();
            int f = (t = m.table) == null ? 0 : t.length;
            return new ValueSpliterator<K,V>(t, f, 0, f, n < 0L ? 0L : n);
        }

        public void forEach(Consumer<? super V> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V>[] t;
            if ((t = map.table) != null) {
                Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
                for (Node<K,V> p; (p = it.advance()) != null; )
                    action.accept(p.val);
            }
        }
    }

    /**
     * ConcurrentHashMap作为(键, 值)条目的{@link Set}视图。
     * 这个类不能直接实例化。参见{@link #entrySet()}。
     */
    static final class EntrySetView<K,V> extends CollectionView<K,V,Map.Entry<K,V>>
        implements Set<Map.Entry<K,V>>, java.io.Serializable {
        private static final long serialVersionUID = 2249069246763182397L;
        EntrySetView(ConcurrentHashMap<K,V> map) { super(map); }

        public boolean contains(Object o) {
            Object k, v, r; Map.Entry<?,?> e;
            return ((o instanceof Map.Entry) &&
                    (k = (e = (Map.Entry<?,?>)o).getKey()) != null &&
                    (r = map.get(k)) != null &&
                    (v = e.getValue()) != null &&
                    (v == r || v.equals(r)));
        }

        public boolean remove(Object o) {
            Object k, v; Map.Entry<?,?> e;
            return ((o instanceof Map.Entry) &&
                    (k = (e = (Map.Entry<?,?>)o).getKey()) != null &&
                    (v = e.getValue()) != null &&
                    map.remove(k, v));
        }

        /**
         * @return 支持此视图的映射条目的迭代器
         */
        public Iterator<Map.Entry<K,V>> iterator() {
            ConcurrentHashMap<K,V> m = map;
            Node<K,V>[] t;
            int f = (t = m.table) == null ? 0 : t.length;
            return new EntryIterator<K,V>(t, f, 0, f, m);
        }

        public boolean add(Entry<K,V> e) {
            return map.putVal(e.getKey(), e.getValue(), false) == null;
        }

        public boolean addAll(Collection<? extends Entry<K,V>> c) {
            boolean added = false;
            for (Entry<K,V> e : c) {
                if (add(e))
                    added = true;
            }
            return added;
        }

        public final int hashCode() {
            int h = 0;
            Node<K,V>[] t;
            if ((t = map.table) != null) {
                Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
                for (Node<K,V> p; (p = it.advance()) != null; ) {
                    h += p.hashCode();
                }
            }
            return h;
        }

        public final boolean equals(Object o) {
            Set<?> c;
            return ((o instanceof Set) &&
                    ((c = (Set<?>)o) == this ||
                     (containsAll(c) && c.containsAll(this))));
        }

        public Spliterator<Map.Entry<K,V>> spliterator() {
            Node<K,V>[] t;
            ConcurrentHashMap<K,V> m = map;
            long n = m.sumCount();
            int f = (t = m.table) == null ? 0 : t.length;
            return new EntrySpliterator<K,V>(t, f, 0, f, n < 0L ? 0L : n, m);
        }

        public void forEach(Consumer<? super Map.Entry<K,V>> action) {
            if (action == null) throw new NullPointerException();
            Node<K,V>[] t;
            if ((t = map.table) != null) {
                Traverser<K,V> it = new Traverser<K,V>(t, t.length, 0, t.length);
                for (Node<K,V> p; (p = it.advance()) != null; )
                    action.accept(new MapEntry<K,V>(p.key, p.val, map));
            }
        }

    }

    // -------------------------------------------------------

    /**
     * 批量任务的基类。
     * 重复了Traverser类中的一些字段和代码，因为我们需要继承CountedCompleter。
     */
    @SuppressWarnings("serial")
    abstract static class BulkTask<K,V,R> extends CountedCompleter<R> {
        Node<K,V>[] tab;        // same as Traverser
        Node<K,V> next;
        TableStack<K,V> stack, spare;
        int index;
        int baseIndex;
        int baseLimit;
        final int baseSize;
        int batch;              // split control

        BulkTask(BulkTask<K,V,?> par, int b, int i, int f, Node<K,V>[] t) {
            super(par);
            this.batch = b;
            this.index = this.baseIndex = i;
            if ((this.tab = t) == null)
                this.baseSize = this.baseLimit = 0;
            else if (par == null)
                this.baseSize = this.baseLimit = t.length;
            else {
                this.baseLimit = f;
                this.baseSize = par.baseSize;
            }
        }

        /**
         * 与Traverser版本相同
         */
        final Node<K,V> advance() {
            Node<K,V> e;
            if ((e = next) != null)
                e = e.next;
            for (;;) {
                Node<K,V>[] t; int i, n;
                if (e != null)
                    return next = e;
                if (baseIndex >= baseLimit || (t = tab) == null ||
                    (n = t.length) <= (i = index) || i < 0)
                    return next = null;
                if ((e = tabAt(t, i)) != null && e.hash < 0) {
                    if (e instanceof ForwardingNode) {
                        tab = ((ForwardingNode<K,V>)e).nextTable;
                        e = null;
                        pushState(t, i, n);
                        continue;
                    }
                    else if (e instanceof TreeBin)
                        e = ((TreeBin<K,V>)e).first;
                    else
                        e = null;
                }
                if (stack != null)
                    recoverState(n);
                else if ((index = i + baseSize) >= n)
                    index = ++baseIndex;
            }
        }

        private void pushState(Node<K,V>[] t, int i, int n) {
            TableStack<K,V> s = spare;
            if (s != null)
                spare = s.next;
            else
                s = new TableStack<K,V>();
            s.tab = t;
            s.length = n;
            s.index = i;
            s.next = stack;
            stack = s;
        }

        private void recoverState(int n) {
            TableStack<K,V> s; int len;
            while ((s = stack) != null && (index += (len = s.length)) >= n) {
                n = len;
                index = s.index;
                tab = s.tab;
                s.tab = null;
                TableStack<K,V> next = s.next;
                s.next = spare; // save for reuse
                stack = next;
                spare = s;
            }
            if (s == null && (index += baseSize) >= n)
                index = ++baseIndex;
        }
    }

    /**
     * 任务类。
     * 用常规但丑陋的格式/风格编码，以简化检查每个变体与其他变体的正确差异方式。
     * 空值筛选存在是因为编译器无法确定我们已经对任务参数进行了空值检查，
     * 所以我们强制使用最简单的提升绕过来帮助避免复杂的陷阱。
     */
    @SuppressWarnings("serial")
    static final class ForEachKeyTask<K,V>
        extends BulkTask<K,V,Void> {
        final Consumer<? super K> action;
        ForEachKeyTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Consumer<? super K> action) {
            super(p, b, i, f, t);
            this.action = action;
        }
        public final void compute() {
            final Consumer<? super K> action;
            if ((action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachKeyTask<K,V>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null;)
                    action.accept(p.key);
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachValueTask<K,V>
        extends BulkTask<K,V,Void> {
        final Consumer<? super V> action;
        ForEachValueTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Consumer<? super V> action) {
            super(p, b, i, f, t);
            this.action = action;
        }
        public final void compute() {
            final Consumer<? super V> action;
            if ((action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachValueTask<K,V>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null;)
                    action.accept(p.val);
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachEntryTask<K,V>
        extends BulkTask<K,V,Void> {
        final Consumer<? super Entry<K,V>> action;
        ForEachEntryTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Consumer<? super Entry<K,V>> action) {
            super(p, b, i, f, t);
            this.action = action;
        }
        public final void compute() {
            final Consumer<? super Entry<K,V>> action;
            if ((action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachEntryTask<K,V>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    action.accept(p);
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachMappingTask<K,V>
        extends BulkTask<K,V,Void> {
        final BiConsumer<? super K, ? super V> action;
        ForEachMappingTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             BiConsumer<? super K,? super V> action) {
            super(p, b, i, f, t);
            this.action = action;
        }
        public final void compute() {
            final BiConsumer<? super K, ? super V> action;
            if ((action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachMappingTask<K,V>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    action.accept(p.key, p.val);
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachTransformedKeyTask<K,V,U>
        extends BulkTask<K,V,Void> {
        final Function<? super K, ? extends U> transformer;
        final Consumer<? super U> action;
        ForEachTransformedKeyTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<? super K, ? extends U> transformer, Consumer<? super U> action) {
            super(p, b, i, f, t);
            this.transformer = transformer; this.action = action;
        }
        public final void compute() {
            final Function<? super K, ? extends U> transformer;
            final Consumer<? super U> action;
            if ((transformer = this.transformer) != null &&
                (action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachTransformedKeyTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         transformer, action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.key)) != null)
                        action.accept(u);
                }
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachTransformedValueTask<K,V,U>
        extends BulkTask<K,V,Void> {
        final Function<? super V, ? extends U> transformer;
        final Consumer<? super U> action;
        ForEachTransformedValueTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<? super V, ? extends U> transformer, Consumer<? super U> action) {
            super(p, b, i, f, t);
            this.transformer = transformer; this.action = action;
        }
        public final void compute() {
            final Function<? super V, ? extends U> transformer;
            final Consumer<? super U> action;
            if ((transformer = this.transformer) != null &&
                (action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachTransformedValueTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         transformer, action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.val)) != null)
                        action.accept(u);
                }
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachTransformedEntryTask<K,V,U>
        extends BulkTask<K,V,Void> {
        final Function<Map.Entry<K,V>, ? extends U> transformer;
        final Consumer<? super U> action;
        ForEachTransformedEntryTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<Map.Entry<K,V>, ? extends U> transformer, Consumer<? super U> action) {
            super(p, b, i, f, t);
            this.transformer = transformer; this.action = action;
        }
        public final void compute() {
            final Function<Map.Entry<K,V>, ? extends U> transformer;
            final Consumer<? super U> action;
            if ((transformer = this.transformer) != null &&
                (action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachTransformedEntryTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         transformer, action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p)) != null)
                        action.accept(u);
                }
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ForEachTransformedMappingTask<K,V,U>
        extends BulkTask<K,V,Void> {
        final BiFunction<? super K, ? super V, ? extends U> transformer;
        final Consumer<? super U> action;
        ForEachTransformedMappingTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             BiFunction<? super K, ? super V, ? extends U> transformer,
             Consumer<? super U> action) {
            super(p, b, i, f, t);
            this.transformer = transformer; this.action = action;
        }
        public final void compute() {
            final BiFunction<? super K, ? super V, ? extends U> transformer;
            final Consumer<? super U> action;
            if ((transformer = this.transformer) != null &&
                (action = this.action) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    new ForEachTransformedMappingTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         transformer, action).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.key, p.val)) != null)
                        action.accept(u);
                }
                propagateCompletion();
            }
        }
    }

    @SuppressWarnings("serial")
    static final class SearchKeysTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<? super K, ? extends U> searchFunction;
        final AtomicReference<U> result;
        SearchKeysTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<? super K, ? extends U> searchFunction,
             AtomicReference<U> result) {
            super(p, b, i, f, t);
            this.searchFunction = searchFunction; this.result = result;
        }
        public final U getRawResult() { return result.get(); }
        public final void compute() {
            final Function<? super K, ? extends U> searchFunction;
            final AtomicReference<U> result;
            if ((searchFunction = this.searchFunction) != null &&
                (result = this.result) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    if (result.get() != null)
                        return;
                    addToPendingCount(1);
                    new SearchKeysTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         searchFunction, result).fork();
                }
                while (result.get() == null) {
                    U u;
                    Node<K,V> p;
                    if ((p = advance()) == null) {
                        propagateCompletion();
                        break;
                    }
                    if ((u = searchFunction.apply(p.key)) != null) {
                        if (result.compareAndSet(null, u))
                            quietlyCompleteRoot();
                        break;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class SearchValuesTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<? super V, ? extends U> searchFunction;
        final AtomicReference<U> result;
        SearchValuesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<? super V, ? extends U> searchFunction,
             AtomicReference<U> result) {
            super(p, b, i, f, t);
            this.searchFunction = searchFunction; this.result = result;
        }
        public final U getRawResult() { return result.get(); }
        public final void compute() {
            final Function<? super V, ? extends U> searchFunction;
            final AtomicReference<U> result;
            if ((searchFunction = this.searchFunction) != null &&
                (result = this.result) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    if (result.get() != null)
                        return;
                    addToPendingCount(1);
                    new SearchValuesTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         searchFunction, result).fork();
                }
                while (result.get() == null) {
                    U u;
                    Node<K,V> p;
                    if ((p = advance()) == null) {
                        propagateCompletion();
                        break;
                    }
                    if ((u = searchFunction.apply(p.val)) != null) {
                        if (result.compareAndSet(null, u))
                            quietlyCompleteRoot();
                        break;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class SearchEntriesTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<Entry<K,V>, ? extends U> searchFunction;
        final AtomicReference<U> result;
        SearchEntriesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             Function<Entry<K,V>, ? extends U> searchFunction,
             AtomicReference<U> result) {
            super(p, b, i, f, t);
            this.searchFunction = searchFunction; this.result = result;
        }
        public final U getRawResult() { return result.get(); }
        public final void compute() {
            final Function<Entry<K,V>, ? extends U> searchFunction;
            final AtomicReference<U> result;
            if ((searchFunction = this.searchFunction) != null &&
                (result = this.result) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    if (result.get() != null)
                        return;
                    addToPendingCount(1);
                    new SearchEntriesTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         searchFunction, result).fork();
                }
                while (result.get() == null) {
                    U u;
                    Node<K,V> p;
                    if ((p = advance()) == null) {
                        propagateCompletion();
                        break;
                    }
                    if ((u = searchFunction.apply(p)) != null) {
                        if (result.compareAndSet(null, u))
                            quietlyCompleteRoot();
                        return;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class SearchMappingsTask<K,V,U>
        extends BulkTask<K,V,U> {
        final BiFunction<? super K, ? super V, ? extends U> searchFunction;
        final AtomicReference<U> result;
        SearchMappingsTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             BiFunction<? super K, ? super V, ? extends U> searchFunction,
             AtomicReference<U> result) {
            super(p, b, i, f, t);
            this.searchFunction = searchFunction; this.result = result;
        }
        public final U getRawResult() { return result.get(); }
        public final void compute() {
            final BiFunction<? super K, ? super V, ? extends U> searchFunction;
            final AtomicReference<U> result;
            if ((searchFunction = this.searchFunction) != null &&
                (result = this.result) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    if (result.get() != null)
                        return;
                    addToPendingCount(1);
                    new SearchMappingsTask<K,V,U>
                        (this, batch >>>= 1, baseLimit = h, f, tab,
                         searchFunction, result).fork();
                }
                while (result.get() == null) {
                    U u;
                    Node<K,V> p;
                    if ((p = advance()) == null) {
                        propagateCompletion();
                        break;
                    }
                    if ((u = searchFunction.apply(p.key, p.val)) != null) {
                        if (result.compareAndSet(null, u))
                            quietlyCompleteRoot();
                        break;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ReduceKeysTask<K,V>
        extends BulkTask<K,V,K> {
        final BiFunction<? super K, ? super K, ? extends K> reducer;
        K result;
        ReduceKeysTask<K,V> rights, nextRight;
        ReduceKeysTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             ReduceKeysTask<K,V> nextRight,
             BiFunction<? super K, ? super K, ? extends K> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.reducer = reducer;
        }
        public final K getRawResult() { return result; }
        public final void compute() {
            final BiFunction<? super K, ? super K, ? extends K> reducer;
            if ((reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new ReduceKeysTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, reducer)).fork();
                }
                K r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    K u = p.key;
                    r = (r == null) ? u : u == null ? r : reducer.apply(r, u);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    ReduceKeysTask<K,V>
                        t = (ReduceKeysTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        K tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ReduceValuesTask<K,V>
        extends BulkTask<K,V,V> {
        final BiFunction<? super V, ? super V, ? extends V> reducer;
        V result;
        ReduceValuesTask<K,V> rights, nextRight;
        ReduceValuesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             ReduceValuesTask<K,V> nextRight,
             BiFunction<? super V, ? super V, ? extends V> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.reducer = reducer;
        }
        public final V getRawResult() { return result; }
        public final void compute() {
            final BiFunction<? super V, ? super V, ? extends V> reducer;
            if ((reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new ReduceValuesTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, reducer)).fork();
                }
                V r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    V v = p.val;
                    r = (r == null) ? v : reducer.apply(r, v);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    ReduceValuesTask<K,V>
                        t = (ReduceValuesTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        V tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class ReduceEntriesTask<K,V>
        extends BulkTask<K,V,Map.Entry<K,V>> {
        final BiFunction<Map.Entry<K,V>, Map.Entry<K,V>, ? extends Map.Entry<K,V>> reducer;
        Map.Entry<K,V> result;
        ReduceEntriesTask<K,V> rights, nextRight;
        ReduceEntriesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             ReduceEntriesTask<K,V> nextRight,
             BiFunction<Entry<K,V>, Map.Entry<K,V>, ? extends Map.Entry<K,V>> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.reducer = reducer;
        }
        public final Map.Entry<K,V> getRawResult() { return result; }
        public final void compute() {
            final BiFunction<Map.Entry<K,V>, Map.Entry<K,V>, ? extends Map.Entry<K,V>> reducer;
            if ((reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new ReduceEntriesTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, reducer)).fork();
                }
                Map.Entry<K,V> r = null;
                for (Node<K,V> p; (p = advance()) != null; )
                    r = (r == null) ? p : reducer.apply(r, p);
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    ReduceEntriesTask<K,V>
                        t = (ReduceEntriesTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        Map.Entry<K,V> tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceKeysTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<? super K, ? extends U> transformer;
        final BiFunction<? super U, ? super U, ? extends U> reducer;
        U result;
        MapReduceKeysTask<K,V,U> rights, nextRight;
        MapReduceKeysTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceKeysTask<K,V,U> nextRight,
             Function<? super K, ? extends U> transformer,
             BiFunction<? super U, ? super U, ? extends U> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.reducer = reducer;
        }
        public final U getRawResult() { return result; }
        public final void compute() {
            final Function<? super K, ? extends U> transformer;
            final BiFunction<? super U, ? super U, ? extends U> reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceKeysTask<K,V,U>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, reducer)).fork();
                }
                U r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.key)) != null)
                        r = (r == null) ? u : reducer.apply(r, u);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceKeysTask<K,V,U>
                        t = (MapReduceKeysTask<K,V,U>)c,
                        s = t.rights;
                    while (s != null) {
                        U tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceValuesTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<? super V, ? extends U> transformer;
        final BiFunction<? super U, ? super U, ? extends U> reducer;
        U result;
        MapReduceValuesTask<K,V,U> rights, nextRight;
        MapReduceValuesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceValuesTask<K,V,U> nextRight,
             Function<? super V, ? extends U> transformer,
             BiFunction<? super U, ? super U, ? extends U> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.reducer = reducer;
        }
        public final U getRawResult() { return result; }
        public final void compute() {
            final Function<? super V, ? extends U> transformer;
            final BiFunction<? super U, ? super U, ? extends U> reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceValuesTask<K,V,U>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, reducer)).fork();
                }
                U r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.val)) != null)
                        r = (r == null) ? u : reducer.apply(r, u);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceValuesTask<K,V,U>
                        t = (MapReduceValuesTask<K,V,U>)c,
                        s = t.rights;
                    while (s != null) {
                        U tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceEntriesTask<K,V,U>
        extends BulkTask<K,V,U> {
        final Function<Map.Entry<K,V>, ? extends U> transformer;
        final BiFunction<? super U, ? super U, ? extends U> reducer;
        U result;
        MapReduceEntriesTask<K,V,U> rights, nextRight;
        MapReduceEntriesTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceEntriesTask<K,V,U> nextRight,
             Function<Map.Entry<K,V>, ? extends U> transformer,
             BiFunction<? super U, ? super U, ? extends U> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.reducer = reducer;
        }
        public final U getRawResult() { return result; }
        public final void compute() {
            final Function<Map.Entry<K,V>, ? extends U> transformer;
            final BiFunction<? super U, ? super U, ? extends U> reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceEntriesTask<K,V,U>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, reducer)).fork();
                }
                U r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p)) != null)
                        r = (r == null) ? u : reducer.apply(r, u);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceEntriesTask<K,V,U>
                        t = (MapReduceEntriesTask<K,V,U>)c,
                        s = t.rights;
                    while (s != null) {
                        U tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceMappingsTask<K,V,U>
        extends BulkTask<K,V,U> {
        final BiFunction<? super K, ? super V, ? extends U> transformer;
        final BiFunction<? super U, ? super U, ? extends U> reducer;
        U result;
        MapReduceMappingsTask<K,V,U> rights, nextRight;
        MapReduceMappingsTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceMappingsTask<K,V,U> nextRight,
             BiFunction<? super K, ? super V, ? extends U> transformer,
             BiFunction<? super U, ? super U, ? extends U> reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.reducer = reducer;
        }
        public final U getRawResult() { return result; }
        public final void compute() {
            final BiFunction<? super K, ? super V, ? extends U> transformer;
            final BiFunction<? super U, ? super U, ? extends U> reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceMappingsTask<K,V,U>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, reducer)).fork();
                }
                U r = null;
                for (Node<K,V> p; (p = advance()) != null; ) {
                    U u;
                    if ((u = transformer.apply(p.key, p.val)) != null)
                        r = (r == null) ? u : reducer.apply(r, u);
                }
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceMappingsTask<K,V,U>
                        t = (MapReduceMappingsTask<K,V,U>)c,
                        s = t.rights;
                    while (s != null) {
                        U tr, sr;
                        if ((sr = s.result) != null)
                            t.result = (((tr = t.result) == null) ? sr :
                                        reducer.apply(tr, sr));
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceKeysToDoubleTask<K,V>
        extends BulkTask<K,V,Double> {
        final ToDoubleFunction<? super K> transformer;
        final DoubleBinaryOperator reducer;
        final double basis;
        double result;
        MapReduceKeysToDoubleTask<K,V> rights, nextRight;
        MapReduceKeysToDoubleTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceKeysToDoubleTask<K,V> nextRight,
             ToDoubleFunction<? super K> transformer,
             double basis,
             DoubleBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Double getRawResult() { return result; }
        public final void compute() {
            final ToDoubleFunction<? super K> transformer;
            final DoubleBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                double r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceKeysToDoubleTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsDouble(r, transformer.applyAsDouble(p.key));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceKeysToDoubleTask<K,V>
                        t = (MapReduceKeysToDoubleTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsDouble(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceValuesToDoubleTask<K,V>
        extends BulkTask<K,V,Double> {
        final ToDoubleFunction<? super V> transformer;
        final DoubleBinaryOperator reducer;
        final double basis;
        double result;
        MapReduceValuesToDoubleTask<K,V> rights, nextRight;
        MapReduceValuesToDoubleTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceValuesToDoubleTask<K,V> nextRight,
             ToDoubleFunction<? super V> transformer,
             double basis,
             DoubleBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Double getRawResult() { return result; }
        public final void compute() {
            final ToDoubleFunction<? super V> transformer;
            final DoubleBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                double r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceValuesToDoubleTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsDouble(r, transformer.applyAsDouble(p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceValuesToDoubleTask<K,V>
                        t = (MapReduceValuesToDoubleTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsDouble(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceEntriesToDoubleTask<K,V>
        extends BulkTask<K,V,Double> {
        final ToDoubleFunction<Map.Entry<K,V>> transformer;
        final DoubleBinaryOperator reducer;
        final double basis;
        double result;
        MapReduceEntriesToDoubleTask<K,V> rights, nextRight;
        MapReduceEntriesToDoubleTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceEntriesToDoubleTask<K,V> nextRight,
             ToDoubleFunction<Map.Entry<K,V>> transformer,
             double basis,
             DoubleBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Double getRawResult() { return result; }
        public final void compute() {
            final ToDoubleFunction<Map.Entry<K,V>> transformer;
            final DoubleBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                double r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceEntriesToDoubleTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsDouble(r, transformer.applyAsDouble(p));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceEntriesToDoubleTask<K,V>
                        t = (MapReduceEntriesToDoubleTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsDouble(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceMappingsToDoubleTask<K,V>
        extends BulkTask<K,V,Double> {
        final ToDoubleBiFunction<? super K, ? super V> transformer;
        final DoubleBinaryOperator reducer;
        final double basis;
        double result;
        MapReduceMappingsToDoubleTask<K,V> rights, nextRight;
        MapReduceMappingsToDoubleTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceMappingsToDoubleTask<K,V> nextRight,
             ToDoubleBiFunction<? super K, ? super V> transformer,
             double basis,
             DoubleBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Double getRawResult() { return result; }
        public final void compute() {
            final ToDoubleBiFunction<? super K, ? super V> transformer;
            final DoubleBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                double r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceMappingsToDoubleTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsDouble(r, transformer.applyAsDouble(p.key, p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceMappingsToDoubleTask<K,V>
                        t = (MapReduceMappingsToDoubleTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsDouble(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceKeysToLongTask<K,V>
        extends BulkTask<K,V,Long> {
        final ToLongFunction<? super K> transformer;
        final LongBinaryOperator reducer;
        final long basis;
        long result;
        MapReduceKeysToLongTask<K,V> rights, nextRight;
        MapReduceKeysToLongTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceKeysToLongTask<K,V> nextRight,
             ToLongFunction<? super K> transformer,
             long basis,
             LongBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Long getRawResult() { return result; }
        public final void compute() {
            final ToLongFunction<? super K> transformer;
            final LongBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                long r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceKeysToLongTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsLong(r, transformer.applyAsLong(p.key));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceKeysToLongTask<K,V>
                        t = (MapReduceKeysToLongTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsLong(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceValuesToLongTask<K,V>
        extends BulkTask<K,V,Long> {
        final ToLongFunction<? super V> transformer;
        final LongBinaryOperator reducer;
        final long basis;
        long result;
        MapReduceValuesToLongTask<K,V> rights, nextRight;
        MapReduceValuesToLongTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceValuesToLongTask<K,V> nextRight,
             ToLongFunction<? super V> transformer,
             long basis,
             LongBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Long getRawResult() { return result; }
        public final void compute() {
            final ToLongFunction<? super V> transformer;
            final LongBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                long r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceValuesToLongTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsLong(r, transformer.applyAsLong(p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceValuesToLongTask<K,V>
                        t = (MapReduceValuesToLongTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsLong(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceEntriesToLongTask<K,V>
        extends BulkTask<K,V,Long> {
        final ToLongFunction<Map.Entry<K,V>> transformer;
        final LongBinaryOperator reducer;
        final long basis;
        long result;
        MapReduceEntriesToLongTask<K,V> rights, nextRight;
        MapReduceEntriesToLongTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceEntriesToLongTask<K,V> nextRight,
             ToLongFunction<Map.Entry<K,V>> transformer,
             long basis,
             LongBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Long getRawResult() { return result; }
        public final void compute() {
            final ToLongFunction<Map.Entry<K,V>> transformer;
            final LongBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                long r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceEntriesToLongTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsLong(r, transformer.applyAsLong(p));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceEntriesToLongTask<K,V>
                        t = (MapReduceEntriesToLongTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsLong(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceMappingsToLongTask<K,V>
        extends BulkTask<K,V,Long> {
        final ToLongBiFunction<? super K, ? super V> transformer;
        final LongBinaryOperator reducer;
        final long basis;
        long result;
        MapReduceMappingsToLongTask<K,V> rights, nextRight;
        MapReduceMappingsToLongTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceMappingsToLongTask<K,V> nextRight,
             ToLongBiFunction<? super K, ? super V> transformer,
             long basis,
             LongBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Long getRawResult() { return result; }
        public final void compute() {
            final ToLongBiFunction<? super K, ? super V> transformer;
            final LongBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                long r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceMappingsToLongTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsLong(r, transformer.applyAsLong(p.key, p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceMappingsToLongTask<K,V>
                        t = (MapReduceMappingsToLongTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsLong(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceKeysToIntTask<K,V>
        extends BulkTask<K,V,Integer> {
        final ToIntFunction<? super K> transformer;
        final IntBinaryOperator reducer;
        final int basis;
        int result;
        MapReduceKeysToIntTask<K,V> rights, nextRight;
        MapReduceKeysToIntTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceKeysToIntTask<K,V> nextRight,
             ToIntFunction<? super K> transformer,
             int basis,
             IntBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Integer getRawResult() { return result; }
        public final void compute() {
            final ToIntFunction<? super K> transformer;
            final IntBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                int r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceKeysToIntTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsInt(r, transformer.applyAsInt(p.key));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceKeysToIntTask<K,V>
                        t = (MapReduceKeysToIntTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsInt(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceValuesToIntTask<K,V>
        extends BulkTask<K,V,Integer> {
        final ToIntFunction<? super V> transformer;
        final IntBinaryOperator reducer;
        final int basis;
        int result;
        MapReduceValuesToIntTask<K,V> rights, nextRight;
        MapReduceValuesToIntTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceValuesToIntTask<K,V> nextRight,
             ToIntFunction<? super V> transformer,
             int basis,
             IntBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Integer getRawResult() { return result; }
        public final void compute() {
            final ToIntFunction<? super V> transformer;
            final IntBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                int r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceValuesToIntTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsInt(r, transformer.applyAsInt(p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceValuesToIntTask<K,V>
                        t = (MapReduceValuesToIntTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsInt(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceEntriesToIntTask<K,V>
        extends BulkTask<K,V,Integer> {
        final ToIntFunction<Map.Entry<K,V>> transformer;
        final IntBinaryOperator reducer;
        final int basis;
        int result;
        MapReduceEntriesToIntTask<K,V> rights, nextRight;
        MapReduceEntriesToIntTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceEntriesToIntTask<K,V> nextRight,
             ToIntFunction<Map.Entry<K,V>> transformer,
             int basis,
             IntBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Integer getRawResult() { return result; }
        public final void compute() {
            final ToIntFunction<Map.Entry<K,V>> transformer;
            final IntBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                int r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceEntriesToIntTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsInt(r, transformer.applyAsInt(p));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceEntriesToIntTask<K,V>
                        t = (MapReduceEntriesToIntTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsInt(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    @SuppressWarnings("serial")
    static final class MapReduceMappingsToIntTask<K,V>
        extends BulkTask<K,V,Integer> {
        final ToIntBiFunction<? super K, ? super V> transformer;
        final IntBinaryOperator reducer;
        final int basis;
        int result;
        MapReduceMappingsToIntTask<K,V> rights, nextRight;
        MapReduceMappingsToIntTask
            (BulkTask<K,V,?> p, int b, int i, int f, Node<K,V>[] t,
             MapReduceMappingsToIntTask<K,V> nextRight,
             ToIntBiFunction<? super K, ? super V> transformer,
             int basis,
             IntBinaryOperator reducer) {
            super(p, b, i, f, t); this.nextRight = nextRight;
            this.transformer = transformer;
            this.basis = basis; this.reducer = reducer;
        }
        public final Integer getRawResult() { return result; }
        public final void compute() {
            final ToIntBiFunction<? super K, ? super V> transformer;
            final IntBinaryOperator reducer;
            if ((transformer = this.transformer) != null &&
                (reducer = this.reducer) != null) {
                int r = this.basis;
                for (int i = baseIndex, f, h; batch > 0 &&
                         (h = ((f = baseLimit) + i) >>> 1) > i;) {
                    addToPendingCount(1);
                    (rights = new MapReduceMappingsToIntTask<K,V>
                     (this, batch >>>= 1, baseLimit = h, f, tab,
                      rights, transformer, r, reducer)).fork();
                }
                for (Node<K,V> p; (p = advance()) != null; )
                    r = reducer.applyAsInt(r, transformer.applyAsInt(p.key, p.val));
                result = r;
                CountedCompleter<?> c;
                for (c = firstComplete(); c != null; c = c.nextComplete()) {
                    @SuppressWarnings("unchecked")
                    MapReduceMappingsToIntTask<K,V>
                        t = (MapReduceMappingsToIntTask<K,V>)c,
                        s = t.rights;
                    while (s != null) {
                        t.result = reducer.applyAsInt(t.result, s.result);
                        s = t.rights = s.nextRight;
                    }
                }
            }
        }
    }

    // Unsafe mechanics
    private static final sun.misc.Unsafe U;
    private static final long SIZECTL;
    private static final long TRANSFERINDEX;
    private static final long BASECOUNT;
    private static final long CELLSBUSY;
    private static final long CELLVALUE;
    private static final long ABASE;
    private static final int ASHIFT;

    static {
        try {
            U = sun.misc.Unsafe.getUnsafe();
            Class<?> k = ConcurrentHashMap.class;
            SIZECTL = U.objectFieldOffset
                (k.getDeclaredField("sizeCtl"));
            TRANSFERINDEX = U.objectFieldOffset
                (k.getDeclaredField("transferIndex"));
            BASECOUNT = U.objectFieldOffset
                (k.getDeclaredField("baseCount"));
            CELLSBUSY = U.objectFieldOffset
                (k.getDeclaredField("cellsBusy"));
            Class<?> ck = CounterCell.class;
            CELLVALUE = U.objectFieldOffset
                (ck.getDeclaredField("value"));
            Class<?> ak = Node[].class;
            ABASE = U.arrayBaseOffset(ak);
            int scale = U.arrayIndexScale(ak);
            if ((scale & (scale - 1)) != 0)
                throw new Error("data type scale not a power of two");
            ASHIFT = 31 - Integer.numberOfLeadingZeros(scale);
        } catch (Exception e) {
            throw new Error(e);
        }
    }
}
