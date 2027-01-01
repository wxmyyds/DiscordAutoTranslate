# LSPosed 从 META-INF/xposed/java_init.list 读取入口类名并调用公开无参构造。
-keep,allowoptimization public class io.github.wxmyyds.discordautotranslate.ModuleEntry extends io.github.libxposed.api.XposedModule {
    public <init>();
}
