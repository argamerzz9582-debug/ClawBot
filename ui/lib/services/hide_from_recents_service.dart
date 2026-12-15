import 'package:flutter/services.dart';
import 'package:ui/services/storage_service.dart';

/// Backstage hidden services
/// Use to call native Android code to set whether the app is hidden from a recent task
class HideFromRecentsService {
  static const MethodChannel _channel = MethodChannel('hide_from_recents');

  //Sets if the app is hidden from a recent task
  static Future<bool> setExcludeFromRecents(bool exclude) async {
    try {
      final result = await _channel.invokeMethod<bool>(
        'setExcludeFromRecents',
        {'exclude': exclude},
      );

      if (result == true) {
        // Save to global settings at the same time after success
        await StorageService.setBool('hide_from_recents', exclude);
      }

      return result ?? false;
    } catch (e) {
      print('Set the background to hide failure: $e');
      return false;
    }
  }
}
