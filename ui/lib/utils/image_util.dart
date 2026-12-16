import 'dart:io';
import 'dart:convert';
import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'package:ui/models/app_icons.dart';
import 'package:ui/utils/cache_util.dart';


class ImageUtil {
    /// Build image components that support local file paths and asset resources
  static Image buildImage(String imagePath, {double? width, BoxFit fit = BoxFit.cover}) {
    return isLocalFilePath(imagePath)
            ? Image.file(
                File(imagePath),
                width: width,
                fit: fit,
                errorBuilder: (context, error, stackTrace) {
                  return Container(
                    color: Colors.grey.withOpacity(0.3),
                    child: Icon(
                      Icons.image,
                      color: Colors.grey.shade600,
                      size: 32,
                    ),
                  );
                },
              )
            : Image.asset(
                imagePath,
                width: width,
                fit: fit,
                errorBuilder: (context, error, stackTrace) {
                  return Container(
                    color: Colors.grey.withOpacity(0.3),
                    child: Icon(
                      Icons.image,
                      color: Colors.grey.shade600,
                      size: 32,
                    ),
                  );
                },

    );
  }    

  static ImageProvider buildImageProvider(String imagePath) {
    return isLocalFilePath(imagePath)
        ? FileImage(File(imagePath))
        : AssetImage(imagePath);
  }

  /// Determine whether it is a local file path
  static bool isLocalFilePath(String path) {
    return path.startsWith('/') || path.startsWith('file://');
  }

  /// Batch acquisition app icons
  /// 
  /// [packageNames] Application package name collection
  /// [context] BuildContext for pre-cache icons
  /// 
  /// Returns Map< package name, ImageProvider? >
  static Future<Map<String, ImageProvider?>> batchLoadAppIcons(
    Set<String> packageNames,
    BuildContext context,
  ) async {
    final Map<String, ImageProvider?> iconProviders = {};

    try {
      // Batch access to all icon data to improve performance
      final appIcons = await CacheUtil.getAppIconsByPackageNames(packageNames.toList());
      
      // Convert the acquired icon to a Map for quick find
      final Map<String, AppIcons> iconMap = {
        for (var icon in appIcons) icon.packageName: icon
      };

      for (final pkg in packageNames) {
        final raw = iconMap[pkg];
        
        // Priority use of icon_path
        final iconPath = raw?.icon_path;
        if (iconPath != null && iconPath.isNotEmpty) {
          iconProviders[pkg] = buildImageProvider(iconPath);
          continue;
        }

        // Second, use icon_base64
        final iconBase64 = raw?.icon_base64;
        if (iconBase64 != null && iconBase64.isNotEmpty) {
          final bytes = _getBytesFromBase64(iconBase64);
          if (bytes.isNotEmpty) {
            iconProviders[pkg] = MemoryImage(bytes) as ImageProvider;
            continue;
          }
        }
        
        iconProviders[pkg] = null;
      }
    } catch (e) {
      print('Batch acquisition application icon failure: $e');
      // When an error occurs, make sure that all package names have a corresponding null value
      for (final pkg in packageNames) {
        iconProviders[pkg] ??= null;
      }
    }

    // Precached icon
    if (context.mounted) {
      for (final entry in iconProviders.entries) {
        final provider = entry.value;
        if (provider != null) {
          try {
            await precacheImage(provider, context);
          } catch (e) {
            print('Precache icon failure (${entry.key}): $e');
          }
        }
      }
    }

    return iconProviders;
  }

  /// Decoded from base64 string to byte array
  static Uint8List _getBytesFromBase64(String base64String) {
    // Remove possible prefixes (e.g. data:image/png; base64,)
    String cleaned = base64String;
    if (base64String.contains(',')) {
      cleaned = base64String.split(',').last;
    }
    try {
      return base64Decode(cleaned);
    } catch (e) {
      print('Base64 Decoding Failed: $e');
      // Returns an empty byte array as a downgrade scheme
      return Uint8List(0);
    }
  }
}