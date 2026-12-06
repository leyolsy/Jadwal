package com.example.jadwal.ui.nav

/**
 * String routes for the six real destinations in the source app. Deep links are
 * not destinations (plan D4); they are delivered through `DeeplinkBus`.
 *
 * The `JadwalNavHost` graph is assembled where the screens exist (7.0 and 8.0).
 */
object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val EDIT = "edit"
    const val MISC = "misc"
    const val TIMINGS = "timings"
    const val LIBRARY = "library"
}

/** SavedStateHandle keys for the two screens that return a result. */
object NavResults {
    const val EDIT_SAVED = "edit_saved"
}
