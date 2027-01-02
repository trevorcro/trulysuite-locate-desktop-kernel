package com.trulysuite.truly_quiet_mic

import io.flutter.embedding.engine.plugins.FlutterPlugin

/**
 * Nothing to do: truly_quiet_mic is a plugin only so its manifest's
 * RECORD_AUDIO permission reaches the app that depends on it. Recording the
 * clip is the record plugin's, from Dart (QuietMic.recordChunk).
 */
class TrulyQuietMicPlugin : FlutterPlugin {
    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {}

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {}
}
