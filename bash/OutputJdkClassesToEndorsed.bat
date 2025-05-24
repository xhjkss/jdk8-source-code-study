@echo off

rem 通过maven编译包含自定义注释的JDK8源代码后，执行该脚本将编译后的源代码打包成jar文件，并放入JDK的endorsed目录中，这样就能解决使用IDEA调试源代码时出现的Source code does not match the bytecode问题，即源代码与字节码中行号不匹配的问题。

rem 该部分脚本的作用是将maven编译后的JDK8源代码打包成一个jar文件
set "JDK8_SOURCE_CODE_OUTPUT_DIR=..\jdk8-source-code\target\classes"
cd "%JDK8_SOURCE_CODE_OUTPUT_DIR%"
jar cf0 jdk8-source-code.jar *

rem 该部分脚本的作用是将打包后的jar文件移动到JDK的endorsed目录中
set "JRE_LIB_ENDORSED_DIR=%JAVA_HOME%\jre\lib\endorsed"
if not exist "%JRE_LIB_ENDORSED_DIR%" mkdir "%JRE_LIB_ENDORSED_DIR%"
move jdk8-source-code.jar "%JRE_LIB_ENDORSED_DIR%"

rem endorsed技术介绍:
rem java提供了endorsed技术：
rem 关于 endorsed ：可以的简单理解为 -Djava.endorsed.dirs 指定的目录面放置的jar文件，将有覆盖系统API的功能。但是能够覆盖的类是有限制的，其中不包括java.lang包中的类(出于安全的考虑)。
rem 为什么必须使用 endorsed 进行替换 jdk 中的类呢？因为java是采用双亲委派机制进行加载class类的。而jdk提供的类只能由类加载器Bootstrap进行加载。如果你想要在应用程序中替换掉jdk中的某个类是无法做到的，所以java提供了endorsed来达到你想要替换到系统中的类。