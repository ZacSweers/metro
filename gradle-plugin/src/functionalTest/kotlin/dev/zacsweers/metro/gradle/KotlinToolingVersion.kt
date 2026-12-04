/*
 * Copyright 2010-2022 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */
@file:Suppress("FunctionName", "DuplicatedCode")

package dev.zacsweers.metro.gradle

import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

fun KotlinToolingVersion(kotlinVersionString: String): KotlinToolingVersion {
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

fun KotlinToolingVersion(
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

typealias KotlinToolingVersion = KotlinToolingVersion

fun KotlinToolingVersion.toKotlinVersion(): KotlinVersion = KotlinVersion(major, minor, patch)

fun KotlinVersion.toKotlinToolingVersion(classifier: String? = null): KotlinToolingVersion =
  KotlinToolingVersion(this, classifier)

val KotlinToolingVersion.isSnapshot: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.SNAPSHOT

val KotlinToolingVersion.isDev: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.DEV

val KotlinToolingVersion.isMilestone: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.MILESTONE

val KotlinToolingVersion.isAlpha: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.ALPHA

val KotlinToolingVersion.isBeta: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.BETA

val KotlinToolingVersion.isRC: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.RC

val KotlinToolingVersion.isStable: Boolean
  get() = this.maturity == KotlinToolingVersion.Maturity.STABLE

val KotlinToolingVersion.isPreRelease: Boolean
  get() = !isStable

val KotlinToolingVersion.buildNumber: Int?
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

val KotlinToolingVersion.classifierNumber: Int?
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

operator fun String.compareTo(version: KotlinToolingVersion): Int {
  return KotlinToolingVersion(this).compareTo(version)
}

operator fun KotlinToolingVersion.compareTo(kotlinVersionString: String): Int {
  return this.compareTo(KotlinToolingVersion(kotlinVersionString))
}
