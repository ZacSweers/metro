// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@Qualifier annotation class Tagged(val tag: String = "default")

@DependencyGraph
interface <!DUPLICATE_BINDING!>AppGraph<!> {
  val text: CharSequence

  @Provides @Tagged fun provideText(): String = "text"

  @Binds val @receiver:Tagged String.bind: CharSequence

  @Provides fun provideOtherText(): CharSequence = "other"
}
