// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable

// @Inject alone allows composable functions.
@Inject
@Composable
fun title(): String = "Home"

@Inject
@Composable
@ContributesIntoMap(AppScope::class)
@StringKey("title")
fun <!FUNCTION_INJECT_ERROR!>homeTitle<!>(): String = title()

// A regular provider can return a composable lambda.
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey("content")
fun homeContent(): @Composable () -> Unit = {}
