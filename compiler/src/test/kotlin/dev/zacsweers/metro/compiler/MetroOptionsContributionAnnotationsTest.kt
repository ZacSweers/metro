// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

class MetroOptionsContributionAnnotationsTest {
  @Test
  fun customClassContributionImpliesInjection() {
    val contributes = ClassId.fromString("test/ContributesMultibinding")
    val options = MetroOptions.buildOptions {
      contributesAsInject = true
      customContributesIntoSetAnnotations.add(contributes)
    }

    assertThat(options.injectLikeAnnotations).contains(contributes)
  }

  @Test
  fun customElementsIntoSetDoesNotImplyInjection() {
    val elements = ClassId.fromString("test/ElementsIntoSet")
    val options = MetroOptions.buildOptions {
      contributesAsInject = true
      customElementsIntoSetAnnotations.add(elements)
    }

    assertThat(options.injectLikeAnnotations).doesNotContain(elements)
  }

  @Test
  fun customIntoMapDoesNotImplyInjection() {
    val intoMap = ClassId.fromString("test/IntoMap")
    val options = MetroOptions.buildOptions {
      contributesAsInject = true
      customIntoMapAnnotations.add(intoMap)
    }

    assertThat(options.injectLikeAnnotations).doesNotContain(intoMap)
  }

  @Test
  fun customClassAliasesRemainDiscoverable() {
    val set = ClassId.fromString("test/CustomContributesIntoSet")
    val map = ClassId.fromString("test/PrioritizedMapContribution")
    val options = MetroOptions.buildOptions {
      applyRawOption("custom-elements-into-set", set.asString())
      applyRawOption("custom-into-map", map.asString())
    }

    assertThat(options.contributesIntoSetAnnotations).contains(set)
    assertThat(options.contributesIntoMapAnnotations).contains(map)
  }
}
