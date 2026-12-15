import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:flutter_cache_manager/flutter_cache_manager.dart';

//Cache duration: 30 days
//Maximum number of caches: 300
class AppCacheManager {
  static const key = 'appCachedImageData';
  
  static CacheManager instance = CacheManager(
    Config(
      key,
      stalePeriod: const Duration(days: 30),
      maxNrOfCacheObjects: 300,
    ),
  );
}

class CachedImage extends StatelessWidget {
  //Photo by URL
  final String imageUrl;
  
  /// Image width
  final double? width;
  
  /// Photo height
  final double? height;
  
  /// Picture Filling Mode
  final BoxFit? fit;
  
  /// Rounded
  final BorderRadius? borderRadius;
  
  /// The place-holder component at the time of loading
  final Widget? placeholder;
  
  /// Components when loading failure
  final Widget? errorWidget;

  const CachedImage({
    super.key,
    required this.imageUrl,
    this.width,
    this.height,
    this.fit,
    this.borderRadius,
    this.placeholder,
    this.errorWidget,
  });

  @override
  Widget build(BuildContext context) {
    Widget image = CachedNetworkImage(
      imageUrl: imageUrl,
      width: width,
      height: height,
      fit: fit ?? BoxFit.cover,
      cacheManager: AppCacheManager.instance,
      placeholder: placeholder != null
          ? (context, url) => placeholder!
          : null,
      errorWidget: errorWidget != null
          ? (context, url, error) => errorWidget!
          : (context, url, error) => SizedBox(
              width: width,
              height: height,
            ),
    );

    if (borderRadius != null) {
      image = ClipRRect(
        borderRadius: borderRadius!,
        child: image,
      );
    }

    return image;
  }
}

/// Get a network image with cache ImageProvider
//Using AppCacheManager for Cache Management
CachedNetworkImageProvider getCachedNetworkImageProvider(String imageUrl) {
  return CachedNetworkImageProvider(
    imageUrl,
    cacheManager: AppCacheManager.instance,
  );
}

