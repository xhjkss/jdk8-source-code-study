/*
 * Copyright (c) 1994, 2011, Oracle and/or its affiliates. All rights reserved.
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
 * 抽象类 {@code Number} 是平台类的超类，这些平台类表示可转换为原始类型
 * {@code byte}、{@code double}、{@code float}、{@code int}、{@code long} 和 {@code short} 的数值。
 *
 * 特定 {@code Number} 实现的数值转换为给定原始类型的具体语义由相关的 {@code Number} 实现定义。
 *
 * 对于平台类，这种转换通常类似于 <cite>Java&trade; 语言规范</cite> 中定义的原始类型之间的窄化原始转换或扩展原始转换。
 * 因此，转换可能会丢失数值的整体大小信息，可能会丢失精度，甚至可能返回与输入不同符号的结果。
 *
 * 有关转换详情，请参阅给定 {@code Number} 实现的文档。
 *
 * @author      Lee Boynton
 * @author      Arthur van Hoff
 * @jls 5.1.2 扩展原始转换
 * @jls 5.1.3 窄化原始转换
 * @since   JDK1.0
 */
public abstract class Number implements java.io.Serializable {
    /**
     * 将指定数字的值作为 {@code int} 返回，这可能涉及四舍五入或截断。
     *
     * @return 该对象表示的数值转换为{@code int} 类型后的结果。
     */
    public abstract int intValue();

    /**
     * 将指定数字的值作为 {@code long} 返回，这可能涉及四舍五入或截断。
     *
     * @return 该对象表示的数值转换为 {@code long} 类型后的结果。
     */
    public abstract long longValue();

    /**
     * 将指定数字的值作为 {@code float} 返回，这可能涉及四舍五入。
     *
     * @return  该对象表示的数值转换为 {@code float} 类型后的结果。
     */
    public abstract float floatValue();

    /**
     * 将指定数字的值作为 {@code double} 返回，这可能涉及四舍五入。
     *
     * @return  该对象表示的数值转换为 {@code double} 类型后的结果。
     */
    public abstract double doubleValue();

    /**
     * 将指定数字的值作为 {@code byte} 返回，这可能涉及四舍五入或截断。
     *
     * <p>此实现返回 {@link #intValue} 的结果强制转换为{@code byte} 类型。
     *
     * @return  该对象表示的数值转换为 {@code byte} 类型后的结果。
     * @since   JDK1.1
     */
    public byte byteValue() {
        return (byte)intValue();
    }

    /**
     * 将指定数字的值作为 {@code short} 返回，这可能涉及四舍五入或截断。
     *
     * <p>此实现返回 {@link #intValue} 的结果强制转换为 {@code short} 类型。
     *
     * @return  该对象表示的数值转换为 {@code short} 类型后的结果。
     * @since   JDK1.1
     */
    public short shortValue() {
        return (short)intValue();
    }

    /** 使用来自JDK 1.0.2的serialVersionUID以保持互操作性 */
    private static final long serialVersionUID = -8742448824652078965L;
}
