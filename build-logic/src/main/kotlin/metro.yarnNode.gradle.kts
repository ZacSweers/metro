// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootExtension
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.js.npm.NpmExtension
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec

plugins.withType<YarnPlugin> {
  the<YarnRootEnvSpec>().apply {
    version.set("1.22.22")
    yarnLockAutoReplace.set(true)
    installationDirectory.set(projectDir)
    ignoreScripts.set(false)
  }
}

plugins.withType<NodeJsRootPlugin> {
  the<NodeJsEnvSpec>().version.set("24.4.1")
  val versions = the<NodeJsRootExtension>().versions
  val isRuntime = rootProject.name == "runtime"

  // Kotlin 2.3 pins older webpack tooling in the runtime build.
  if (isRuntime) {
    versions.webpack.version = "5.111.1"
    versions.webpackDevServer.version = "5.2.7"
  }

  // Karma and Kotlin's source map plugin must load the same webpack instance.
  val webpack = versions.webpack
  the<NpmExtension>().apply {
    override(webpack.name, webpack.version)
    // Karma and glob 7 still require minimatch 3's callable export.
    override("minimatch@>=9", "11.0.10")
    override("serialize-javascript", "7.1.3")

    if (isRuntime) {
      // SockJS still requires CommonJS support from uuid.
      override("uuid", "11.1.1")
      override("websocket-driver", "0.8.0")
    }
  }
}
