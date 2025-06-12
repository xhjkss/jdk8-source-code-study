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

package java.util;

/**
 * 此类提供了一些{@link Queue}操作的骨架实现。
 * 当基础实现<em>不</em>允许<tt>null</tt>元素时，本类中的实现是适用的。
 * 方法{@link #add add}、{@link #remove remove}和{@link #element element}分别基于
 * {@link #offer offer}、{@link #poll poll}和{@link #peek peek}，
 * 但它们会抛出异常而不是通过<tt>false</tt>或<tt>null</tt>返回值来表示失败。
 *
 * <p>扩展此类的<tt>Queue</tt>实现必须至少定义一个不允许插入<tt>null</tt>元素的方法{@link Queue#offer}，
 * 以及方法{@link Queue#peek}、{@link Queue#poll}、{@link Collection#size}和{@link Collection#iterator}。
 * 通常，还会重写其他方法。如果这些要求无法满足，请考虑改为继承{@link AbstractCollection}。
 *
 * <p>此类是
 * <a href="{@docRoot}/../technotes/guides/collections/index.html">
 * Java集合框架</a>的成员。
 *
 * @since 1.5
 * @author Doug Lea
 * @param <E> 此集合中保存的元素类型
 */
public abstract class AbstractQueue<E>
    extends AbstractCollection<E>
    implements Queue<E> {

    /**
     * 供子类使用的构造函数。
     */
    protected AbstractQueue() {
    }

    /**
     * 如果可以在不违反容量限制的情况下立即将指定元素插入此队列，则返回<tt>true</tt>；
     * 如果当前没有可用空间，则抛出<tt>IllegalStateException</tt>。
     *
     * <p>此实现在<tt>offer</tt>成功时返回<tt>true</tt>，否则抛出<tt>IllegalStateException</tt>。
     *
     * @param e 要添加的元素
     * @return <tt>true</tt>（按照{@link Collection#add}的规定）
     * @throws IllegalStateException 如果由于容量限制，此时无法添加元素
     * @throws ClassCastException 如果指定元素的类阻止将其添加到此队列
     * @throws NullPointerException 如果指定元素为null且此队列不允许null元素
     * @throws IllegalArgumentException 如果指定元素的某些属性阻止将其添加到此队列
     */
    public boolean add(E e) {
        if (offer(e))
            return true;
        else
            throw new IllegalStateException("Queue full");
    }

    /**
     * 获取并移除此队列的头部元素。此方法与{@link #poll poll}的唯一区别是当队列为空时会抛出异常。
     *
     * <p>除非队列为空，否则此实现返回<tt>poll</tt>的结果。
     *
     * @return 此队列的头部元素
     * @throws NoSuchElementException 如果此队列为空
     */
    public E remove() {
        E x = poll();
        if (x != null)
            return x;
        else
            throw new NoSuchElementException();
    }

    /**
     * 获取但不移除此队列的头部元素。此方法与{@link #peek peek}的唯一区别是当队列为空时会抛出异常。
     *
     * <p>除非队列为空，否则此实现返回<tt>peek</tt>的结果。
     *
     * @return 此队列的头部元素
     * @throws NoSuchElementException 如果此队列为空
     */
    public E element() {
        E x = peek();
        if (x != null)
            return x;
        else
            throw new NoSuchElementException();
    }

    /**
     * 从此队列中移除所有元素。
     * 该调用返回后队列将为空。
     *
     * <p>此实现重复调用{@link #poll poll}直到返回<tt>null</tt>。
     */
    public void clear() {
        while (poll() != null)
            ;
    }

    /**
     * 将指定集合中的所有元素添加到此队列中。
     * 尝试将队列添加到其自身会导致<tt>IllegalArgumentException</tt>。
     * 此外，如果在操作进行过程中修改了指定的集合，则此操作的行为是未定义的。
     *
     * <p>此实现遍历指定的集合，并依次将迭代器返回的每个元素添加到此队列中。
     * 在尝试添加元素（特别是<tt>null</tt>元素）时遇到的运行时异常可能导致在抛出相关异常时只有部分元素成功添加。
     *
     * @param c 包含要添加到此队列的元素的集合
     * @return 如果此队列因调用而改变，则返回<tt>true</tt>
     * @throws ClassCastException 如果指定集合的元素的类阻止将其添加到此队列
     * @throws NullPointerException 如果指定的集合包含null元素且此队列不允许null元素，或者如果指定的集合为null
     * @throws IllegalArgumentException 如果指定集合的元素的某些属性阻止将其添加到此队列，或者如果指定的集合是此队列本身
     * @throws IllegalStateException 如果由于插入限制，此时无法添加所有元素
     * @see #add(Object)
     */
    public boolean addAll(Collection<? extends E> c) {
        if (c == null)
            throw new NullPointerException();
        if (c == this)
            throw new IllegalArgumentException();
        boolean modified = false;
        for (E e : c)
            if (add(e))
                modified = true;
        return modified;
    }

}
