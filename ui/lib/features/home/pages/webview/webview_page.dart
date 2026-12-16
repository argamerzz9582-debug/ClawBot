import 'dart:async';
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:dio/dio.dart';
import 'package:gal/gal.dart';
import 'package:path_provider/path_provider.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';
import 'package:ui/utils/ui.dart';
import 'package:ui/widgets/common_app_bar.dart';
import 'package:webview_flutter/webview_flutter.dart';
import 'package:webview_flutter_android/webview_flutter_android.dart';

class WebViewPage extends StatefulWidget {
  final String url;
  final String? title;
  final bool showAppBar;
  final bool enableJavaScript;
  final bool enableZoom;
  final bool showRefreshButton;
  final bool appBarBackClosesPage;

  const WebViewPage({
    super.key,
    required this.url,
    this.title,
    this.showAppBar = true,
    this.enableJavaScript = true,
    this.enableZoom = true,
    this.showRefreshButton = false,
    this.appBarBackClosesPage = false,
  });

  @override
  State<WebViewPage> createState() => _WebViewPageState();
}

class _WebViewPageState extends State<WebViewPage> {
  late final WebViewController _controller;
  bool _isLoading = true;
  String? _errorMessage;
  int _loadingProgress = 0;
  bool _isDownloading = false;

  /// Name of the album saved
  static String get _albumName => LegacyTextLocalizer.localize('ClawBot');

  /// Downloadable file extension
  static const _downloadableExtensions = [
    // Images
    '.jpg', '.jpeg', '.png', '.gif', '.webp', '.bmp', '.svg',
    // // Documentation
    // '.pdf', '.doc', '.docx', '.xls', '.xlsx', '.ppt', '.pptx', '.txt',
    // // archive
    // '.zip', '.rar', '.7z', '.tar', '.gz',
    // // audio and video
    // '.mp3', '.mp4', '.avi', '.mov', '.wav', '.flac',
    // // Mounting package
    // '.apk',
  ];

  /// Image extension (saved to album)
  static const _imageExtensions = [
    '.jpg',
    '.jpeg',
    '.png',
    '.gif',
    '.webp',
    '.bmp',
  ];

  @override
  void initState() {
    super.initState();
    _initializeWebView();
  }

  //Initialization of WebView Controllers
  void _initializeWebView() {
    _controller = WebViewController()
      ..setJavaScriptMode(
        widget.enableJavaScript
            ? JavaScriptMode.unrestricted
            : JavaScriptMode.disabled,
      )
      ..setBackgroundColor(Colors.white)
      ..setNavigationDelegate(
        NavigationDelegate(
          onProgress: (int progress) {
            setState(() {
              _loadingProgress = progress;
            });
          },
          onPageStarted: (String url) {
            debugPrint('WebView onPageStarted: $url');
            setState(() {
              _isLoading = true;
              _errorMessage = null;
            });
          },
          onPageFinished: (String url) {
            debugPrint('WebView onPageFinished: $url');
            setState(() {
              _isLoading = false;
            });
          },
          onWebResourceError: (WebResourceError error) {
            debugPrint(
              'WebView onWebResourceError: ${error.description} (${error.url})',
            );
            if (error.isForMainFrame == false) {
              return;
            }
            setState(() {
              _isLoading = false;
              _errorMessage = error.description;
            });
          },
          onNavigationRequest: (NavigationRequest request) {
            // Check if it is a downloadable file
            if (_isDownloadableUrl(request.url)) {
              _handleDownload(request.url);
              return NavigationDecision.prevent;
            }
            return NavigationDecision.navigate;
          },
        ),
      )
      ..enableZoom(widget.enableZoom)
      ..setUserAgent(
        'Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.120 Mobile Safari/537.36',
      );

    _loadInitialSource();

    // Printed loaded URL
    debugPrint('WebViewPage Load URL: ${widget.url}');
  }

  Future<void> _loadInitialSource() async {
    final localFilePath = _resolveLocalFilePath(widget.url);
    try {
      final platformController = _controller.platform;
      if (localFilePath != null &&
          platformController is AndroidWebViewController) {
        await Future.wait(<Future<void>>[
          platformController.setAllowFileAccess(true),
          platformController.setAllowContentAccess(true),
        ]);
      }
      if (localFilePath != null) {
        await _controller.loadFile(localFilePath);
        return;
      }
      await _controller.loadRequest(Uri.parse(widget.url));
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _isLoading = false;
        _errorMessage = '$error';
      });
    }
  }

  /// Check if URL is a downloadable file
  bool _isDownloadableUrl(String url) {
    final lowerUrl = url.toLowerCase();
    // Check the extension after removing the URL parameter
    final urlWithoutParams = lowerUrl.split('?').first;
    return _downloadableExtensions.any((ext) => urlWithoutParams.endsWith(ext));
  }

  /// Check if URL is an image file
  bool _isImageUrl(String url) {
    final lowerUrl = url.toLowerCase();
    final urlWithoutParams = lowerUrl.split('?').first;
    return _imageExtensions.any((ext) => urlWithoutParams.endsWith(ext));
  }

  //Extract file name from URL
  String _getFileNameFromUrl(String url) {
    final uri = Uri.parse(url);
    final pathSegments = uri.pathSegments;
    if (pathSegments.isNotEmpty) {
      return pathSegments.last.split('?').first;
    }
    // Generate the default file name
    final timestamp = DateTime.now().millisecondsSinceEpoch;
    return 'download_$timestamp';
  }

  /// Processing file download
  Future<void> _handleDownload(String url) async {
    if (_isDownloading) {
      showToast(LegacyTextLocalizer.localize('Downloading, please wait...'), type: ToastType.warning);
      return;
    }

    setState(() {
      _isDownloading = true;
    });

    try {
      showToast(LegacyTextLocalizer.localize('Download started...'), type: ToastType.info);

      final dio = Dio();
      final fileName = _getFileNameFromUrl(url);

      // Access to temporary catalogues
      final tempDir = await getTemporaryDirectory();
      final savePath = '${tempDir.path}/$fileName';

      // Download the file
      await dio.download(
        url,
        savePath,
        onReceiveProgress: (received, total) {
          if (total != -1) {
            final progress = (received / total * 100).toStringAsFixed(0);
            debugPrint('Download Progress: $progress%');
          }
        },
      );

      // If it is a picture, save it to the album.
      if (_isImageUrl(url)) {
        await Gal.putImage(savePath, album: _albumName);
        showToast(LegacyTextLocalizer.localize('Image saved to gallery'), type: ToastType.success);
      } else {
        // Non-image file, move to the download directory
        final downloadDir = Directory('/storage/emulated/0/Download');
        if (await downloadDir.exists()) {
          final destPath = '${downloadDir.path}/$fileName';
          await File(savePath).copy(destPath);
          showToast(LegacyTextLocalizer.localize('File saved to Downloads'), type: ToastType.success);
        } else {
          showToast(LegacyTextLocalizer.localize('File downloaded: $fileName'), type: ToastType.success);
        }
      }
    } catch (e) {
      debugPrint('Download failed: $e');
      showToast(LegacyTextLocalizer.localize('Download failed'), type: ToastType.error);
    } finally {
      setState(() {
        _isDownloading = false;
      });
    }
  }

  /// Reload the page
  void _reload() {
    setState(() {
      _errorMessage = null;
      _isLoading = true;
    });
    _controller.reload();
  }

  /// handle the return button click
  /// Priority try to back off within WebView, close the page if you can't back down
  Future<void> _handleBackPress() async {
    final canGoBack = await _controller.canGoBack();
    if (canGoBack) {
      // WebView can go backwards, execute the back of the web page
      await _controller.goBack();
    } else {
      // WebView cannot be back, the execution page is closed
      if (mounted) {
        Navigator.of(context).pop();
      }
    }
  }

  void _handleAppBarBackPress() {
    if (widget.appBarBackClosesPage) {
      Navigator.of(context).pop();
      return;
    }
    unawaited(_handleBackPress());
  }

  @override
  Widget build(BuildContext context) {
    return PopScope(
      canPop: false, // Prohibit default return behavior, handled by ourselves
      onPopInvokedWithResult: (didPop, result) async {
        if (didPop) return;
        await _handleBackPress();
      },
      child: Scaffold(
        appBar: widget.showAppBar
            ? CommonAppBar(
                primary: true,
                title: widget.title ?? LegacyTextLocalizer.localize('Web Browser'),
                onBackPressed: _handleAppBarBackPress,
                trailing: widget.showRefreshButton
                    ? IconButton(
                        icon: const Icon(Icons.refresh),
                        onPressed: _reload,
                        tooltip: LegacyTextLocalizer.localize('Refresh'),
                      )
                    : null,
              )
            : null,
        body: SafeArea(
          top: !widget.showAppBar,
          bottom: false,
          child: Stack(
            children: [
              // WebView content
              if (_errorMessage == null)
                WebViewWidget(controller: _controller)
              else
                _buildErrorWidget(),

              // Loading progress bar
              if (_isLoading && _loadingProgress < 100)
                Positioned(
                  top: 0,
                  left: 0,
                  right: 0,
                  child: LinearProgressIndicator(
                    value: _loadingProgress / 100,
                    backgroundColor: Colors.grey[200],
                    valueColor: AlwaysStoppedAnimation<Color>(
                      Theme.of(context).primaryColor,
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }

  /// Build an error-prompt interface
  Widget _buildErrorWidget() {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24.0),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(Icons.error_outline, size: 64, color: Colors.grey[400]),
            const SizedBox(height: 16),
            Text(
              LegacyTextLocalizer.localize('Page load failed'),
              style: TextStyle(
                fontSize: 18,
                fontWeight: FontWeight.bold,
                color: Colors.grey[700],
              ),
            ),
            const SizedBox(height: 8),
            Text(
              _errorMessage ?? LegacyTextLocalizer.localize('Unknown error'),
              textAlign: TextAlign.center,
              style: TextStyle(fontSize: 14, color: Colors.grey[600]),
            ),
            const SizedBox(height: 24),
            ElevatedButton.icon(
              onPressed: _reload,
              icon: const Icon(Icons.refresh),
              label: Text(LegacyTextLocalizer.localize('Reload')),
            ),
          ],
        ),
      ),
    );
  }
}

String? _resolveLocalFilePath(String source) {
  if (source.isEmpty) return null;
  final uri = Uri.tryParse(source);
  if (uri == null) {
    return source.startsWith('/') ? source : null;
  }
  if (uri.scheme == 'file') {
    return uri.toFilePath();
  }
  if (uri.scheme.isEmpty && source.startsWith('/')) {
    return source;
  }
  return null;
}
