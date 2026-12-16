import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

//Overlay services for communicating with native OverlayChannel
///!! Not used yet!!
class OverlayService {
  static const MethodChannel _channel = MethodChannel(
    'com.clawbot.ai/overlay',
  );

  /// Display message prompt (shand in MessageView)
  /// [message] The content of the message to be displayed
  static Future<bool> showMessage(String message) async {
    try {
      final result = await _channel.invokeMethod('showMessage', {
        'message': message,
      });
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Showing a failed message: ${e.message}');
      }
      return false;
    }
  }

  static Future<bool> setPetOverlayImagePath(
    String path, {
    String selectedId = '',
  }) async {
    try {
      final result = await _channel.invokeMethod<bool>(
        'setPetOverlayImagePath',
        {'path': path, 'selectedId': selectedId},
      );
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to set pet overlay image: ${e.message}');
      }
      return false;
    }
  }

  static Future<bool> showPetOverlay() async {
    try {
      final result = await _channel.invokeMethod<bool>('showPetOverlay');
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to show pet overlay: ${e.message}');
      }
      return false;
    }
  }

  static Future<bool> playPetAction(String action, {bool loop = true}) async {
    try {
      final result = await _channel.invokeMethod<bool>('playPetAction', {
        'action': action,
        'loop': loop,
      });
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to play pet action: ${e.message}');
      }
      return false;
    }
  }

  static Future<bool> hidePetOverlay() async {
    try {
      final result = await _channel.invokeMethod<bool>('hidePetOverlay');
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to hide pet overlay: ${e.message}');
      }
      return false;
    }
  }

  static Future<bool> isPetOverlayShowing() async {
    try {
      final result = await _channel.invokeMethod<bool>('isPetOverlayShowing');
      return result == true;
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to query pet overlay state: ${e.message}');
      }
      return false;
    }
  }

  static Future<Map<String, dynamic>> getPetOverlayState() async {
    try {
      final result = await _channel.invokeMethod<Map<dynamic, dynamic>>(
        'getPetOverlayState',
      );
      return Map<String, dynamic>.from(result ?? const {});
    } on PlatformException catch (e) {
      if (kDebugMode) {
        print('Failed to get pet overlay state: ${e.message}');
      }
      return const {};
    }
  }
}
