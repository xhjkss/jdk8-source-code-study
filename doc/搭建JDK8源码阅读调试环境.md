# 步骤一：初始化项目结构

该项目采用maven进行构建，所以将项目结构初始化为maven项目。

# 步骤二：直接上传JDK8源码

在window 10系统下，源码位置在JDK8环境安装根目录下，源码包对应名为src.zip的压缩包。

# 步骤三：修改IDEA相关配置

使用IDEA在Project Structure设置SDK时，将JDK1.8源码位置设置为当前项目中的源码根目录。

# 步骤四：解决文件缺失问题一

使用Maven构建项目时存在一些错误，部分错误内容如下：

``` 
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/java/swing/plaf/gtk/GTKPainter.java:[27,15] 找不到符号
  符号:   类 UNIXToolkit
  位置: 程序包 sun.awt
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/java/swing/plaf/gtk/PangoFonts.java:[33,16] 找不到符号
  符号:   类 FontConfigManager
  位置: 程序包 sun.font
```

根据上述错误信息，说明源码中引入类UNIXToolkit、FontConfigManager时发生错误，说明源码缺少UNIXToolkit.java、FontConfigManager.java这两个文件。

发生该错误的原因是在Windows平台下的JDK8源码缺少这两个java类文件，解决方法是需要在[OpenJDK](http://openjdk.java.net/)网站上下载这两个类文件并引入到本项目中。

UNIXToolkit.java、FontConfigManager.java这两个文件是在sun包下，对应sun包的相关说明如下：

+ J2SE中的类大致可以划分为以下的各个包：java，javax，org，sun

+ 除了sun包，其它各个包都是Java平台的标准实现，并且今后也将被继续支持。

+ 一般说来，sun之类的包并不包含在Java平台的标准中，它与操作系统相关，在不同的操作系统（如Solaris，Windows，Linux，Mac等等）中的实现也各不相同，并且可能随着J2SE版本不定期变化。

+ 因此，直接调用sun包的程序代码并不是100％的Java实现。也就是说：sun包并不是API公开接口的一部分，调用sun包的程序并不能确保工作在所有Java平台上，事实上，这样的程序并不能工作在今后的Java平台上。

> 上述内容参考链接：[用Intellij idea创建Maven项目JDK8源码阅读环境问题整理 - 极客子羽 - 博客园](https://www.cnblogs.com/kendoziyu/p/14446030.html)
>
> J2SE相关说明：
>
> + **J2SE**是什么
>
>   **J2SE**（Java 2 Standard Edition）是Java平台的标准版，主要用于开发桌面应用软件。它是Java平台的三个版本之一，另外两个版本是J2EE（Java 2 Enterprise Edition）和J2ME（Java 2 Micro Edition）
>
> + **J2SE的定义和用途**
>
>   J2SE是Java平台的基础，包含了Java语言的核心类库，例如数据库连接、接口定义、输入/输出、网络编程等。它主要用于开发客户端应用程序，如文本编辑器、下载软件、即时通讯工具等。
>
> + **J2SE的架构**
>
>   J2SE的架构包括用户界面、集成库、语言和工具基础库、其他基础库以及Java虚拟机等组件。这些组件提供了丰富的用户界面、良好的性能、多功能性、可移植性和安全性。
>
> + **J2SE与J2EE、J2ME的关系**
>
>   J2SE是J2EE和J2ME的基础。J2EE扩展了J2SE，增加了企业级应用开发的特性，如EJB、Servlet、JSP、XML、事务控制等。J2ME则是J2SE的精简版，主要用于嵌入式系统和移动平台的开发，如手机、PDA、机顶盒等。

# 步骤五：解决文件缺失问题二

使用Maven构建项目时存在一些错误，部分错误内容如下：

``` 
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/javax/swing/plaf/basic/BasicComboBoxEditor.java:[35,24] 程序包sun.reflect.misc不存在
```

根据上述错误信息-"程序包sun.reflect.misc不存在"，说明源码缺少sun.reflect.misc包下的文件，这些文件在JDK8环境安装目录中。

如果JDK8环境安装根目录为/jdk8，则这些文件存在于/jdk8/jre/lib/rt.jar包中，所以需要将rt.jar引入到本项目中。

因为本项目是maven项目，所以这里采用配置pom.xml文件来引入rt.jar，这样也易于项目移植。

# 步骤六：解决文件缺失问题三

使用Maven构建项目时存在一些错误，部分错误内容如下：

``` 
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/source/util/JavacTask.java:[40,31] 程序包com.sun.tools.javac.api不存在
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/source/util/JavacTask.java:[41,38] 程序包com.sun.tools.javac.processing不存在
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/source/util/JavacTask.java:[42,32] 程序包com.sun.tools.javac.util不存在
```

根据上述错误信息，说明源码缺少com.sun.tools包下的相关文件，这些文件在JDK8环境安装目录中。

如果JDK8环境安装根目录为/jdk8，则这些文件存在于/jdk8/lib/tools.jar包中，所以需要将tools.jar引入到本项目中。

因为本项目是maven项目，所以这里采用配置pom.xml文件来引入tools.jar，这样也易于项目移植。

# 步骤七：解决文件缺失问题四

使用Maven插件maven-compiler-plugin构建项目时，设置bootclasspath参数后构建项目存在一些问题，pom.xml相关内容如下：

```pom.xml
<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <version>3.8.1</version>
            <configuration>
                <source>8</source>
                <target>8</target>
                <compilerArguments>
                    <bootclasspath>${project.basedir}/../lib/rt.jar;${project.basedir}/../lib/tools.jar</bootclasspath>
                </compilerArguments>
            </configuration>
        </plugin>
    </plugins>
</build>
```

错误信息如下：

``` 错误信息
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/java/security/MessageDigest.java:[41,20] 程序包javax.crypto不存在
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/java/security/MessageDigest.java:[607,34] 找不到符号
[ERROR]   符号:   类 SecretKey
[ERROR]   位置: 类 java.security.MessageDigest.Delegate
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/org/apache/xml/internal/security/keys/keyresolver/KeyResolverSpi.java:[145,24] 找不到符号
[ERROR]   符号:   类 SecretKey
[ERROR]   位置: 类 com.sun.org.apache.xml.internal.security.keys.keyresolver.KeyResolverSpi
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/org/apache/xml/internal/security/keys/keyresolver/KeyResolverSpi.java:[160,12] 找不到符号
[ERROR]   符号:   类 SecretKey
[ERROR]   位置: 类 com.sun.org.apache.xml.internal.security.keys.keyresolver.KeyResolverSpi
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/com/sun/org/apache/xml/internal/security/keys/keyresolver/implementations/SecretKeyResolver.java:[82,15] 找不到符号
[ERROR]   符号:   类 SecretKey
[ERROR]   位置: 类 com.sun.org.apache.xml.internal.security.keys.keyresolver.implementations.SecretKeyResolver
[ERROR] /D:/IDEA_Code_Store_Position/jdk8-source-code-study/jdk8-source-code/src/main/java/java/security/KeyStore.java:[638,23] 找不到符号
```

解决方法：如果JDK8环境安装根目录为/jdk8，将/jdk8/jre/lib/jce.jar引入到本项目中。

因为本项目是maven项目，所以这里采用配置pom.xml文件来引入jce.jar，这样也易于项目移植。

> **BOOTCLASSPATH** 相关说明：
>
> **BOOTCLASSPATH** 是一个环境变量，用于指定 Java 虚拟机（JVM）启动时需要加载的核心类库路径。

# 步骤八：解决对JDK8源码修改注释(未修改代码)出现的相关问题

对JDK8源码修改注释(未修改代码)后，使用IDEA进行Debug时会出现"Source code does not match the bytecode"问题

问题现象：在源代码和字节码文件中，两者关于同一行代码的匹配存在问题，在IDEA对源代码的Debug过程中，IDEA定位的代码与实际正在执行的代码不一致。

解决方法：使用java提供的endorsed技术，将自己编译过后的JDK8字节码类文件覆盖系统原有类文件。

具体步骤如下：

1. 使用maven对本项目进行编译，编译成功后会产生类字节码文件

2. 使用脚本将这些类字节码文件打包成jar包，将jar移动到JDK8安装位置对应的endorsed目录下，实现类字节码替换

脚本文件内容如下：

```bat
@echo off

rem 该部分脚本的作用是将maven编译后的JDK8源码字节码文件打包成一个jar文件
set "JDK8_SOURCE_CODE_OUTPUT_DIR=..\jdk8-source-code\target\classes"
cd "%JDK8_SOURCE_CODE_OUTPUT_DIR%"
jar cf0 jdk8-source-code.jar *

rem 该部分脚本的作用是将打包后的jar文件移动到JDK的endorsed目录中
set "JRE_LIB_ENDORSED_DIR=%JAVA_HOME%\jre\lib\endorsed"
if not exist "%JRE_LIB_ENDORSED_DIR%" mkdir "%JRE_LIB_ENDORSED_DIR%"
move jdk8-source-code.jar "%JRE_LIB_ENDORSED_DIR%"
```

如果想要同时对JDK8源码中的注释和代码进行修改，该方法并不能解决这类问题。因为尝试该方法后，使用IDEA对源码进行调试时会报错，错误信息如下：

```
Error occurred during initialization of VM
java.lang.ExceptionInInitializerError
	at sun.misc.Unsafe.<clinit>(Unsafe.java:49)
	at sun.misc.SharedSecrets.<clinit>(SharedSecrets.java:48)
	at java.lang.ref.Reference.<clinit>(Reference.java:235)
Caused by: java.lang.NullPointerException
	at java.util.HashMap.put(HashMap.java:613)
	at sun.reflect.Reflection.<clinit>(Reflection.java:46)
	at sun.misc.Unsafe.<clinit>(Unsafe.java:49)
	at sun.misc.SharedSecrets.<clinit>(SharedSecrets.java:48)
	at java.lang.ref.Reference.<clinit>(Reference.java:235)


Exception: java.lang.NullPointerException thrown from the UncaughtExceptionHandler in thread "Reference Handler"
```

> **对endorsed技术的说明**：
>
> 1. 关于 endorsed ：可以的简单理解为 -Djava.endorsed.dirs 指定的目录面放置的jar文件，将有覆盖系统API的功能。但是能够覆盖的类是有限制的，其中不包括java.lang包中的类(出于安全的考虑)。
> 2. 为什么必须使用 endorsed 进行替换 jdk 中的类呢？因为java是采用双亲委派机制进行加载class类的。而jdk提供的类只能由类加载器Bootstrap进行加载。如果你想要在应用程序中替换掉jdk中的某个类是无法做到的，所以java提供了endorsed来达到你想要替换到系统中的类。

# 可能出现的问题

## OOM，内存溢出，资源不足问题

使用IDEA菜单栏的Build构建项目时，可能出现OOM错误，解决方法如下：

```
File–>Settings–>Build,Execution,Deployment–>Compiler，将Build process中的Shared heap size(Mbytes)选项加大，默认值是700，调至1200就可以了
```

# 小结

通过上述步骤，基本搭建了JDK8源码的阅读调试环境，如果后续存在相关问题，将会进一步完善。
