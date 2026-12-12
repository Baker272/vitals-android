package dev.baker272.vitals

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Application entry point. Hilt builds the dependency graph from here. */
@HiltAndroidApp
class VitalsApplication : Application()
