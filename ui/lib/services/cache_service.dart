import 'dart:convert';

import '../utils/cache_util.dart';

/// MMKV Cache Unified Management Class
//The OSS version uses a unified global cache and no longer distinguishes between logged-in user scopes.
class CacheService {
  // ==================== String Type ====================

  /// Cache String value to MMKV
  /// [key] Cache key
  /// [value] The value to be cached
  static Future<void> setString(String key, String value) async {
    await CacheUtil.cacheString(key, value);
  }

  /// Read String values from MMKV
  /// [key] Cache key
  /// [defaultValue] The default value, returned when the key does not exist
  static Future<String> getString(
    String key, {
    String defaultValue = "",
  }) async {
    return await CacheUtil.getString(key, defaultValue: defaultValue);
  }

  // ==================== bool type ====================

  /// Cache bool value to MMKV
  static Future<void> setBool(String key, bool value) async {
    await CacheUtil.cacheBool(key, value);
  }

  //Read bool values from MMKV
  static Future<bool> getBool(String key, {bool defaultValue = false}) async {
    return await CacheUtil.getBool(key, defaultValue: defaultValue);
  }

  // ==================== int Type ====================

  /// Cache int value to MMKV
  static Future<void> setInt(String key, int value) async {
    await CacheUtil.cacheInt(key, value);
  }

  //Read the int value from MMKV
  static Future<int> getInt(String key, {int defaultValue = 0}) async {
    return await CacheUtil.getInt(key, defaultValue: defaultValue);
  }

  // ==================== double type ====================

  /// Cache double value to MMKV
  static Future<void> setDouble(String key, double value) async {
    await CacheUtil.cacheDouble(key, value);
  }

  //Read double values from MMKV
  static Future<double> getDouble(
    String key, {
    double defaultValue = 0.0,
  }) async {
    final result = await CacheUtil.getDouble(key, defaultValue: defaultValue);
    // CacheUtil.getDouble Returns String, needs to convert
    return double.tryParse(result) ?? defaultValue;
  }

  // ==================== `List<String>` Type =======================================================

  /// Cache `List<String>` value to MMKV (stored in JSON format)
  static Future<void> setStringList(String key, List<String> value) async {
    final jsonString = jsonEncode(value);
    await CacheUtil.cacheString(key, jsonString);
  }

  /// Read the value from MMKV `List<String>`
  static Future<List<String>> getStringList(
    String key, {
    List<String> defaultValue = const [],
  }) async {
    final result = await CacheUtil.getString(key, defaultValue: "");
    if (result.isEmpty) {
      return defaultValue;
    }
    try {
      final decoded = jsonDecode(result);
      if (decoded is List) {
        return List<String>.from(decoded);
      }
      return defaultValue;
    } catch (e) {
      print('CacheService: getStringList parses JSON failure - $e');
      return defaultValue;
    }
  }

  // ==================== JSON Object =======================================================================================

  /// Cache JSON object to MMKV (automatic serialization into strings)
  /// [key] Cache key
  /// [value] To cache an object, you need to implement the toJson() method or Map/List
  static Future<void> setJson(String key, dynamic value) async {
    try {
      String jsonString;
      if (value is Map || value is List) {
        jsonString = jsonEncode(value);
      } else if (value is String) {
        jsonString = value;
      } else {
        jsonString = jsonEncode(value);
      }
      await setString(key, jsonString);
    } catch (e) {
      print('CacheService: setJson failure - $e');
    }
  }

  /// Read JSON object from MMKV (automatic de-sequentialization)
  /// [key] Cache key
  /// [fromJson] Optional deserialization function for converting Map to specific objects
  ///
  /// Use examples:
  /// ```dart
  /// // Read the data as a map
  /// final map = CacheService.getJson('user_data');
  ///
  /// // Read the data for specific objects
  /// final settings = CacheService.getJson(
  ///   'settings',
  ///   fromJson: (json) => Settings.fromJson(json),
  /// );
  /// ```
  static Future<T?> getJson<T>(
    String key, {
    T Function(Map<String, dynamic>)? fromJson,
  }) async {
    try {
      final jsonString = await getString(key);
      if (jsonString.isEmpty) {
        return null;
      }

      final decoded = jsonDecode(jsonString);

      if (fromJson != null && decoded is Map<String, dynamic>) {
        return fromJson(decoded);
      }

      return decoded as T?;
    } catch (e) {
      print('CacheService: getJson failure - $e');
      return null;
    }
  }

  // ==================== Convenient method ====================

  //Incremental integer value
  /// [key] Cache key
  /// [increment] Incremented value, defaulted to 1
  //Returns the incremented value
  static Future<int> incrementInt(String key, {int increment = 1}) async {
    final currentValue = await getInt(key, defaultValue: 0);
    final newValue = currentValue + increment;
    await setInt(key, newValue);
    return newValue;
  }

  /// Switching Boolean values
  /// [key] Cache key
  //Returns the value after the switch
  static Future<bool> toggleBool(String key) async {
    final currentValue = await getBool(key, defaultValue: false);
    final newValue = !currentValue;
    await setBool(key, newValue);
    return newValue;
  }

  /// Add to list of strings (if not)
  /// [key] Cache key
  /// [value] to add
  static Future<void> addToStringList(String key, String value) async {
    final list = await getStringList(key, defaultValue: []);
    if (!list.contains(value)) {
      list.add(value);
      await setStringList(key, list);
    }
  }

  //Removed from the list of strings
  /// [key] Cache key
  /// [value] The value to be removed
  static Future<void> removeFromStringList(String key, String value) async {
    final list = await getStringList(key, defaultValue: []);
    if (list.contains(value)) {
      list.remove(value);
      await setStringList(key, list);
    }
  }
}
