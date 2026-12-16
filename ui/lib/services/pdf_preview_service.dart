import 'package:flutter/services.dart';

class ClawBotPdfPageInfo {
  final int width;
  final int height;

  const ClawBotPdfPageInfo({required this.width, required this.height});

  double get aspectRatio {
    if (width <= 0 || height <= 0) {
      return 1 / 1.414;
    }
    return width / height;
  }

  factory ClawBotPdfPageInfo.fromMap(Map<dynamic, dynamic> map) {
    return ClawBotPdfPageInfo(
      width: (map['width'] as num?)?.toInt() ?? 1,
      height: (map['height'] as num?)?.toInt() ?? 1,
    );
  }
}

class ClawBotPdfDocumentInfo {
  final int pageCount;
  final List<ClawBotPdfPageInfo> pages;

  const ClawBotPdfDocumentInfo({required this.pageCount, required this.pages});

  factory ClawBotPdfDocumentInfo.fromMap(Map<dynamic, dynamic> map) {
    final pages = ((map['pages'] as List?) ?? const [])
        .whereType<Map>()
        .map(ClawBotPdfPageInfo.fromMap)
        .toList();
    return ClawBotPdfDocumentInfo(
      pageCount: (map['pageCount'] as num?)?.toInt() ?? pages.length,
      pages: pages,
    );
  }
}

class ClawBotPdfPreviewService {
  static const MethodChannel _channel = MethodChannel(
    'com.clawbot.ai/pdf_preview',
  );

  static final Map<String, Future<ClawBotPdfDocumentInfo>> _infoCache =
      <String, Future<ClawBotPdfDocumentInfo>>{};

  static Future<ClawBotPdfDocumentInfo> getDocumentInfo(String path) {
    final key = path.trim();
    return _infoCache.putIfAbsent(key, () async {
      final result = await _channel.invokeMethod<Map<dynamic, dynamic>>(
        'getPdfInfo',
        <String, dynamic>{'path': key},
      );
      if (result == null) {
        throw StateError('PDF information is empty.');
      }
      return ClawBotPdfDocumentInfo.fromMap(result);
    });
  }

  static Future<Uint8List> renderPage({
    required String path,
    required int pageIndex,
    required int targetWidthPx,
  }) async {
    final result = await _channel.invokeMethod<Uint8List>(
      'renderPdfPage',
      <String, dynamic>{
        'path': path.trim(),
        'pageIndex': pageIndex,
        'targetWidthPx': targetWidthPx,
      },
    );
    if (result == null || result.isEmpty) {
      throw StateError('PDF page rendering results are empty');
    }
    return result;
  }

  static void clearCache() {
    _infoCache.clear();
  }
}
