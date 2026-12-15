import '../models/app_icons.dart';
import '../models/paged_messages_result.dart';
import '../services/cache.dart';

class CacheUtil {
  /// Cache string value to MMKV
  /// [key] key
  /// [value] The value of the string to cache
  static cacheString(String key, String value) async {
    await cacheEvent.invokeMethod("doMMKVEncodeString", {
      "key": key,
      "value": value,
    });
  }

  /// Cache Boolean value to MMKV
  /// [key] key
  /// [value] The boolean value to be cached
  static cacheBool(String key, bool value) async {
    await cacheEvent.invokeMethod("doMMKVEncodeBool", {
      "key": key,
      "value": value,
    });
  }

  /// Cache integer value to MMKV
  /// [key] key
  /// [value] The value of the integer to be cached
  static cacheInt(String key, int value) async {
    await cacheEvent.invokeMethod("doMMKVEncodeInt", {
      "key": key,
      "value": value,
    });
  }

  /// Cache double precision floating point values to MMKV
  /// [key] key
  /// [value] The double-precision floating-point value to cache
  static cacheDouble(String key, double value) async {
    await cacheEvent.invokeMethod("doMMKVEncodeDouble", {
      "key": key,
      "value": value,
    });
  }

  //Get string values from MMKV
  /// [key] key
  /// [defaultValue] The default value, returned when the key does not exist
  //Returns the corresponding string or default value
  static Future<String> getString(
    String key, {
    String defaultValue = "",
  }) async {
    return await cacheEvent.invokeMethod("doMMKVDecodeString", {
      "key": key,
      "defaultValue": defaultValue,
    });
  }

  /// Get the Boolean value from MMKV
  /// [key] key
  /// [defaultValue] The default value, returned when the key does not exist
  /// Returns the corresponding boollean or default value
  static Future<bool> getBool(String key, {bool defaultValue = false}) async {
    return await cacheEvent.invokeMethod("doMMKVDecodeBoole", {
      "key": key,
      "defaultValue": defaultValue,
    });
  }

  //Get integer values from MMKV
  /// [key] key
  /// [defaultValue] The default value, returned when the key does not exist
  /// Returns the corresponding integer or default value
  static Future<int> getInt(String key, {int defaultValue = 0}) async {
    final result = await cacheEvent.invokeMethod("doMMKVDecodeInt", {
      "key": key,
      "defaultValue": defaultValue,
    });
    if (result is int) {
      return result;
    }
    if (result is num) {
      return result.toInt();
    }
    return defaultValue;
  }

  /// Get double precision floating-point values from MMKV
  /// [key] key
  /// [defaultValue] The default value, returned when the key does not exist
  /// Returns the corresponding double precision floating-point value or default value
  static Future<String> getDouble(
    String key, {
    double defaultValue = 0.0,
  }) async {
    return await cacheEvent.invokeMethod("doMMKVDecodeDouble", {
      "key": key,
      "defaultValue": defaultValue,
    });
  }

  // AppIcons Related Methods
  static Future<AppIcons?> getAppIconByPackageName(String packageName) async {
    final Map<dynamic, dynamic>? result = await cacheEvent.invokeMethod(
      "getAppIconByPackageName",
      {"packageName": packageName},
    );
    return result != null ? AppIcons.fromMap(result) : null;
  }

  static Future<List<AppIcons>> getAppIconsByPackageNames(
    List<String> packageNames,
  ) async {
    final List<dynamic>? result = await cacheEvent.invokeMethod(
      "getAppIconsByPackageNames",
      {"packageNames": packageNames},
    );
    return result?.map((e) => AppIcons.fromMap(e)).toList() ?? [];
  }

  static Future<bool> insertAppIcon({
    required String appName,
    required String packageName,
    required String iconBase64,
    String iconPath = "",
  }) async {
    try {
      final result = await cacheEvent.invokeMethod("insertAppIcon", {
        "appName": appName,
        "packageName": packageName,
        "icon_base64": iconBase64,
        "icon_path": iconPath,
      });
      return result == true;
    } catch (e) {
      return false;
    }
  }

  // Message Related Methods
  static Future<int> insertMessage({
    required String messageId,
    required int type,
    required int user,
    required String content,
  }) async {
    return await cacheEvent.invokeMethod("insertMessage", {
      "messageId": messageId,
      "type": type,
      "user": user,
      "content": content,
    });
  }

  static Future<bool> updateMessage({
    required int id,
    required String messageId,
    required int type,
    required int user,
    required String content,
    required int createdAt,
  }) async {
    return await cacheEvent.invokeMethod("updateMessage", {
      "id": id,
      "messageId": messageId,
      "type": type,
      "user": user,
      "content": content,
      "createdAt": createdAt,
    });
  }

  static Future<Map<String, dynamic>?> getMessageById(int id) async {
    final dynamic result = await cacheEvent.invokeMethod("getMessageById", {
      "id": id,
    });
    if (result != null) {
      return result as Map<String, dynamic>;
    } else {
      return null;
    }
  }

  static Future<PagedMessagesResult> getMessagesByPage({
    required int page,
    required int pageSize,
  }) async {
    final Map<dynamic, dynamic> result = await cacheEvent.invokeMethod(
      "getMessagesByPage",
      {"page": page, "pageSize": pageSize},
    );
    return PagedMessagesResult.fromMap(result);
  }

  static Future<bool> deleteMessageById(int id) async {
    return await cacheEvent.invokeMethod("deleteMessageById", {"id": id});
  }

  static Future<bool> deleteAllMessages() async {
    return await cacheEvent.invokeMethod("deleteAllMessages");
  }
}
