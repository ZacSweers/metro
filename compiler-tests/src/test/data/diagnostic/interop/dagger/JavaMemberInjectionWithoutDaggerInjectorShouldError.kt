// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// ENABLE_DAGGER_INTEROP

// FILE: JavaTarget.java
import javax.inject.Inject;

public class JavaTarget {
  @Inject public String value;
}

// FILE: main.kt
import dagger.Component
import dagger.Module
import dagger.Provides

@Module
class StringModule {
  @Provides fun provideString(): String = "Hello"
}

@Component(modules = [StringModule::class])
interface AppComponent {
  fun <!MEMBERS_INJECT_ERROR!>inject<!>(target: JavaTarget)
}
