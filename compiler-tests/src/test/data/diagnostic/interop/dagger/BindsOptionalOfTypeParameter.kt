// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_DAGGER_INTEROP

import dagger.BindsOptionalOf
import java.util.Optional

@BindingContainer
interface Bindings {
  @BindsOptionalOf
  fun <T : Any> optional(): <!BINDS_OPTIONAL_OF_WARNING!>Optional<T><!>
}
