// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// FILE: JavaTarget.java
import dev.zacsweers.metro.Inject;

public class JavaTarget {
  @Inject public String value;
}

// FILE: JavaNoInjections.java
public class JavaNoInjections {
  public String value;
}

// FILE: main.kt
@DependencyGraph
interface AppGraph {
  @Provides fun provideString(): String = "Hello"

  fun <!MEMBERS_INJECT_ERROR!>inject<!>(target: JavaTarget)

  fun inject(target: JavaNoInjections)
}
