# Only opt-in phase runs add these entry points to the default rules.
-include proguard-rules.pro

# The harness consumes both collections outside the optimized jar.
-keep class dev.zacsweers.metro.benchmark.app.component.AppComponentKt {
    public static *** createStartupGraph(java.lang.Object);
    public static *** resolveStartupPlugins(...);
    public static *** resolveStartupInitializers(...);
}

# Only the public phase entry points cross the boundary between R8 and JMH.
-keep,includedescriptorclasses class dev.zacsweers.metro.benchmark.app.component.StartupGraphsKt {
    public static *** createScalarGraph();
    public static *** createProviderGraph();
    public static *** createMapGraph();
    public static *** providerEntries(...);
    public static *** createExtensionParent();
}
-keep,includedescriptorclasses interface dev.zacsweers.metro.benchmark.app.component.ScalarGraph {
    public *** getRoot();
}
-keep interface dev.zacsweers.metro.benchmark.app.component.ProviderGraph {
    public *** getRoot();
}
-keep interface dev.zacsweers.metro.benchmark.app.component.LaterEntries {
    public *** getLater*();
}
-keep interface dev.zacsweers.metro.benchmark.app.component.ChildGraph$Factory {
    public *** createChild();
}
-keep interface dev.zacsweers.metro.benchmark.app.component.ChildGraph {
    public *** getRoot();
}
-keep class dev.zacsweers.metro.benchmark.app.component.StartupNode {
    public *** getLeft();
    public *** getRight();
}
-keep interface kotlin.jvm.functions.Function0 {
    public *** invoke();
}
-keep class kotlin.jvm.internal.Intrinsics {
    public static void throwUninitializedPropertyAccessException(java.lang.String);
}
