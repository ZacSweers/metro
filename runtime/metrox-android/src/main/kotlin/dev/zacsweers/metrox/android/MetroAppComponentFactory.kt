// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metrox.android

import android.app.Activity
import android.app.Application
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.Intent
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.core.app.AppComponentFactory
import kotlin.reflect.KClass

/**
 * An [AppComponentFactory] that uses Metro for constructor injection of [Activity], [Service],
 * [ContentProvider], and [BroadcastReceiver].
 *
 * If you have minSdk < 28, you can fall back to using member injection on Activities or (better)
 * use an architecture that abstracts the Android framework components away.
 */
@RequiresApi(28)
@Keep
public open class MetroAppComponentFactory : AppComponentFactory() {

  private inline fun <reified T : Any> getInstance(
    cl: ClassLoader,
    className: String,
    providers: Map<KClass<out T>, () -> T>,
  ): T? {
    val clazz = Class.forName(className, false, cl).asSubclass(T::class.java)
    val modelProvider = providers[clazz.kotlin] ?: return null
    return modelProvider()
  }

  override fun instantiateActivityCompat(
    cl: ClassLoader,
    className: String,
    intent: Intent?,
  ): Activity {
    val bindings = appComponentFactoryBindingsOrNull()
    val activity = bindings?.let { getInstance(cl, className, it.activityProviders) }
    return activity ?: super.instantiateActivityCompat(cl, className, intent)
  }

  override fun instantiateApplicationCompat(cl: ClassLoader, className: String): Application {
    val app = super.instantiateApplicationCompat(cl, className)
    // Android creates a plain Application when it starts the app for a full backup or restore.
    metroApplication = app as? MetroApplication
    return app
  }

  override fun instantiateProviderCompat(cl: ClassLoader, className: String): ContentProvider {
    val bindings = appComponentFactoryBindingsOrNull()
    val provider = bindings?.let { getInstance(cl, className, it.providerProviders) }
    return provider ?: super.instantiateProviderCompat(cl, className)
  }

  override fun instantiateReceiverCompat(
    cl: ClassLoader,
    className: String,
    intent: Intent?,
  ): BroadcastReceiver {
    val bindings = appComponentFactoryBindingsOrNull()
    val receiver = bindings?.let { getInstance(cl, className, it.receiverProviders) }
    return receiver ?: super.instantiateReceiverCompat(cl, className, intent)
  }

  override fun instantiateServiceCompat(
    cl: ClassLoader,
    className: String,
    intent: Intent?,
  ): Service {
    val bindings = appComponentFactoryBindingsOrNull()
    val service = bindings?.let { getInstance(cl, className, it.serviceProviders) }
    return service ?: super.instantiateServiceCompat(cl, className, intent)
  }

  private fun appComponentFactoryBindingsOrNull(): MetroAppComponentProviders? {
    return try {
      appComponentFactoryBindings
    } catch (_: UninitializedPropertyAccessException) {
      // ContentProviders can be instantiated before Application.onCreate().
      null
    }
  }

  // AppComponentFactory can be created multiple times
  internal companion object {
    private var metroApplication: MetroApplication? = null

    private val appComponentFactoryBindings: MetroAppComponentProviders?
      get() = metroApplication?.appComponentProviders
  }
}
