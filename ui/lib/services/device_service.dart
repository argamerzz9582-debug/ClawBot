import 'package:flutter/services.dart';

/// Equipment Information Services
class DeviceService {
  static const MethodChannel _methodChannel = MethodChannel('device_info');

  //Get Android devices ID
  static Future<String?> getAndroidId() async {
    try {
      final String? androidId = await _methodChannel.invokeMethod('getAndroidId');
      return androidId;
    } on PlatformException catch (e) {
      print('Get Android IDFailure: ${e.message}');
      return null;
    } catch (e) {
      print('An unknown error occurred when you obtained Android ID: $e');
      return null;
    }
  }

  /// Obtaining equipment information
  static Future<Map<String, dynamic>?> getDeviceInfo() async {
    try {
      final result = await _methodChannel.invokeMethod('getDeviceInfo');
      return _mapFromResult(result);
    } on PlatformException catch (e) {
      print('Failed access to device information: ${e.message}');
      return null;
    } catch (e) {
      print('An unknown error occurred when obtaining device information: $e');
      return null;
    }
  }

  /// Get the device IP address
  static Future<String?> getIpAddress() async {
    try {
      final String? ipAddress = await _methodChannel.invokeMethod('getIpAddress');
      return ipAddress;
    } on PlatformException catch (e) {
      print('Failed IP address: ${e.message}');
      return null;
    } catch (e) {
      print('An unknown error occurred when obtaining the IP address: $e');
      return null;
    }
  }

  /// Get application version information (version number, platform type)
  static Future<Map<String, dynamic>?> getAppVersion() async {
    try {
      final result = await _methodChannel.invokeMethod('getAppVersion');
      if (result == null) {
        return null;
      }
      return Map<String, dynamic>.from(result);
    } on PlatformException catch (e) {
      print('Get the application version failed: ${e.message}');
      return null;
    } catch (e) {
      print('An unknown error occurred while obtaining the application version: $e');
      return null;
    }
  }

  /// The dynamic result returned from the platform call is normalized to Map<String, dynamic>
  static Map<String, dynamic>? _mapFromResult(dynamic result) {
    if (result == null) return null;
    if (result is Map) {
      try {
        return result.map((key, value) => MapEntry(key?.toString() ?? '', value));
      } catch (e) {
        print('Unable to convert results to Map<String, dynamic>: $e');
        return null;
      }
    }
    return null;
  }
}
