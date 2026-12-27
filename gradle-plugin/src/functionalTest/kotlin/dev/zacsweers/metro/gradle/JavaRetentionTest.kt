// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleBuilder.buildAndFail
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class JavaRetentionTest {
  @Test
  fun checksRetentionOfJavaQualifierInSameModule() {
    val project =
      object : MetroProject(multiplatform = false) {
          override fun sources() =
            listOf(source("@Inject class Consumer(@param:Selected val value: String)", "Consumer"))
        }
        .gradleProject
    val file = project.rootDir.resolve("src/main/java/test/Selected.java")
    file.parentFile.mkdirs()
    val annotation =
      """
      package test;
      import java.lang.annotation.Retention;
      import java.lang.annotation.RetentionPolicy;
      @dev.zacsweers.metro.Qualifier
      @Retention(RetentionPolicy.SOURCE)
      public @interface Selected {}
      """
        .trimIndent()
    file.writeText(annotation)
    val failure = buildAndFail(project.rootDir, ":compileKotlin")
    assertThat(failure.output).contains("'@Selected' has SOURCE retention")
    file.writeText(annotation.replace("SOURCE", "CLASS"))
    build(project.rootDir, ":compileKotlin")
  }
}
