package com.trulysuite.truly_quiet_camera

import io.flutter.embedding.engine.plugins.FlutterPlugin

/**
 * Nothing to do: truly_quiet_camera is a plugin only so its manifest's
 * CAMERA permission reaches the app that depends on it. Taking the photo is
 * the camera plugin's, from Dart (QuietCamera.take).
 */
class TrulyQuietCameraPlugin : FlutterPlugin {
    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {}

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {}
}
