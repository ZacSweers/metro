// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.codeInsight.hints.codeVision.ModificationStampUtil
import com.intellij.openapi.components.service
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/** Covers the editor state that Metro's daemon restarts reset for inlay hints and code vision. */
class MetroDaemonRestartServiceTest : BasePlatformTestCase() {
  fun testRestartClearsCodeVisionStampForOpenEditors() {
    val file = myFixture.configureByText("Test.txt", "text")
    val editor = myFixture.editor
    ModificationStampUtil.putCurrentModificationStamp(editor, file)
    assertNotNull(ModificationStampUtil.getModificationStamp(editor))

    project.service<MetroDaemonRestartService>().requestRestart(inUnitTests = true)

    // An unchanged PSI modification count would otherwise skip the next code vision pass.
    assertNull(ModificationStampUtil.getModificationStamp(editor))
  }
}
