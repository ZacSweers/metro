// MODULE: lib
// ENABLE_DAGGER_KSP
// DISABLE_METRO
// FILE: Service.java
package library;

import javax.inject.Inject;

public class Service {
  public final String message;

  public Service() {
    this("default");
  }

  @Inject Service(String message) {
    this.message = message;
  }
}

// MODULE: main(lib)
// ENABLE_DAGGER_INTEROP
// FILE: Main.kt
package client

import library.Service

// Extending Service doesn't give the nested graph access to its package-private constructor.
class Child : Service() {
  @DependencyGraph
  interface Graph {
    val service: Service

    @Provides fun message(): String = "OK"
  }
}

fun box(): String = createGraph<Child.Graph>().service.message
