/*
 * Copyright (c) 2013, Oracle and/or its affiliates. All rights reserved.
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
package java.util;

import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

/**
 * 一个用于遍历和划分源元素的对象。
 * Spliterator 覆盖的元素源可以是数组、{@link Collection}、IO 通道或生成器函数等。
 *
 * <p>Spliterator 可以单独遍历元素（{@link #tryAdvance tryAdvance()}）
 * 或以批量方式按顺序遍历（{@link #forEachRemaining forEachRemaining()}）。
 *
 * <p>Spliterator 还可以将其部分元素划分为另一个 Spliterator（使用{@link #trySplit}），用于可能的并行操作。
 * 使用无法分割或以高度不平衡或低效方式分割的 Spliterator 的操作不太可能从并行处理中获益。
 * 遍历和分割会耗尽元素；每个 Spliterator 仅用于单次批量计算。
 *
 * <p>Spliterator 还会从
 * {@link #ORDERED}、{@link #DISTINCT}、{@link #SORTED}、
 * {@link #SIZED}、{@link #NONNULL}、{@link #IMMUTABLE}、{@link #CONCURRENT}和 {@link #SUBSIZED}
 * 中报告其结构、源和元素的一组 {@link #characteristics()}。
 * 这些特性可被 Spliterator 客户端用于控制、专门化或简化计算。
 * 例如，{@link Collection} 的 Spliterator 会报告 {@code SIZED}，{@link Set} 的 Spliterator 会报告 {@code DISTINCT}，
 * 而 {@link SortedSet} 的 Spliterator 还会报告 {@code SORTED}。
 * 特性以简单的联合位集形式报告。
 *
 * 某些特性还会约束方法行为；
 * 例如，如果具有 {@code ORDERED} 特性，则遍历方法必须符合其文档中指定的顺序。
 * 将来可能会定义新的特性，因此实现者不应为未列出的值赋予含义。
 *
 * <p><a name="binding">不报告 {@code IMMUTABLE} 或 {@code CONCURRENT} 的 Spliterator 应当具有明确的文档策略，涉及：
 * spliterator 何时<em>绑定</em>到元素源；以及绑定后如何检测元素源的结构干扰。</a>
 * <em>延迟绑定</em> Spliterator 在首次遍历、首次分割或首次查询估计大小时才绑定到元素源，而不是在创建 Spliterator 时绑定。
 * 非<em>延迟绑定</em>的 Spliterator 在构造时或首次调用任何方法时就会绑定到元素源。
 * 在绑定前对源所做的修改会在遍历 Spliterator 时反映出来。
 * 绑定后，Spliterator 应尽最大努力在检测到结构干扰时抛出 {@link ConcurrentModificationException}。
 * 这样做的 Spliterator 称为<em>快速失败</em>。
 * Spliterator 的批量遍历方法（{@link #forEachRemaining forEachRemaining()}）可以优化遍历，
 * 并在遍历所有元素后检查结构干扰，而不是逐个元素检查并立即失败。
 *
 * <p>Spliterator 可以通过 {@link #estimateSize} 方法提供剩余元素数量的估计值。
 * 理想情况下，正如特性 {@link #SIZED} 所反映的，此值精确对应于在成功遍历中会遇到的元素数量。
 * 但是，即使不能精确得知，估计值对于在源上执行的操作仍然可能有用，例如帮助确定是进一步分割还是按顺序遍历剩余元素更为可取。
 *
 * <p>尽管它们在并行算法中有明显的用处，Spliterator 并不期望是线程安全的；
 * 相反，使用 Spliterator 的并行算法实现应确保每次只有一个线程使用 Spliterator。
 * 这通常通过<em>串行线程封闭</em>容易实现，这往往是通过递归分解工作的典型并行算法的自然结果。
 * 调用 {@link #trySplit()} 的线程可能会将返回的 Spliterator 交给另一个线程，而该线程又可能遍历或进一步分割该 Spliterator。
 * 如果两个或更多线程在同一个 spliterator 上同时操作，则分割和遍历的行为是未定义的。
 * 如果原始线程将 spliterator 交给另一个线程进行处理，最好在使用 {@link #tryAdvance(Consumer) tryAdvance()} 消费任何元素之前进行交接，
 * 因为某些保证（如 {@code SIZED} spliterator 的 {@link #estimateSize()} 的准确性）仅在遍历开始前有效。
 *
 * <p>{@code Spliterator} 的原始类型专门化提供了 {@link OfInt int}、{@link OfLong long} 和 {@link OfDouble double} 值的实现。
 * 子类型对 {@link Spliterator#tryAdvance(java.util.function.Consumer)} 和
 * {@link Spliterator#forEachRemaining(java.util.function.Consumer)} 的默认实现
 * 会将原始值装箱为其对应包装类的实例。
 * 这种装箱可能会抵消使用原始类型专门化所获得的任何性能优势。
 * 要避免装箱，应使用相应的基于原始类型的方法。例如，
 * {@link Spliterator.OfInt#tryAdvance(java.util.function.IntConsumer)} 和
 * {@link Spliterator.OfInt#forEachRemaining(java.util.function.IntConsumer)}
 * 应优先于 {@link Spliterator.OfInt#tryAdvance(java.util.function.Consumer)}
 * 和 {@link Spliterator.OfInt#forEachRemaining(java.util.function.Consumer)} 使用。
 * 使用基于装箱的方法 {@link #tryAdvance tryAdvance()} 和
 * {@link #forEachRemaining(java.util.function.Consumer) forEachRemaining()}
 * 遍历原始值不会影响这些值（转换为装箱值后）被遇到的顺序。
 *
 * @apiNote
 * <p>Spliterator 与 {@code Iterator} 一样，用于遍历源的元素。
 * {@code Spliterator} API 设计用于支持高效的并行遍历和顺序遍历，通过支持分解和单元素迭代。
 * 此外，通过 Spliterator 访问元素的协议旨在施加比 {@code Iterator} 更小的每元素开销，
 * 并避免 {@code hasNext()} 和 {@code next()} 这两个分离方法固有的竞争问题。
 *
 * <p>对于可变源，如果在 Spliterator 绑定到其数据源和遍历结束之间对源进行结构干扰（添加、替换或删除元素），可能会发生任意和不确定的行为。
 * 例如，在使用{@code java.util.stream} 框架时，这种干扰将产生任意的、不确定的结果。
 *
 * <p>可以通过以下方式管理源的结构干扰（按可取性递减的近似顺序）：
 * <ul>
 * <li>源不能被结构干扰。
 * <br>例如，{@link java.util.concurrent.CopyOnWriteArrayList} 的实例是一个不可变源。
 * 从该源创建的 Spliterator 报告 {@code IMMUTABLE} 特性。</li>
 * <li>源管理并发修改。
 * <br>例如，{@link java.util.concurrent.ConcurrentHashMap} 的键集是一个并发源。
 * 从该源创建的 Spliterator 报告 {@code CONCURRENT} 特性。</li>
 * <li>可变源提供延迟绑定和快速失败的 Spliterator。
 * <br>延迟绑定缩小了干扰可能影响计算的窗口；快速失败在遍历开始后尽最大努力检测到已发生的结构干扰，并抛出 {@link ConcurrentModificationException}。
 * 例如，{@link ArrayList}和 JDK 中许多其他非并发的 {@code Collection} 类提供了延迟绑定、快速失败的 spliterator。</li>
 * <li>可变源提供非延迟绑定但快速失败的 Spliterator。
 * <br>源增加了抛出 {@code ConcurrentModificationException} 的可能性，因为潜在干扰的窗口更大。</li>
 * <li>可变源提供延迟绑定但非快速失败的 Spliterator。
 * <br>源冒着在遍历开始后出现任意的、不确定性行为的风险，因为不会检测到干扰。
 * </li>
 * <li>可变源提供非延迟绑定且非快速失败的 Spliterator。
 * <br>源增加了任意、不确定行为的风险，因为在构造后可能发生未检测到的干扰。
 * </li>
 * </ul>
 *
 * <p><b>示例。</b> 这是一个类（除了用于说明外，并不是很有用），它维护一个数组，
 * 其中实际数据保存在偶数位置，而无关的标签数据保存在奇数位置。
 * 它的 Spliterator 忽略这些标签。
 *
 * <pre> {@code
 * class TaggedArray<T> {
 *   private final Object[] elements; // 在构造后不可变
 *   TaggedArray(T[] data, Object[] tags) {
 *     int size = data.length;
 *     if (tags.length != size) throw new IllegalArgumentException();
 *     this.elements = new Object[2 * size];
 *     for (int i = 0, j = 0; i < size; ++i) {
 *       elements[j++] = data[i];
 *       elements[j++] = tags[i];
 *     }
 *   }
 *
 *   public Spliterator<T> spliterator() {
 *     return new TaggedArraySpliterator<>(elements, 0, elements.length);
 *   }
 *
 *   static class TaggedArraySpliterator<T> implements Spliterator<T> {
 *     private final Object[] array;
 *     private int origin; // 当前索引，在分割或遍历时推进
 *     private final int fence; // 最大索引的后一位
 *
 *     TaggedArraySpliterator(Object[] array, int origin, int fence) {
 *       this.array = array; this.origin = origin; this.fence = fence;
 *     }
 *
 *     public void forEachRemaining(Consumer<? super T> action) {
 *       for (; origin < fence; origin += 2)
 *         action.accept((T) array[origin]);
 *     }
 *
 *     public boolean tryAdvance(Consumer<? super T> action) {
 *       if (origin < fence) {
 *         action.accept((T) array[origin]);
 *         origin += 2;
 *         return true;
 *       }
 *       else // 无法前进
 *         return false;
 *     }
 *
 *     public Spliterator<T> trySplit() {
 *       int lo = origin; // 将范围一分为二
 *       int mid = ((lo + fence) >>> 1) & ~1; // 强制中点为偶数
 *       if (lo < mid) { // 分割出左半部分
 *         origin = mid; // 重置此 Spliterator 的起点
 *         return new TaggedArraySpliterator<>(array, lo, mid);
 *       }
 *       else       // 太小无法分割
 *         return null;
 *     }
 *
 *     public long estimateSize() {
 *       return (long)((fence - origin) / 2);
 *     }
 *
 *     public int characteristics() {
 *       return ORDERED | SIZED | IMMUTABLE | SUBSIZED;
 *     }
 *   }
 * }}</pre>
 *
 * <p>作为一个示例，说明并行计算框架（如 {@code java.util.stream} 包）如何在并行计算中使用 Spliterator，
 * 这里是实现关联并行 forEach 的一种方式，展示了主要的用法：
 * 分割子任务直到估计的工作量小到足以顺序执行。
 * 在这里，我们假设跨子任务处理的顺序无关紧要；不同的（派生的）任务可能进一步分割并以未确定顺序并发处理元素。
 * 此示例使用 {@link java.util.concurrent.CountedCompleter}；
 * 类似的用法也适用于其他并行任务结构。
 *
 * <pre>{@code
 * static <T> void parEach(TaggedArray<T> a, Consumer<T> action) {
 *   Spliterator<T> s = a.spliterator();
 *   long targetBatchSize = s.estimateSize() / (ForkJoinPool.getCommonPoolParallelism() * 8);
 *   new ParEach(null, s, action, targetBatchSize).invoke();
 * }
 *
 * static class ParEach<T> extends CountedCompleter<Void> {
 *   final Spliterator<T> spliterator;
 *   final Consumer<T> action;
 *   final long targetBatchSize;
 *
 *   ParEach(ParEach<T> parent, Spliterator<T> spliterator,
 *           Consumer<T> action, long targetBatchSize) {
 *     super(parent);
 *     this.spliterator = spliterator; this.action = action;
 *     this.targetBatchSize = targetBatchSize;
 *   }
 *
 *   public void compute() {
 *     Spliterator<T> sub;
 *     while (spliterator.estimateSize() > targetBatchSize &&
 *            (sub = spliterator.trySplit()) != null) {
 *       addToPendingCount(1);
 *       new ParEach<>(this, sub, action, targetBatchSize).fork();
 *     }
 *     spliterator.forEachRemaining(action);
 *     propagateCompletion();
 *   }
 * }}</pre>
 *
 * @implNote
 * 如果布尔系统属性 {@code org.openjdk.java.util.stream.tripwire} 设置为 {@code true}，
 * 则当对原始类型的专门化进行操作时发生原始值装箱，将报告诊断警告。
 *
 * @param <T> 此 Spliterator 返回的元素类型
 *
 * @see Collection
 * @since 1.8
 */
public interface Spliterator<T> {
    /**
     * 如果存在剩余元素，则对其执行给定操作，返回 {@code true}；否则返回 {@code false}。
     * 如果这个 Spliterator 是 {@link #ORDERED}，则按照遇到顺序对下一个元素执行操作。
     * 由操作抛出的异常会传递给调用者。
     *
     * @param action 要执行的操作
     * @return 如果在进入此方法时不存在剩余元素，则返回 {@code false}，否则返回 {@code true}。
     * @throws NullPointerException 如果指定的操作为 null
     */
    boolean tryAdvance(Consumer<? super T> action);

    /**
     * 对每个剩余元素执行给定操作，按顺序在当前线程中执行，直到所有元素都被处理完或操作抛出异常。
     * 如果这个 Spliterator是 {@link #ORDERED}，则按照遇到顺序执行操作。
     * 由操作抛出的异常会传递给调用者。
     *
     * @implSpec
     * 默认实现重复调用 {@link #tryAdvance} 直到它返回 {@code false}。应尽可能重写此方法。
     *
     * @param action 要执行的操作
     * @throws NullPointerException 如果指定的操作为 null
     */
    default void forEachRemaining(Consumer<? super T> action) {
        do { } while (tryAdvance(action));
    }

    /**
     * 如果此spliterator可以被分割，则返回一个Spliterator，
     * 该Spliterator覆盖的元素在本方法返回后将不被此Spliterator覆盖。
     *
     * <p>如果此Spliterator是{@link #ORDERED}，则返回的Spliterator必须覆盖元素的严格前缀。
     *
     * <p>除非此Spliterator覆盖无限数量的元素，否则重复调用{@code trySplit()}最终必须返回{@code null}。
     * 当返回非null时：
     * <ul>
     * <li>在分割前报告的{@code estimateSize()}值，
     * 必须在分割后大于或等于此Spliterator和返回的Spliterator的{@code estimateSize()}之和；以及</li>
     * <li>如果此Spliterator是{@code SUBSIZED}，则此spliterator在分割前的{@code estimateSize()}
     * 必须等于分割后此Spliterator和返回的Spliterator的{@code estimateSize()}之和。</li>
     * </ul>
     *
     * <p>此方法可能因任何原因返回{@code null}，包括空集、遍历开始后无法分割、数据结构约束和效率考虑。
     *
     * @apiNote
     * 理想的{@code trySplit}方法能高效地（无需遍历）将其元素精确地一分为二，从而允许平衡的并行计算。
     * 许多偏离这种理想情况的做法仍然非常有效；
     * 例如，仅近似地分割一个近似平衡的树，或对于一个叶节点可能包含一个或两个元素的树，不再进一步分割这些节点。
     * 然而，大幅度的不平衡和/或过度低效的{@code trySplit}机制通常会导致较差的并行性能。
     *
     * @return 覆盖部分元素的{@code Spliterator}，或者如果此spliterator无法分割则返回{@code null}
     */
    Spliterator<T> trySplit();

    /**
     * 返回通过{@link #forEachRemaining}遍历将遇到的元素数量的估计值，
     * 如果是无限的、未知的或计算成本过高，则返回{@link Long#MAX_VALUE}。
     *
     * <p>如果此Spliterator是{@link #SIZED}且尚未被部分遍历或分割，
     * 或者此Spliterator是{@link #SUBSIZED}且尚未被部分遍历，
     * 则此估计值必须准确反映完整遍历将遇到的元素数量。
     * 否则，此估计值可能任意不精确，但必须按照{@link #trySplit}调用中指定的方式减少。
     *
     * @apiNote
     * 即使是不精确的估计值通常也很有用且计算成本低。
     * 例如，一个近似平衡二叉树的子分割器可能返回一个值，该值估计元素数量为其父级的一半；
     * 如果根Spliterator不维护准确计数，它可以估计大小为与其最大深度对应的2的幂。
     *
     * @return 估计的大小，如果是无限的、未知的或计算成本过高，则返回{@code Long.MAX_VALUE}。
     */
    long estimateSize();

    /**
     * 便捷方法，如果这个 Spliterator 具有 {@link #SIZED} 特性，
     * 则返回 {@link #estimateSize()}，否则返回 {@code -1}。
     * @implSpec
     * 默认实现在 Spliterator 报告具有 {@code SIZED} 特性时返回 {@code estimateSize()} 的结果，否则返回 {@code -1}。
     *
     * @return 如果已知，则返回确切大小，否则返回 {@code -1}。
     */
    default long getExactSizeIfKnown() {
        return (characteristics() & SIZED) == 0 ? -1L : estimateSize();
    }

    /**
     * 返回此 Spliterator 及其元素的特性集合。结果表示为来自
     * {@link #ORDERED}、{@link #DISTINCT}、{@link #SORTED}、{@link #SIZED}、
     * {@link #NONNULL}、{@link #IMMUTABLE}、{@link #CONCURRENT}和 {@link #SUBSIZED} 的按位或值。
     * 在调用 {@code trySplit} 之前或之间对给定 spliterator 重复调用 {@code characteristics()} 应始终返回相同的结果。
     *
     * <p>如果 Spliterator 报告了不一致的特性集合（无论是单次调用返回的还是跨多次调用），则无法对使用此 Spliterator 的任何计算做出保证。
     *
     * @apiNote 给定 spliterator 在分割前的特性可能与分割后的特性不同。
     * 具体示例请参见特性值 {@link #SIZED}、{@link #SUBSIZED}和 {@link #CONCURRENT}。
     *
     * @return 特性的表示形式
     */
    int characteristics();

    /**
     * 如果此 Spliterator 的 {@link #characteristics} 包含所有给定的特性，则返回 {@code true}。
     *
     * @implSpec
     * 默认实现在给定特性的对应位被设置时返回 true。
     *
     * @param characteristics 要检查的特性
     * @return {@code true} 如果所有指定的特性都存在，否则返回 {@code false}
     */
    default boolean hasCharacteristics(int characteristics) {
        return (characteristics() & characteristics) == characteristics;
    }

    /**
     * 如果此Spliterator的源按{@link Comparator}进行{@link #SORTED}，则返回该{@code Comparator}。
     * 如果源按{@linkplain Comparable 自然顺序}进行{@code SORTED}，则返回{@code null}。
     * 否则，如果源不是{@code SORTED}，则抛出{@link IllegalStateException}。
     *
     * @implSpec
     * 默认实现始终抛出{@link IllegalStateException}。
     *
     * @return 一个Comparator，或者如果元素按自然顺序排序则返回{@code null}。
     * @throws IllegalStateException 如果spliterator未报告{@code SORTED}特性。
     */
    default Comparator<? super T> getComparator() {
        throw new IllegalStateException();
    }

    /**
     * 表示元素定义了遇到顺序的特性值。
     * 如果具有此特性，则该Spliterator保证{@link #trySplit}方法分割元素的严格前缀，
     * {@link #tryAdvance}方法按前缀顺序每次前进一个元素，
     * 并且{@link #forEachRemaining}按遇到顺序执行操作。
     *
     * <p>如果相应的{@link Collection#iterator}文档说明了顺序，则{@link Collection}具有遇到顺序。
     * 如果是这样，遇到顺序与文档记录的顺序相同。否则，集合不具有遇到顺序。
     *
     * @apiNote 对于任何{@link List}，遇到顺序保证是升序索引顺序。
     * 但对于基于哈希的集合，如{@link HashSet}，不保证任何顺序。
     * 报告{@code ORDERED}的Spliterator的客户端应当在非交换并行计算中保留排序约束。
     */
    public static final int ORDERED    = 0x00000010;

    /**
     * 表示对于每对遇到的元素 {@code x, y}，都有 {@code !x.equals(y)} 的特性值。
     * 这适用于例如基于 {@link Set} 的 Spliterator。
     */
    public static final int DISTINCT   = 0x00000001;

    /**
     * 表示遇到顺序遵循已定义排序顺序的特性值。
     * 如果是这样，方法 {@link #getComparator()}返回关联的Comparator，
     * 如果所有元素都是 {@link Comparable} 且按照自然顺序排序，则返回 {@code null}。
     *
     * <p>报告 {@code SORTED} 的Spliterator还必须报告 {@code ORDERED}。
     *
     * @apiNote JDK中实现 {@link NavigableSet} 或 {@link SortedSet} 的{@code Collection} 类的spliterators报告 {@code SORTED}。
     */
    public static final int SORTED     = 0x00000004;

    /**
     * 特性值，表示在遍历或分割之前从 {@code estimateSize()} 返回的值代表一个有限大小，
     * 在没有源结构修改的情况下，这个大小准确地表示完整遍历将遇到的元素数量。
     *
     * @apiNote 大多数用于 Collections 的 Spliterator，涵盖了一个{@code Collection} 的所有元素，都会报告这个特性。
     * 子 spliterator，例如那些用于 {@link HashSet} 的，只覆盖元素的子集并且近似报告其大小的，则不会报告这个特性。
     */
    public static final int SIZED      = 0x00000040;

    /**
     * 特性值，表示源保证遇到的元素不会是 {@code null}。（这适用于例如，大多数并发集合、队列和映射。）
     */
    public static final int NONNULL    = 0x00000100;

    /**
     * 特性值，表示元素源不能被结构性修改；即，元素不能被添加、替换或删除，因此在遍历过程中不会发生此类变化。
     * 不报告 {@code IMMUTABLE} 或{@code CONCURRENT} 的 Spliterator 应当具有明确的文档策略
     * （例如抛出{@link ConcurrentModificationException}），涉及在遍历过程中检测到的结构干扰。
     */
    public static final int IMMUTABLE  = 0x00000400;

    /**
     * 特性值，表示元素源可以被多个线程安全地并发修改（允许添加、替换和/或删除），无需外部同步。
     * 如果是这样，则Spliterator应当具有明确的文档策略，说明在遍历过程中修改的影响。
     *
     * <p>顶级Spliterator不应同时报告{@code CONCURRENT}和{@code SIZED}，
     * 因为如果源在遍历过程中被并发修改，已知的有限大小可能会改变。
     * 这样的Spliterator是不一致的，无法对使用该Spliterator的任何计算做出保证。
     * 如果子分割大小已知，且遍历时不反映对源的添加或删除操作，则子spliterator可以报告{@code SIZED}。
     *
     * @apiNote 大多数并发集合维护一种一致性策略，保证对于Spliterator构造时存在的元素是准确的，但可能不反映后续的添加或删除操作。
     */
    public static final int CONCURRENT = 0x00001000;

    /**
     * 特性值，表明所有从{@code trySplit()}产生的Spliterators都将同时具有{@link #SIZED}和{@link #SUBSIZED}特性。
     * （这意味着所有子Spliterators，无论是直接的还是间接的，都将是{@code SIZED}。）
     *
     * <p>不报告{@code SUBSIZED}所要求的{@code SIZED}特性的Spliterator是不一致的，无法对使用该Spliterator的任何计算做出保证。
     *
     * @apiNote 有些spliterators，例如近似平衡二叉树的顶级spliterator，将报告{@code SIZED}但不报告{@code SUBSIZED}，
     * 因为通常能够知道整棵树的大小，但不能准确知道子树的大小。
     */
    public static final int SUBSIZED = 0x00004000;

    /**
     * 专门用于原始类型值的Spliterator。
     *
     * @param <T> 此Spliterator返回的元素类型。
     *           该类型必须是原始类型的包装类型，例如对于原始类型{@code int}使用{@code Integer}。
     * @param <T_CONS> 原始类型消费者的类型。
     *                该类型必须是{@link java.util.function.Consumer}对{@code T}的原始类型专门化，
     *                例如对于{@code Integer}使用{@link java.util.function.IntConsumer}。
     * @param <T_SPLITR> 原始类型Spliterator的类型。
     *                  该类型必须是Spliterator对{@code T}的原始类型专门化，
     *                  例如对于{@code Integer}使用{@link Spliterator.OfInt}。
     *
     * @see Spliterator.OfInt
     * @see Spliterator.OfLong
     * @see Spliterator.OfDouble
     * @since 1.8
     */
    public interface OfPrimitive<T, T_CONS, T_SPLITR extends Spliterator.OfPrimitive<T, T_CONS, T_SPLITR>>
            extends Spliterator<T> {
        @Override
        T_SPLITR trySplit();

        /**
         * 如果存在剩余元素，则对其执行给定操作，返回 {@code true}；否则返回 {@code false}。
         * 如果这个Spliterator 是 {@link #ORDERED}，则按照遇到顺序对下一个元素执行操作。
         * 由操作抛出的异常会传递给调用者。
         *
         * @param action 要执行的操作
         * @return 如果在进入此方法时不存在剩余元素，则返回 {@code false}，否则返回 {@code true}。
         * @throws NullPointerException 如果指定的操作为 null
         */
        @SuppressWarnings("overloads")
        boolean tryAdvance(T_CONS action);

        /**
         * 对每个剩余元素执行给定操作，按顺序在当前线程中执行，直到所有元素都被处理完或操作抛出异常。
         * 如果这个 Spliterator是 {@link #ORDERED}，则按照遇到顺序执行操作。
         * 由操作抛出的异常会传递给调用者。
         *
         * @implSpec
         * 默认实现重复调用 {@link #tryAdvance}直到它返回 {@code false}。应尽可能重写此方法。
         *
         * @param action 要执行的操作
         * @throws NullPointerException 如果指定的操作为 null
         */
        @SuppressWarnings("overloads")
        default void forEachRemaining(T_CONS action) {
            do { } while (tryAdvance(action));
        }
    }

    /**
     * 专门用于 {@code int} 值的 Spliterator。
     * @since 1.8
     */
    public interface OfInt extends OfPrimitive<Integer, IntConsumer, OfInt> {

        @Override
        OfInt trySplit();

        @Override
        boolean tryAdvance(IntConsumer action);

        @Override
        default void forEachRemaining(IntConsumer action) {
            do { } while (tryAdvance(action));
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果 action 是 {@code IntConsumer} 的实例，则将其转换为 {@code IntConsumer}
         * 并传递给 {@link #tryAdvance(java.util.function.IntConsumer)}；
         * 否则，通过对 {@code IntConsumer} 的参数进行装箱，将 action 适配为{@code IntConsumer} 的实例，然后传递给
         * {@link #tryAdvance(java.util.function.IntConsumer)}。
         */
        @Override
        default boolean tryAdvance(Consumer<? super Integer> action) {
            if (action instanceof IntConsumer) {
                return tryAdvance((IntConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfInt.tryAdvance((IntConsumer) action::accept)");
                return tryAdvance((IntConsumer) action::accept);
            }
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果action是{@code IntConsumer}的实例，则将其转换为{@code IntConsumer}
         * 并传递给{@link #forEachRemaining(java.util.function.IntConsumer)}；
         * 否则，action被适配为{@code IntConsumer}的实例，通过对{@code IntConsumer}的参数进行装箱，
         * 然后传递给{@link #forEachRemaining(java.util.function.IntConsumer)}。
         */
        @Override
        default void forEachRemaining(Consumer<? super Integer> action) {
            if (action instanceof IntConsumer) {
                forEachRemaining((IntConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfInt.forEachRemaining((IntConsumer) action::accept)");
                forEachRemaining((IntConsumer) action::accept);
            }
        }
    }

    /**
     * 专门用于 {@code long} 值的 Spliterator。
     * @since 1.8
     */
    public interface OfLong extends OfPrimitive<Long, LongConsumer, OfLong> {

        @Override
        OfLong trySplit();

        @Override
        boolean tryAdvance(LongConsumer action);

        @Override
        default void forEachRemaining(LongConsumer action) {
            do { } while (tryAdvance(action));
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果action是{@code LongConsumer}的实例，则将其转换为{@code LongConsumer}并传递给
         * {@link #tryAdvance(java.util.function.LongConsumer)}；
         * 否则，action被适配为{@code LongConsumer}的实例，通过对{@code LongConsumer}的参数进行装箱，
         * 然后传递给{@link #tryAdvance(java.util.function.LongConsumer)}。
         */
        @Override
        default boolean tryAdvance(Consumer<? super Long> action) {
            if (action instanceof LongConsumer) {
                return tryAdvance((LongConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfLong.tryAdvance((LongConsumer) action::accept)");
                return tryAdvance((LongConsumer) action::accept);
            }
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果action是{@code LongConsumer}的实例，则将其转换为{@code LongConsumer}并传递给
         * {@link #forEachRemaining(java.util.function.LongConsumer)}；
         * 否则，action被适配为{@code LongConsumer}的实例，通过对{@code LongConsumer}的参数进行装箱，
         * 然后传递给{@link #forEachRemaining(java.util.function.LongConsumer)}。
         */
        @Override
        default void forEachRemaining(Consumer<? super Long> action) {
            if (action instanceof LongConsumer) {
                forEachRemaining((LongConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfLong.forEachRemaining((LongConsumer) action::accept)");
                forEachRemaining((LongConsumer) action::accept);
            }
        }
    }

    /**
     * 专门用于 {@code double} 值的 Spliterator。
     * @since 1.8
     */
    public interface OfDouble extends OfPrimitive<Double, DoubleConsumer, OfDouble> {

        @Override
        OfDouble trySplit();

        @Override
        boolean tryAdvance(DoubleConsumer action);

        @Override
        default void forEachRemaining(DoubleConsumer action) {
            do { } while (tryAdvance(action));
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果action是{@code DoubleConsumer}的实例，则将其转换为{@code DoubleConsumer}并传递给
         * {@link #tryAdvance(java.util.function.DoubleConsumer)}；
         * 否则，action被适配为{@code DoubleConsumer}的实例，通过对{@code DoubleConsumer}的参数进行装箱，
         * 然后传递给{@link #tryAdvance(java.util.function.DoubleConsumer)}。
         */
        @Override
        default boolean tryAdvance(Consumer<? super Double> action) {
            if (action instanceof DoubleConsumer) {
                return tryAdvance((DoubleConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfDouble.tryAdvance((DoubleConsumer) action::accept)");
                return tryAdvance((DoubleConsumer) action::accept);
            }
        }

        /**
         * {@inheritDoc}
         * @implSpec
         * 如果action是{@code DoubleConsumer}的实例，则将其转换为{@code DoubleConsumer}并传递给
         * {@link #forEachRemaining(java.util.function.DoubleConsumer)}；
         * 否则，action被适配为{@code DoubleConsumer}的实例，通过对{@code DoubleConsumer}的参数进行装箱，
         * 然后传递给{@link #forEachRemaining(java.util.function.DoubleConsumer)}。
         */
        @Override
        default void forEachRemaining(Consumer<? super Double> action) {
            if (action instanceof DoubleConsumer) {
                forEachRemaining((DoubleConsumer) action);
            }
            else {
                if (Tripwire.ENABLED)
                    Tripwire.trip(getClass(),
                                  "{0} calling Spliterator.OfDouble.forEachRemaining((DoubleConsumer) action::accept)");
                forEachRemaining((DoubleConsumer) action::accept);
            }
        }
    }
}
