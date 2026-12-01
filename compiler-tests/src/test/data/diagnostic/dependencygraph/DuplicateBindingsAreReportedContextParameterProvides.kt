// LANGUAGE: +ContextParameters
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Context parameters render after annotations and before `fun` or `val`.

package test

@DependencyGraph
interface <!DUPLICATE_BINDING!>ExampleGraph<!> {
  val greeting: Greeting

  @Provides fun provideLabel(): Label = Label()

  @Provides fun provideCount(): Int = 1

  @Provides fun provideGreeting(label: Label, count: Int): Greeting = Greeting()

  @Provides
  context(label: Label)
  fun provideOtherGreeting(count: Int): Greeting = Greeting()

  @get:Provides
  context(label: Label)
  val propertyGreeting: Greeting
    get() = Greeting()
}

class Label

class Greeting
