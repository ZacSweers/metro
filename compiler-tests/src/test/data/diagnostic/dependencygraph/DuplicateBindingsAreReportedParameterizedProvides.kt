// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Providers with parameters render on one line, and the underline lands under the return type
// even when a parameter has the same type name.

package test

@DependencyGraph
interface <!DUPLICATE_BINDING!>ExampleGraph<!> {
  val greeting: Greeting

  @Provides fun provideLabel(): Label = Label()

  @Provides fun provideCount(): Int = 1

  @Provides @Named("raw") fun provideRawGreeting(): Greeting = Greeting()

  @Provides fun provideGreeting(label: Label, count: Int): Greeting = Greeting()

  @Provides fun provideOtherGreeting(@Named("raw") greeting: Greeting): Greeting = greeting
}

class Label

class Greeting
