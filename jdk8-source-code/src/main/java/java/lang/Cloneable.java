/*
 * Copyright (c) 1995, 2004, Oracle and/or its affiliates. All rights reserved.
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

package java.lang;

/**
 * 一个类实现<code>Cloneable</code>接口是为了向{@link java.lang.Object#clone()}方法表明允许该方法对该类的实例进行逐字段复制。
 * <p>
 * 在未实现<code>Cloneable</code>接口的实例上调用Object的clone方法将导致抛出异常
 * <code>CloneNotSupportedException</code>。
 * <p>
 * 按照惯例，实现此接口的类应该用公共方法重写<tt>Object.clone</tt>（它是受保护的）。
 * 有关重写此方法的详细信息，请参见{@link java.lang.Object#clone()}。
 * <p>
 * 请注意，此接口<i>不</i>包含<tt>clone</tt>方法。
 * 因此，仅仅通过实现此接口而克隆对象是不可能的。
 * 即使通过反射调用clone方法，也无法保证它会成功。
 *
 * @author  未署名
 * @see     java.lang.CloneNotSupportedException
 * @see     java.lang.Object#clone()
 * @since   JDK1.0
 */
public interface Cloneable {
}
