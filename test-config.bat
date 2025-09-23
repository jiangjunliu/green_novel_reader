@echo off

REM 测试AppConfig配置文件处理功能的批处理脚本
REM 此脚本将以测试模式运行应用程序，仅测试配置文件不存在时的行为

REM 设置Java路径（如果需要）
REM set JAVA_HOME=C:\Program Files\Java\jdk-17

REM 运行测试配置模式
java -jar target\novel-reader-1.0-SNAPSHOT-jar-with-dependencies.jar --test-config

REM 保持窗口打开，方便查看结果
pause