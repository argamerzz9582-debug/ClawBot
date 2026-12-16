import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:ui/services/cache_service.dart';
import 'package:ui/widgets/image/cached_image.dart';

/// Image preheating cache management
/// Use MMKV to store URL list with support for TTL expiration mechanism
class ImagePrewarmCacheService {
  static const String _urlsCacheKey = 'image_prewarm_urls';
  static const String _timestampCacheKey = 'image_prewarm_timestamp';
  static const int _ttlMinutes = 10; // The cache is valid for 10 minutes.

  /// Get the cached list of URL
  //If the cache expires or does not exist, return null
  static Future<List<String>?> getCachedUrls() async {
    try {
      // Check the timestamp (using int storage)
      final timestamp = await CacheService.getInt(
        _timestampCacheKey,
        defaultValue: 0,
      );

      print('[ImagePrewarmCache] Cache timestamp: $timestamp');

      if (timestamp == 0) {
        return null;
      }

      // Check if it expires
      final cachedAt = DateTime.fromMillisecondsSinceEpoch(timestamp);
      final now = DateTime.now();
      if (now.difference(cachedAt).inMinutes >= _ttlMinutes) {
        // Cache is out of date
        return null;
      }

      // Returns the URL list of caches
      final urls = await CacheService.getStringList(
        _urlsCacheKey,
        defaultValue: [],
      );

      return urls.isNotEmpty ? urls : null;
    } catch (e) {
      print('[ImagePrewarmCache] Failed to read cache: $e');
      return null;
    }
  }

  /// Cache URL List
  static Future<void> cacheUrls(List<String> urls) async {
    try {
      await CacheService.setStringList(_urlsCacheKey, urls);
      await CacheService.setInt(
        _timestampCacheKey,
        DateTime.now().millisecondsSinceEpoch,
      );
      print(
        '[ImagePrewarmCache] Cached ${urls.length} URLs; timestamp updated to ${DateTime.now().millisecondsSinceEpoch}',
      );
    } catch (e) {
      print('[ImagePrewarmCache] Caching failed: $e');
    }
  }

  /// Clear the cache
  static Future<void> clearCache() async {
    try {
      await CacheService.setStringList(_urlsCacheKey, []);
      await CacheService.setInt(_timestampCacheKey, 0);
    } catch (e) {
      print('[ImagePrewarmCache] Failed to clear cache: $e');
    }
  }

  //Check if the cache is valid
  static Future<bool> isCacheValid() async {
    final urls = await getCachedUrls();
    return urls != null && urls.isNotEmpty;
  }
}

/// Preheat single images to memory cache
Future<void> prewarmImageToMemory(BuildContext context, String imageUrl) async {
  try {
    final imageProvider = CachedNetworkImageProvider(
      imageUrl,
      cacheManager: AppCacheManager.instance,
    );
    await precacheImage(imageProvider, context);
  } catch (e) {
    debugPrint('[ImagePrewarm] Prewarm failed: $imageUrl, error: $e');
  }
}

/// Batch preheating images to memory cache
Future<void> prewarmImagesToMemory(
  BuildContext context,
  List<String> imageUrls,
) async {
  const batchSize = 3;
  for (int i = 0; i < imageUrls.length; i += batchSize) {
    // Get pictures of the current batch
    var end = (i + batchSize < imageUrls.length)
        ? i + batchSize
        : imageUrls.length;
    var batch = imageUrls.sublist(i, end);

    // Wait for the current batch to be completed, and then start the next batch.
    await Future.wait(batch.map((url) => prewarmImageToMemory(context, url)));
  }
}

/// Suggestion icon preheating service
/// Use MMKV cache URL list, do not repeat the request API within 10 minutes
class SuggestionImagePrewarmService {
  static bool _isPrewarming = false;

  /// Preheating Suggestion icon
  /// [context] BuildContext
  /// [tag] Log tags for distinguishing the source of the call
  static Future<void> prewarm(
    BuildContext context, {
    String tag = 'Prewarm',
  }) async {
    // Prevent parallel calls
    if (_isPrewarming) return;
    _isPrewarming = true;

    try {
      final initStart = DateTime.now();
      List<String> iconUrls;

      // Try to get it from the cache first.
      final cachedUrls = await ImagePrewarmCacheService.getCachedUrls();
      if (cachedUrls != null && cachedUrls.isNotEmpty) {
        iconUrls = cachedUrls;
        print('[$tag] Using the cache of ${iconUrls.length} URL');
      } else {
        // Open source version does not pull the remote recommendation task icon
        iconUrls = const [];
      }

      if (iconUrls.isNotEmpty) {
        await prewarmImagesToMemory(context, iconUrls);
        print(
          '[$tag] Preheating ${iconUrls.length} Picture completed, time-consuming: ${DateTime.now().difference(initStart).inMilliseconds} ms',
        );
      }
    } catch (e) {
      print('[$tag] Preheating image failure: $e');
    } finally {
      _isPrewarming = false;
    }
  }
}
