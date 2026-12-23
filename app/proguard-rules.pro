# 示例使用显式 JSON 适配器而非反射，无需全包 keep；接入反射 SDK 时按其官方规则添加。
-keepattributes SourceFile,LineNumberTable

# 日志的 failureReason 取 Throwable 的 simpleName、异常栈取类名与行号。
# 只保留异常类名（不阻止未使用成员被裁剪），避免混淆后只剩 a/b 这类符号；
# 其余业务类的栈帧仍是混淆名，Release 排障须配合 mapping.txt 用 retrace 还原。
-keepnames class * extends java.lang.Throwable
