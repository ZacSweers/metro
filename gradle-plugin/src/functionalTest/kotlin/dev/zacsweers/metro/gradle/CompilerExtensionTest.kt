// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.AbstractGradleProject.Companion.PLUGIN_UNDER_TEST_VERSION
import com.autonomousapps.kit.GradleBuilder.build
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CompilerExtensionTest {
  @Test
  fun `a separately compiled plugin contributes a generic entry point`() {
    checkExtension(IrConsumerProject())
  }

  @Test
  fun `a separately compiled plugin exposes a generic entry point to source code`() {
    checkExtension(FirConsumerProject())
  }

  @Test
  fun `a separately compiled plugin generates a factory used by a graph`() {
    checkExtension(FactoryConsumerProject(), FactoryExtensionProject())
  }

  private fun checkExtension(
    consumer: AppProject,
    extension: ExtensionProject = EntryPointExtensionProject(),
  ) {
    val plugin = extension.gradleProject
    val services = plugin.rootDir.resolve("src/main/resources/META-INF/services")
    services.mkdirs()
    services
      .resolve("dev.zacsweers.metro.compiler.api.MetroCompilerExtension")
      .writeText("test.${extension.serviceName}\n")

    build(plugin.rootDir, ":jar")

    val project = consumer.gradleProject
    plugin.rootDir
      .resolve("build/libs/extension.jar")
      .copyTo(project.rootDir.resolve("extension.jar"))
    build(project.rootDir, ":compileKotlin")

    assertThat(project.invokeMain<String>(target = null)).isEqualTo("OK")
  }

  // Compile the extension against Metro's Kotlin metadata even when the app uses an older compiler.
  private abstract class ExtensionProject(
    val serviceName: String,
    private val compilerVersion: String = System.getProperty("metro.buildKotlinVersion"),
  ) : MetroProject(multiplatform = false, reportsEnabled = false, kotlinVersion = compilerVersion) {

    override fun StringBuilder.onBuildScript() {
      appendLine(
        """
        dependencies {
          compileOnly("dev.zacsweers.metro:compiler:$PLUGIN_UNDER_TEST_VERSION")
          compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:$compilerVersion")
        }
        tasks.jar { archiveFileName.set("extension.jar") }
        """
          .trimIndent(),
      )
    }
  }

  private class EntryPointExtensionProject : ExtensionProject("EntryPointExtension") {
    override fun sources() =
      listOf(
        source(
          """
        import dev.zacsweers.metro.compiler.api.*
        import org.jetbrains.kotlin.name.ClassId

        class EntryPointExtension : MetroCompilerExtension {
          override fun MetroExtensionRegistrar.register() {
            contribute(
              ClassId.fromString("test/Scope"),
              GraphContribution.Supertype(
                ClassId.fromString("test/EntryPoint"),
                typeArguments = listOf(TypeArgument.GraphParameter(0)),
              ),
            )
            contribute(
              ClassId.fromString("test/ChildScope"),
              GraphContribution.Supertype(
                ClassId.fromString("test/ChildEntryPoint"),
                replaces = listOf(ClassId.fromString("test/OldEntryPoint")),
              ),
            )
          }
        }
        """,
          includeDefaultImports = false,
        ),
      )
  }

  private class FactoryExtensionProject : ExtensionProject("FactoryExtension") {
    override fun sources() =
      listOf(
        source(
          """
        import dev.zacsweers.metro.compiler.api.*
        import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
        import dev.zacsweers.metro.compiler.compat.CompatContext
        import org.jetbrains.kotlin.GeneratedDeclarationKey
        import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
        import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
        import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
        import org.jetbrains.kotlin.fir.FirSession
        import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
        import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
        import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
        import org.jetbrains.kotlin.fir.types.constructClassLikeType
        import org.jetbrains.kotlin.ir.builders.*
        import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
        import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
        import org.jetbrains.kotlin.name.CallableId
        import org.jetbrains.kotlin.name.ClassId
        import org.jetbrains.kotlin.name.Name

        private val message = ClassId.fromString("test/Message")
        private val create = CallableId(ClassId.fromString("test/Message.Companion"), Name.identifier("create"))
        private object FactoryKey : GeneratedDeclarationKey()

        class FactoryExtension : MetroCompilerExtension {
          override fun MetroExtensionRegistrar.register() {
            firDeclarations { FactoryDeclaration(it, compatContext) }
            irBodies { FactoryBody(compatContext) }
          }
        }

        private class FactoryDeclaration(session: FirSession, private val compat: CompatContext) :
          MetroFirDeclarationGenerationExtension(session) {
          override fun getCallableNamesForClass(
            classSymbol: FirClassSymbol<*>,
            context: MemberGenerationContext,
          ): Set<Name> {
            return if (classSymbol.classId == create.classId) {
              setOf(create.callableName)
            } else {
              emptySet()
            }
          }

          override fun generateFunctions(
            callableId: CallableId,
            context: MemberGenerationContext?,
          ): List<FirNamedFunctionSymbol> {
            if (context == null || callableId != create) {
              return emptyList()
            }

            val function = with(compat) {
              createMemberFunction(context.owner, FactoryKey, create.callableName, message.constructClassLikeType())
            }
            return listOf(function.symbol as FirNamedFunctionSymbol)
          }
        }

        private class FactoryBody(private val compat: CompatContext) : IrGenerationExtension {
          @OptIn(UnsafeDuringIrConstructionAPI::class)
          override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
            val finder = with(compat) { pluginContext.finderForSourceCompat(moduleFragment.files.single()) }
            val function = finder.findFunctions(create).single()
            val constructor = finder.findConstructors(message).single()

            function.owner.body = DeclarationIrBuilder(pluginContext, function).irBlockBody {
              val instance = irCallConstructor(constructor, emptyList())
              instance.arguments[0] = irString("OK")
              +irReturn(instance)
            }
          }
        }
        """,
          includeDefaultImports = false,
        ),
      )
  }

  private abstract class AppProject : MetroProject(multiplatform = false, reportsEnabled = false) {
    override fun StringBuilder.onBuildScript() {
      appendLine(
        """
        dependencies {
          add("kotlinCompilerPluginClasspathMain", files("extension.jar"))
        }
        metro {
          keysPerGraphShard.set(1)
          compilerOptions.put("merged-supertype-chunk-size", "2")
        }
        """
          .trimIndent(),
      )
    }
  }

  private class FactoryConsumerProject : AppProject() {
    override fun sources() =
      listOf(
        source(
          """
        class Message(val text: String) {
          companion object
        }

        @DependencyGraph
        interface Graph {
          val message: Message

          @Provides fun provideMessage(): Message = Message.create()
        }

        fun main(): String = createGraph<Graph>().message.text
        """,
          "Main",
        ),
      )
  }

  private class FirConsumerProject : AppProject() {
    override fun sources() =
      listOf(
        source(
          """
        abstract class Scope

        interface EntryPoint<T> {
          val value: T
        }

        @DependencyGraph(Scope::class)
        interface Graph<T> {
          @DependencyGraph.Factory
          fun interface Factory {
            fun create(@Provides value: String): Graph<String>
          }
        }

        fun main(): String {
          val entry: EntryPoint<String> = createGraphFactory<Graph.Factory>().create("OK")
          return entry.value
        }
        """,
          "Main",
        ),
      )
  }

  private class IrConsumerProject : AppProject() {
    override fun sources() =
      listOf(
        source(
          """
        abstract class Scope
        abstract class ChildScope

        @SingleIn(Scope::class) @Inject class User
        @SingleIn(Scope::class) @Inject class Session(val user: User)

        interface EntryPoint<T> {
          val value: T
        }

        @ContributesTo(Scope::class) interface Users { val user: User }
        @ContributesTo(Scope::class) interface Sessions { val session: Session }

        @ContributesTo(ChildScope::class) interface OldEntryPoint { val missing: Int }
        interface ChildEntryPoint { val session: Session }

        @GraphExtension(ChildScope::class)
        interface Child

        @OptIn(ExperimentalMetroApi::class, DelicateMetroApi::class)
        @MergeContributionsInIr
        @DependencyGraph(Scope::class)
        interface Graph<T> {
          val child: Child

          @DependencyGraph.Factory
          fun interface Factory {
            fun create(@Provides value: String): Graph<String>
          }
        }

        fun main(): String {
          val graph = createGraphFactory<Graph.Factory>().create("OK")
          val session = (graph as Sessions).session
          check(session === (graph.child as ChildEntryPoint).session)
          check(session.user === (graph as Users).user)
          return (graph as EntryPoint<*>).value as String
        }
        """,
          "Main",
        ),
      )
  }
}
