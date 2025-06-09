/*
 * Copyright (c) 1996, 2013, Oracle and/or its affiliates. All rights reserved.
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

package java.io;

/**
 * 通过实现java.io.Serializable接口可以使一个类具有可序列化能力。
 * 不实现此接口的类将无法对其任何状态进行序列化或反序列化。
 * 所有可序列化类的子类本身也是可序列化的。
 * 序列化接口没有方法或字段，仅用于标识具有可序列化语义。<p>
 *
 * 为了允许非序列化类的子类可以被序列化，子类可以承担保存和恢复超类的公共、受保护和（如果可访问）包级字段的责任。
 * 子类只有在其扩展的类具有可访问的无参构造函数来初始化类的状态时才能承担这一责任。
 * 如果一个类声明为Serializable但不满足此条件，将是一个错误。这个错误将在运行时被检测到。<p>
 *
 * 在反序列化期间，非序列化类的字段将使用该类的公共或受保护的无参构造函数进行初始化。
 * 无参构造函数必须对可序列化的子类可访问。
 * 可序列化子类的字段将从流中恢复。<p>
 *
 * 在遍历对象图时，可能会遇到不支持Serializable接口的对象。
 * 在这种情况下，将抛出NotSerializableException并标识不可序列化对象的类。<p>
 *
 * 在序列化和反序列化过程中需要特殊处理的类必须实现具有以下精确签名的特殊方法：
 *
 * <PRE>
 * private void writeObject(java.io.ObjectOutputStream out)
 *     throws IOException
 * private void readObject(java.io.ObjectInputStream in)
 *     throws IOException, ClassNotFoundException;
 * private void readObjectNoData()
 *     throws ObjectStreamException;
 * </PRE>
 *
 * <p>writeObject方法负责为其特定类写入对象的状态，以便相应的readObject方法可以恢复它。
 * 可以通过调用out.defaultWriteObject来调用保存对象字段的默认机制。
 * 该方法不需要关心其超类或子类的状态。
 * 状态通过使用writeObject方法将各个字段写入ObjectOutputStream或使用DataOutput支持的原始数据类型方法来保存。
 *
 * <p>readObject方法负责从流中读取并恢复类的字段。
 * 它可以调用in.defaultReadObject来调用恢复对象的非静态和非瞬态字段的默认机制。
 * defaultReadObject方法使用流中的信息将流中保存的对象字段与当前对象中相应命名的字段匹配。
 * 这处理了当类已经演化添加新字段的情况。该方法不需要关心其超类或子类的状态。
 * 状态通过使用writeObject方法将各个字段写入ObjectOutputStream或使用DataOutput支持的原始数据类型方法来保存。
 *
 * <p>readObjectNoData方法负责在序列化流没有将给定类列为被反序列化对象的超类的情况下，初始化特定类的对象状态。
 * 这可能发生在接收方使用与发送方不同版本的反序列化实例类的情况下，接收方的版本扩展了发送方版本未扩展的类。
 * 如果序列化流被篡改，也可能发生这种情况；
 * 因此，readObjectNoData对于在"敌对"或不完整的源流的情况下正确初始化反序列化对象很有用。
 *
 * <p>需要指定写入流时要使用的替代对象的可序列化类应实现具有以下精确签名的特殊方法：
 *
 * <PRE>
 * ANY-ACCESS-MODIFIER Object writeReplace() throws ObjectStreamException;
 * </PRE><p>
 *
 * 如果此方法存在并且可以从被序列化对象的类中定义的方法访问，则序列化会调用此writeReplace方法。
 * 因此，该方法可以具有private、protected和package-private访问权限。
 * 子类对此方法的访问遵循Java可访问性规则。<p>
 *
 * 需要在从流中读取实例时指定替换对象的类应实现具有以下精确签名的特殊方法：
 *
 * <PRE>
 * ANY-ACCESS-MODIFIER Object readResolve() throws ObjectStreamException;
 * </PRE><p>
 *
 * 此readResolve方法遵循与writeReplace相同的调用规则和可访问性规则。<p>
 *
 * 序列化运行时将每个可序列化类与版本号（称为serialVersionUID）相关联，
 * 该版本号在反序列化期间用于验证序列化对象的发送者和接收者已加载与序列化兼容的对象类。
 * 如果接收者为该对象加载的类的serialVersionUID与相应发送者类的serialVersionUID不同，则反序列化将导致{@link InvalidClassException}。
 * 可序列化类可以通过声明名为<code>"serialVersionUID"</code>的字段来显式声明自己的serialVersionUID，
 * 该字段必须是static、final和<code>long</code>类型：
 *
 * <PRE>
 * ANY-ACCESS-MODIFIER static final long serialVersionUID = 42L;
 * </PRE>
 *
 * 如果可序列化类未显式声明serialVersionUID，
 * 则序列化运行时将根据类的各个方面为该类计算默认的serialVersionUID值，如Java(TM)对象序列化规范中所述。
 * 但是，<em>强烈建议</em>所有可序列化类显式声明serialVersionUID值，
 * 因为默认的serialVersionUID计算对可能因编译器实现而异的类细节高度敏感，
 * 因此可能导致反序列化期间出现意外的<code>InvalidClassException</code>。
 * 因此，为了保证不同java编译器实现之间一致的serialVersionUID值，可序列化类必须声明显式的serialVersionUID值。
 * 还强烈建议显式的serialVersionUID声明尽可能使用<code>private</code>修饰符，
 * 因为这些声明仅适用于直接声明类 - serialVersionUID字段作为继承成员没有用。
 * 数组类不能声明显式的serialVersionUID，因此它们总是具有默认计算值，但对于数组类，匹配serialVersionUID值的要求被免除。
 *
 * @author  未署名
 * @see java.io.ObjectOutputStream
 * @see java.io.ObjectInputStream
 * @see java.io.ObjectOutput
 * @see java.io.ObjectInput
 * @see java.io.Externalizable
 * @since   JDK1.1
 */
public interface Serializable {
}
