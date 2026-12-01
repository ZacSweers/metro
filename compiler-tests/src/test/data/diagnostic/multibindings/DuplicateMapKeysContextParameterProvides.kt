// LANGUAGE: +ContextParameters
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Context parameters render on their own line after multi-line annotations.

@DependencyGraph(AppScope::class)
interface AppGraph {
  val <!DUPLICATE_MAP_KEY!>multibindings<!>: Map<String, String>

  @Provides fun provideLabel(): Label = Label()
}

@BindingContainer
@ContributesTo(AppScope::class)
object Providers {
  @Provides
  @IntoMap
  @StringKey("key")
  context(label: Label)
  fun provideFirst(): String = "first"

  @Provides
  @IntoMap
  @StringKey("key")
  context(label: Label)
  fun provideSecond(suffix: Int): String = "second$suffix"

  @Provides fun provideSuffix(): Int = 2
}

class Label
