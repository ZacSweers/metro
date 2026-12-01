/*
 * Copyright 2010-2022 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */
@file:Suppress("FunctionName", "DuplicatedCode")

package dev.zacsweers.metro.compiler.compat

import java.io.Serializable
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

public fun KotlinToolingVersion(kotlinVersionString: String): KotlinToolingVersion {
  val baseVersion = kotlinVersionString.split("-", limit = 2)[0]
  val classifier = kotlinVersionString.split("-", limit = 2).getOrNull(1)

  val baseVersionSplit = baseVersion.split(".")

  val majorVersion = baseVersionSplit[0].toIntOrNull()
  val minorVersion = baseVersionSplit.getOrNull(1)?.toIntOrNull()

  if (majorVersion == null || minorVersion == null) {
    throw IllegalArgumentException(
      "Invalid Kotlin version: $kotlinVersionString (Failed parsing major/minor version)"
    )
  }

  return KotlinToolingVersion(
    major = majorVersion,
    minor = minorVersion,
    patch = baseVersionSplit.getOrNull(2)?.toIntOrNull() ?: 0,
    classifier = classifier,
  )
}

internal fun KotlinToolingVersion(
  kotlinVersion: KotlinVersion,
  classifier: String? = null,
): KotlinToolingVersion {
  return KotlinToolingVersion(
    kotlinVersion.major,
    kotlinVersion.minor,
    kotlinVersion.patch,
    classifier,
  )
}

public typealias KotlinToolingVersion = KotlinToolingVersion

internal fun KotlinToolingVersion.toKotlinVersion(): KotlinVersion =
  KotlinVersion(major, minor, patch)

internal fun KotlinVersion.toKotlinToolingVersion(
  classifier: String? = null
): KotlinToolingVersion = KotlinToolingVersion(this, classifier)

internal val KotlinToolingVersion.isSnapshot: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.SNAPSHOT

internal val KotlinToolingVersion.isDev: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.DEV

internal val KotlinToolingVersion.isIdeBuild: Boolean
  get() = classifier?.startsWith("ij", ignoreCase = true) == true

internal fun KotlinToolingVersion.hasSameBaseVersionAs(other: KotlinToolingVersion): Boolean {
  return major == other.major && minor == other.minor && patch == other.patch
}

internal val KotlinToolingVersion.isMilestone: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.MILESTONE

internal val KotlinToolingVersion.isAlpha: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.ALPHA

internal val KotlinToolingVersion.isBeta: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.BETA

internal val KotlinToolingVersion.isRC: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.RC

internal val KotlinToolingVersion.isStable: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.STABLE

internal val KotlinToolingVersion.isPreRelease: Boolean
  get() = !isStable

internal val KotlinToolingVersion.buildNumber: Int?
  get() {
    val classifier = classifier
    if (classifier == null) return null

    /*
    Handle classifiers that only consist of version + build number. This is used for stable releases
    like:
    1.6.20-1
    1.6.20-22
    1.6.
     */
    val buildNumberOnlyClassifierRegex = Regex("\\d+")
    if (buildNumberOnlyClassifierRegex.matches(classifier)) {
      return classifier.toIntOrNull()
    }

    val classifierRegex = Regex("""(.+?)(\d*)?(-release)?-?(\d*)?""")
    val classifierMatch = classifierRegex.matchEntire(classifier) ?: return null
    return classifierMatch.groupValues.getOrNull(4)?.toIntOrNull()
  }

internal val KotlinToolingVersion.classifierNumber: Int?
  get() {
    val classifier = classifier
    if (classifier == null) return null

    /*
    dev builds allow additional wildcards in the version (like 1.6.20-dev-myWildcard21-510)
    In this case, 510 will be the buildNumber, but there is still no associated classifierNumber.
    In order to keep the regex below simple, we fast path out here, since we know that
    dev builds never carry classifier numbers
     */
    if (maturity == KotlinToolingVersion.Maturity.DEV) return null

    /*
    Classifiers with only a buildNumber assigned
     */
    val buildNumberOnlyClassifierRegex = Regex("\\d+")
    if (buildNumberOnlyClassifierRegex.matches(classifier)) {
      return null
    }

    val classifierRegex = Regex("""(.+?)(\d*)?(-release)?-?(\d*)?""")
    val classifierMatch = classifierRegex.matchEntire(classifier) ?: return null
    return classifierMatch.groupValues.getOrNull(2)?.toIntOrNull()
  }

internal operator fun String.compareTo(version: KotlinToolingVersion): Int {
  return KotlinToolingVersion(this).compareTo(version)
}

internal operator fun KotlinToolingVersion.compareTo(kotlinVersionString: String): Int {
  return this.compareTo(KotlinToolingVersion(kotlinVersionString))
}
