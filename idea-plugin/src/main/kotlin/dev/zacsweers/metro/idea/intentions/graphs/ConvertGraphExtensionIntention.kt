// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.intentions.graphs

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.Presentation
import com.intellij.modcommand.PsiBasedModCommandAction
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import dev.zacsweers.metro.idea.intentions.injection.isInjectionSourceFile
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassBody
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtFile

/**
 * Turns a `@GraphExtension` into a standalone `@DependencyGraph` that includes the dependencies
 * interface from the graph dependencies Gradle task. It's offered only after that interface exists.
 *
 * The rewrite covers the extension, its factory, and the parent graphs that create it. Creation
 * call sites are left alone. They become compile errors that point at each place to update.
 */
class ConvertGraphExtensionIntention : PsiBasedModCommandAction<KtClass>(KtClass::class.java) {
  override fun getFamilyName(): String = "Convert graph extension to standalone graph"

  override fun isFileAllowed(file: PsiFile): Boolean {
    return file is KtFile && isInjectionSourceFile(file)
  }

  override fun stopSearchAt(element: PsiElement, context: ActionContext): Boolean {
    return element is KtBlockExpression || element is KtClassBody || element is KtClassOrObject
  }

  override fun getPresentation(context: ActionContext, element: KtClass): Presentation? {
    // Parent graphs are only searched when the user applies the action.
    if (graphExtensionConversionTarget(element) == null) {
      return null
    }

    return Presentation.of(familyName)
  }

  override fun perform(context: ActionContext, element: KtClass): ModCommand {
    val plan = graphExtensionConversionPlan(element)
    if (plan == null) {
      return ModCommand.nop()
    }

    return ModCommand.psiUpdate(context) { updater -> plan.apply(updater) }
  }
}
