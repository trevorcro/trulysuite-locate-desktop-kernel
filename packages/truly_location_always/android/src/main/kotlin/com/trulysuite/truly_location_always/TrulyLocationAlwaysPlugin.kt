package com.trulysuite.truly_location_always

import io.flutter.embedding.engine.plugins.FlutterPlugin

/**
 * Nothing to do: truly_location_always is a plugin only so its manifest's
 * ACCESS_BACKGROUND_LOCATION reaches the app that depends on it. Asking is
 * geolocator's, from Dart (LocationAlways.ask).
 */
class TrulyLocationAlwaysPlugin : FlutterPlugin {
    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {}

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {}
}
