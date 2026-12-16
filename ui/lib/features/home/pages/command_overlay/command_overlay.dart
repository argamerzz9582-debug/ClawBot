import 'dart:async';

import 'package:file_picker/file_picker.dart';
import 'package:ui/utils/picked_attachment_metadata.dart';
import 'package:flutter/material.dart';
import 'package:ui/widgets/clawbot_glass.dart';
import 'package:ui/widgets/settings_ui.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';
import 'package:ui/services/assists_core_service.dart';
import 'package:ui/services/image_prewarm_cache_service.dart';
import 'package:ui/services/screen_dialog_service.dart';
import 'package:ui/services/storage_service.dart';
import 'package:ui/constants/openclaw/openclaw_keys.dart';
import 'package:ui/features/home/pages/common/openclaw_connection_checker.dart';
import 'package:ui/features/home/pages/command_overlay/services/manual_recording_flow_controller.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/utils/ui.dart';

import 'chat_bot_sheet.dart';
import 'widgets/chat_input_area.dart';

class CommandOverlay extends StatefulWidget {
  /// Start the scene parameter, currently supporting the 'summary' scene
  final String? scene;

  const CommandOverlay({super.key, this.scene});

  @override
  State<CommandOverlay> createState() => _CommandOverlayState();
}

class _CommandOverlayState extends State<CommandOverlay> {
  final TextEditingController _messageController = TextEditingController();
  final FocusNode _inputFocusNode = FocusNode();
  final GlobalKey<ChatInputAreaState> _chatInputAreaKey =
      GlobalKey<ChatInputAreaState>();
  final GlobalKey _inputAreaKey = GlobalKey();
  final List<ChatInputAttachment> _pendingAttachments = <ChatInputAttachment>[];

  bool _isPopupVisible = false;
  double _chatInputAreaHeight = 44;
  bool _openClawEnabled = false;
  String _openClawBaseUrl = '';
  String _openClawToken = '';
  String _openClawUserId = '';
  bool _showSlashCommandPanel = false;
  bool _openClawPanelExpanded = false;
  final TextEditingController _openClawBaseUrlController =
      TextEditingController();
  final TextEditingController _openClawTokenController =
      TextEditingController();
  final TextEditingController _openClawUserIdController =
      TextEditingController();
  final GlobalKey _openClawPanelKey = GlobalKey();

  @override
  void initState() {
    super.initState();
    _inputFocusNode.addListener(_onFocusChange);
    _messageController.addListener(_handleSlashCommandInput);
    _loadOpenClawConfig();

    // Preheat the Suggestion icon to the memory cache
    WidgetsBinding.instance.addPostFrameCallback((_) {
      SuggestionImagePrewarmService.prewarm(context, tag: 'CommandOverlay');
    });

    // If it is a summary scene, automatically pull up ChatBotSheet
    if (widget.scene == 'summary') {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        _showChatSheetWithScene(ChatBotLaunchScene.summary);
      });
    } else if (widget.scene == 'resume_after_auth') {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        _showChatSheetWithScene(ChatBotLaunchScene.resumeAfterAuth);
      });
    }
  }

  Future<void> _loadOpenClawConfig() async {
    try {
      final enabled =
          StorageService.getBool(kOpenClawEnabledKey, defaultValue: false) ??
          false;
      final baseUrl =
          StorageService.getString(kOpenClawBaseUrlKey, defaultValue: '') ?? '';
      final token =
          StorageService.getString(kOpenClawTokenKey, defaultValue: '') ?? '';
      final userId =
          StorageService.getString(kOpenClawUserIdKey, defaultValue: '') ?? '';
      final effectiveEnabled = enabled && baseUrl.trim().isNotEmpty;
      if (enabled && !effectiveEnabled) {
        await StorageService.setBool(kOpenClawEnabledKey, false);
      }
      if (!mounted) return;
      setState(() {
        _openClawEnabled = effectiveEnabled;
        _openClawBaseUrl = baseUrl;
        _openClawToken = token;
        _openClawUserId = userId;
      });
      await _ensureOpenClawUserId();
    } catch (e) {
      debugPrint('Loading OpenClaw Configuration Failed: $e');
    }
  }

  Future<void> _ensureOpenClawUserId() async {
    if (_openClawUserId.isNotEmpty) return;
    final existing =
        StorageService.getString(kOpenClawUserIdKey, defaultValue: '') ?? '';
    if (existing.isNotEmpty) {
      if (!mounted) return;
      setState(() => _openClawUserId = existing);
      return;
    }
    final generated = DateTime.now().microsecondsSinceEpoch.toString();
    await StorageService.setString(kOpenClawUserIdKey, generated);
    if (!mounted) return;
    setState(() => _openClawUserId = generated);
  }

  Future<void> _setOpenClawEnabled(bool enabled) async {
    if (enabled && _openClawBaseUrl.trim().isEmpty) {
      AppToast.show(LegacyTextLocalizer.localize('Please use /openclaw to configure OpenClaw'));
      _showOpenClawCommandPanel(expand: true);
      return;
    }
    if (!mounted) return;
    setState(() => _openClawEnabled = enabled);
    await StorageService.setBool(kOpenClawEnabledKey, enabled);
  }

  Future<void> _showOpenClawConfigDialog() async {
    final result = await showClawBotGlassCardSheet<_OpenClawConfigDraft>(
      context: context,
      useRootNavigator: false,
      builder: (_) => _OpenClawConfigDialog(
        initialBaseUrl: _openClawBaseUrl,
        initialToken: _openClawToken,
        initialUserId: _openClawUserId,
      ),
    );
    if (!mounted || result == null) return;
    final baseUrl = result.baseUrl.trim();
    final token = result.token.trim();
    final userId = result.userId.trim();
    await StorageService.setString(kOpenClawBaseUrlKey, baseUrl);
    await StorageService.setString(kOpenClawTokenKey, token);
    if (userId.isNotEmpty) {
      await StorageService.setString(kOpenClawUserIdKey, userId);
    }
    if (!mounted) return;
    setState(() {
      _openClawBaseUrl = baseUrl;
      _openClawToken = token;
      _openClawUserId = userId.isNotEmpty ? userId : _openClawUserId;
    });
    await _ensureOpenClawUserId();

    // Check the connection after configuration save
    _checkOpenClawConnection();
  }

  /// Check the status of the OpenClaw service connection
  Future<void> _checkOpenClawConnection() async {
    await OpenClawConnectionChecker.checkAndToast(_openClawBaseUrl);
  }

  Widget _buildOpenClawToggle() {
    final palette = context.clawbotPalette;
    final labelColor = context.isDarkTheme
        ? palette.textSecondary
        : const Color(0xFF666666);
    return Row(
      children: [
        Text('OpenClaw', style: TextStyle(fontSize: 12, color: labelColor)),
        const SizedBox(width: 8),
        Theme(
          data: Theme.of(
            context,
          ).copyWith(materialTapTargetSize: MaterialTapTargetSize.shrinkWrap),
          child: ClawBotSettingsSwitch(
            value: _openClawEnabled,
            onToggle: (value) => _setOpenClawEnabled(value),
          ),
        ),
        const Spacer(),
        TextButton.icon(
          onPressed: _showOpenClawConfigDialog,
          icon: Icon(Icons.settings, size: 16, color: labelColor),
          label: Text('Configure', style: TextStyle(fontSize: 12, color: labelColor)),
          style: TextButton.styleFrom(
            visualDensity: VisualDensity.compact,
            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
            foregroundColor: labelColor,
          ),
        ),
      ],
    );
  }

  void _handleSlashCommandInput() {
    final text = _messageController.text.trimLeft();
    final shouldShow = text.startsWith('/');
    if (!mounted) return;
    if (shouldShow != _showSlashCommandPanel) {
      setState(() {
        _showSlashCommandPanel = shouldShow;
        if (!shouldShow) {
          _openClawPanelExpanded = false;
        }
      });
    }
  }

  void _showOpenClawCommandPanel({bool expand = false}) {
    if (!mounted) return;
    setState(() {
      _showSlashCommandPanel = true;
      _openClawPanelExpanded = expand;
      if (expand) {
        _openClawBaseUrlController.text = _openClawBaseUrl;
        _openClawTokenController.text = _openClawToken;
        _openClawUserIdController.text = _openClawUserId;
      }
    });
  }

  void _hideSlashCommandPanel() {
    if (!mounted) return;
    setState(() {
      _showSlashCommandPanel = false;
      _openClawPanelExpanded = false;
    });
  }

  Future<void> _startManualRecordingFromCommandPanel() async {
    _messageController.clear();
    _hideSlashCommandPanel();
    await ManualRecordingFlowController.startStandalone(
      context: context,
      inputFocusNode: _inputFocusNode,
      userMessageText: '/record',
      recordDebugScreenshots: true,
      isMounted: () => mounted,
    );
  }

  bool _isPointerInside(GlobalKey key, Offset position) {
    final context = key.currentContext;
    if (context == null) return false;
    final renderBox = context.findRenderObject() as RenderBox?;
    if (renderBox == null || !renderBox.hasSize) return false;
    final offset = renderBox.localToGlobal(Offset.zero);
    final rect = offset & renderBox.size;
    return rect.contains(position);
  }

  Future<void> _handleOutsideTap(Offset position) async {
    if (!_showSlashCommandPanel && !_openClawPanelExpanded) return;
    if (_isPointerInside(_openClawPanelKey, position) ||
        _isPointerInside(_inputAreaKey, position)) {
      return;
    }
    if (_openClawPanelExpanded) {
      await _applyOpenClawConfig(
        baseUrl: _openClawBaseUrlController.text.trim(),
        token: _openClawTokenController.text.trim(),
        userId: _openClawUserIdController.text.trim(),
        enable: _openClawEnabled,
      );
      _checkOpenClawConnection();
    }
    _hideSlashCommandPanel();
  }

  Future<void> _applyOpenClawConfig({
    required String baseUrl,
    required String token,
    String? userId,
    bool enable = true,
  }) async {
    await StorageService.setString(kOpenClawBaseUrlKey, baseUrl);
    await StorageService.setString(kOpenClawTokenKey, token);
    if (userId != null && userId.isNotEmpty) {
      await StorageService.setString(kOpenClawUserIdKey, userId);
    }
    if (!mounted) return;
    setState(() {
      _openClawBaseUrl = baseUrl;
      _openClawToken = token;
      if (userId != null && userId.isNotEmpty) {
        _openClawUserId = userId;
      }
      _openClawEnabled = enable && baseUrl.trim().isNotEmpty;
    });
    await StorageService.setBool(kOpenClawEnabledKey, _openClawEnabled);
    await _ensureOpenClawUserId();
  }

  Future<bool> _tryHandleSlashCommand(String messageText) async {
    final trimmed = messageText.trim();
    if (!trimmed.startsWith('/')) return false;

    if (trimmed == '/record') {
      await _startManualRecordingFromCommandPanel();
      return true;
    }

    // Intercept only the /openclaw local configuration command, other slash commands (such as /model, /help, etc.)
    // Transfer to the OpenClaw gateway or as a normal message
    if (!trimmed.startsWith('/openclaw')) {
      return false;
    }

    final parts = trimmed.split(RegExp(r'\\s+'));
    if (parts.length < 2) {
      AppToast.show('The format: /openclaw <baseurl> --token <token> <userid>');
      return true;
    }

    final baseUrl = parts[1];
    final tokenIndex = parts.indexOf('--token');
    if (tokenIndex == -1) {
      AppToast.show('Please explicitly include --token in the command');
      return true;
    }
    String token = '';
    String? userId;
    if (tokenIndex + 1 < parts.length) {
      token = parts[tokenIndex + 1];
    }
    if (token == '-' || token == 'null') {
      token = '';
    }
    if (tokenIndex + 2 < parts.length) {
      userId = parts[tokenIndex + 2];
    }

    if (baseUrl.trim().isEmpty) {
      AppToast.show('OpenClaw baseurl cannot be empty');
      return true;
    }

    await _applyOpenClawConfig(
      baseUrl: baseUrl.trim(),
      token: token.trim(),
      userId: userId?.trim(),
      enable: true,
    );
    _messageController.clear();
    _inputFocusNode.unfocus();
    _hideSlashCommandPanel();
    AppToast.show('OpenClaw is configured and enabled');
    return true;
  }

  @override
  void dispose() {
    _messageController.removeListener(_handleSlashCommandInput);
    _messageController.dispose();
    _inputFocusNode.dispose();
    _openClawBaseUrlController.dispose();
    _openClawTokenController.dispose();
    _openClawUserIdController.dispose();
    super.dispose();
  }

  void _onFocusChange() {}

  void _closePage() {
    _inputFocusNode.unfocus();
    ScreenDialogService.closeChatBotDialog();
  }

  Future<void> _sendMessage() async {
    final text = _messageController.text.trim();
    final hasAttachments = _pendingAttachments.isNotEmpty;
    if (text.isEmpty && !hasAttachments) return;

    final handledSlash = await _tryHandleSlashCommand(text);
    if (handledSlash) return;

    if (!hasAttachments && ManualRecordingFlowController.isCommand(text)) {
      if (!mounted) return;
      _messageController.clear();
      await ManualRecordingFlowController.startStandalone(
        context: context,
        inputFocusNode: _inputFocusNode,
        userMessageText: text,
        recordDebugScreenshots: true,
        isMounted: () => mounted,
      );
      return;
    }

    final attachments = _pendingAttachments
        .map((item) => item.toMap())
        .toList();
    if (attachments.isNotEmpty && mounted) {
      setState(() => _pendingAttachments.clear());
    }
    _inputFocusNode.unfocus();
    _messageController.clear();

    _showChatSheet(initialMessage: text, initialAttachments: attachments);
  }

  void _showChatSheet({
    String? initialMessage,
    List<Map<String, dynamic>> initialAttachments = const [],
  }) {
    _showChatSheetWithScene(
      ChatBotLaunchScene.normal,
      initialMessage: initialMessage,
      initialAttachments: initialAttachments,
    );
  }

  /// Show ChatBotSheet, support for specifying the launch scene
  void _showChatSheetWithScene(
    ChatBotLaunchScene launchScene, {
    String? initialMessage,
    List<Map<String, dynamic>> initialAttachments = const [],
  }) {
    showClawBotGlassBottomSheet(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      barrierColor: Colors.black.withValues(alpha: 0),
      // Disable the default drag shutdown behavior of showModalBottomSheet
      // Prevent the entire sheet from moving down when dragging the content
      enableDrag: false,
      builder: (context) => ChatBotSheet(
        initialMessage: initialMessage,
        initialAttachments: initialAttachments,
        launchScene: launchScene,
        openClawEnabled: _openClawEnabled,
      ),
    ).then((_) {
      ScreenDialogService.closeChatBotDialog();
    });
  }

  void _onCancelTask() {}

  void _onPopupVisibilityChanged(bool visible) {
    setState(() {
      _isPopupVisible = visible;
    });
  }

  void _onInputHeightChanged(double height) {
    if (_chatInputAreaHeight == height) return;
    setState(() {
      _chatInputAreaHeight = height;
    });
  }

  Future<void> _pickAttachments() async {
    var hiddenForPicker = false;
    try {
      hiddenForPicker = await ScreenDialogService.hideForExternalActivity();
      if (hiddenForPicker) {
        await Future<void>.delayed(const Duration(milliseconds: 80));
      }
      final files = await FilePicker.pickFiles(type: FileType.any);
      if (files.isEmpty || !mounted) return;

      setState(() {
        for (final file in files) {
          final metadata = pickedAttachmentMetadata(file);
          if (metadata == null) continue;
          final path = metadata.path;
          final exists = _pendingAttachments.any((item) => item.path == path);
          if (exists) continue;
          final displayName = file.name.trim().isNotEmpty
              ? file.name.trim()
              : _fileNameFromPath(path);
          final extension = (file.extension ?? '').toLowerCase();
          final mimeType = _mimeTypeFromExtension(path, extension: extension);
          _pendingAttachments.add(
            ChatInputAttachment(
              id: '${path}_${DateTime.now().microsecondsSinceEpoch}',
              name: displayName,
              path: path,
              size: metadata.size,
              mimeType: mimeType,
              isImage: _isImageFilePath(path, mimeType: mimeType),
            ),
          );
        }
      });
    } catch (e) {
      showToast('Add attachment failure: $e', type: ToastType.error);
    } finally {
      if (hiddenForPicker) {
        await Future<void>.delayed(const Duration(milliseconds: 120));
        await ScreenDialogService.restoreAfterExternalActivity();
      }
    }
  }

  void _removePendingAttachment(String id) {
    if (!mounted) return;
    setState(() {
      _pendingAttachments.removeWhere((item) => item.id == id);
    });
  }

  String _fileNameFromPath(String path) {
    final normalized = path.replaceAll('\\', '/');
    final segments = normalized.split('/');
    if (segments.isEmpty) return path;
    return segments.last.isEmpty ? path : segments.last;
  }

  bool _isImageFilePath(String path, {String? mimeType}) {
    final normalizedMime = mimeType?.trim().toLowerCase();
    if (normalizedMime != null && normalizedMime.startsWith('image/')) {
      return true;
    }
    final lowerPath = path.toLowerCase();
    return lowerPath.endsWith('.png') ||
        lowerPath.endsWith('.jpg') ||
        lowerPath.endsWith('.jpeg') ||
        lowerPath.endsWith('.webp') ||
        lowerPath.endsWith('.gif') ||
        lowerPath.endsWith('.bmp') ||
        lowerPath.endsWith('.heic') ||
        lowerPath.endsWith('.heif');
  }

  String? _mimeTypeFromExtension(String path, {String extension = ''}) {
    final ext = extension.isNotEmpty
        ? extension
        : _fileNameFromPath(path).split('.').last.toLowerCase();
    switch (ext) {
      case 'png':
        return 'image/png';
      case 'jpg':
      case 'jpeg':
        return 'image/jpeg';
      case 'gif':
        return 'image/gif';
      case 'webp':
        return 'image/webp';
      case 'bmp':
        return 'image/bmp';
      case 'heic':
        return 'image/heic';
      case 'heif':
        return 'image/heif';
      case 'pdf':
        return 'application/pdf';
      case 'txt':
        return 'text/plain';
      case 'md':
        return 'text/markdown';
      default:
        return null;
    }
  }

  Widget _buildSlashCommandPanel() {
    final visible = _showSlashCommandPanel || _openClawPanelExpanded;
    final palette = context.clawbotPalette;
    final isDark = context.isDarkTheme;
    final panelTextColor = isDark
        ? palette.textPrimary
        : const Color(0xFF1F2937);
    final panelSecondaryTextColor = isDark
        ? palette.textSecondary
        : const Color(0xFF6B7280);
    final panelAccentColor = isDark
        ? palette.accentPrimary
        : const Color(0xFF2563EB);
    return AnimatedSwitcher(
      duration: const Duration(milliseconds: 180),
      transitionBuilder: (child, animation) {
        final slide = Tween<Offset>(
          begin: const Offset(0, 0.15),
          end: Offset.zero,
        ).animate(animation);
        return ClipRect(
          child: SlideTransition(
            position: slide,
            child: FadeTransition(opacity: animation, child: child),
          ),
        );
      },
      child: !visible
          ? const SizedBox.shrink()
          : Container(
              key: _openClawPanelKey,
              margin: const EdgeInsets.fromLTRB(24, 0, 24, 6),
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: isDark ? palette.surfacePrimary : Colors.white,
                borderRadius: BorderRadius.circular(12),
                border: isDark ? Border.all(color: palette.borderSubtle) : null,
                boxShadow: [
                  BoxShadow(
                    color: Colors.black.withValues(alpha: isDark ? 0.24 : 0.08),
                    blurRadius: 10,
                    offset: const Offset(0, 4),
                  ),
                ],
              ),
              child: _openClawPanelExpanded
                  ? Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'OpenClaw configuration',
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w600,
                            color: panelTextColor,
                          ),
                        ),
                        const SizedBox(height: 8),
                        TextField(
                          controller: _openClawBaseUrlController,
                          decoration: const InputDecoration(
                            labelText: 'Base URL',
                            hintText: 'http://192.168.1.10:18789',
                            isDense: true,
                          ),
                        ),
                        const SizedBox(height: 6),
                        TextField(
                          controller: _openClawTokenController,
                          decoration: const InputDecoration(
                            labelText: 'Token (optional)',
                            hintText: 'No need for tokens for empty representations',
                            isDense: true,
                          ),
                        ),
                        const SizedBox(height: 6),
                        TextField(
                          controller: _openClawUserIdController,
                          decoration: const InputDecoration(
                            labelText: 'User ID (optional)',
                            isDense: true,
                          ),
                        ),
                      ],
                    )
                  : Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        InkWell(
                          onTap: () => unawaited(
                            _startManualRecordingFromCommandPanel(),
                          ),
                          borderRadius: BorderRadius.circular(10),
                          child: Padding(
                            padding: const EdgeInsets.symmetric(vertical: 4),
                            child: Row(
                              children: [
                                Icon(
                                  Icons.route_rounded,
                                  size: 16,
                                  color: panelAccentColor,
                                ),
                                const SizedBox(width: 8),
                                Expanded(
                                  child: Text(
                                    '/record',
                                    style: TextStyle(
                                      fontSize: 13,
                                      fontWeight: FontWeight.w600,
                                      color: panelTextColor,
                                    ),
                                  ),
                                ),
                                Text(
                                  'Manual recording',
                                  style: TextStyle(
                                    fontSize: 12,
                                    color: panelSecondaryTextColor,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        Divider(height: 12, color: palette.borderSubtle),
                        InkWell(
                          onTap: () {
                            _showOpenClawCommandPanel(expand: true);
                          },
                          borderRadius: BorderRadius.circular(10),
                          child: Row(
                            children: [
                              Icon(
                                Icons.link,
                                size: 16,
                                color: panelAccentColor,
                              ),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Text(
                                  'OpenClaw',
                                  style: TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w600,
                                    color: panelTextColor,
                                  ),
                                ),
                              ),
                              Text(
                                'Configure',
                                style: TextStyle(
                                  fontSize: 12,
                                  color: panelSecondaryTextColor,
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
            ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final keyboardHeight = MediaQuery.of(context).viewInsets.bottom;
    final bottomPadding = keyboardHeight + 20;
    const double inputHeaderOffset = 0;

    final showSlashPanel = _showSlashCommandPanel || _openClawPanelExpanded;
    return Scaffold(
      backgroundColor: Colors.transparent,
      resizeToAvoidBottomInset: false,
      body: Listener(
        behavior: HitTestBehavior.translucent,
        onPointerDown: (event) => _handleOutsideTap(event.position),
        child: Stack(
          children: [
            // Montagion Background - Click to close the page
            Positioned.fill(
              child: GestureDetector(
                onTap: _closePage,
                behavior: HitTestBehavior.opaque,
                child: Container(color: Colors.black.withValues(alpha: 0)),
              ),
            ),
            // Quick Tips Bubbles - Move with the keyboard
            Positioned(
              left: 24,
              right: 24,
              bottom: bottomPadding + _chatInputAreaHeight + inputHeaderOffset,
              child: IgnorePointer(
                ignoring: showSlashPanel,
                child: AnimatedOpacity(
                  opacity: showSlashPanel ? 0.0 : 1.0,
                  duration: const Duration(milliseconds: 150),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    mainAxisSize: MainAxisSize.min,
                    children: const [],
                  ),
                ),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              bottom: bottomPadding + _chatInputAreaHeight + inputHeaderOffset,
              child: _buildSlashCommandPanel(),
            ),
            // Bottom input box area
            Positioned(
              left: 0,
              right: 0,
              bottom: bottomPadding,
              child: Container(
                key: _inputAreaKey,
                padding: const EdgeInsets.symmetric(horizontal: 24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    ChatInputArea(
                      key: _chatInputAreaKey,
                      controller: _messageController,
                      focusNode: _inputFocusNode,
                      isProcessing: false,
                      onSendMessage: _sendMessage,
                      onCancelTask: _onCancelTask,
                      onPopupVisibilityChanged: _onPopupVisibilityChanged,
                      onInputHeightChanged: _onInputHeightChanged,
                      openClawEnabled: _openClawEnabled,
                      onToggleOpenClaw: _setOpenClawEnabled,
                      onLongPressOpenClaw: () =>
                          _showOpenClawCommandPanel(expand: true),
                      useLargeComposerStyle: true,
                      useFrostedGlass: true, // command_overlay Use of hair glass effect
                      useAttachmentPickerForPlus: true,
                      onPickAttachment: _pickAttachments,
                      attachments: _pendingAttachments,
                      onRemoveAttachment: _removePendingAttachment,
                    ),
                  ],
                ),
              ),
            ),
            if (_isPopupVisible)
              Positioned(
                right: 24,
                bottom: bottomPadding + 52 + inputHeaderOffset,
                child:
                    _chatInputAreaKey.currentState?.buildPopupMenu() ??
                    const SizedBox.shrink(),
              ),
          ],
        ),
      ),
    );
  }
}

class _OpenClawConfigDraft {
  const _OpenClawConfigDraft({
    required this.baseUrl,
    required this.token,
    required this.userId,
  });

  final String baseUrl;
  final String token;
  final String userId;
}

class _OpenClawConfigDialog extends StatefulWidget {
  const _OpenClawConfigDialog({
    required this.initialBaseUrl,
    required this.initialToken,
    required this.initialUserId,
  });

  final String initialBaseUrl;
  final String initialToken;
  final String initialUserId;

  @override
  State<_OpenClawConfigDialog> createState() => _OpenClawConfigDialogState();
}

class _OpenClawConfigDialogState extends State<_OpenClawConfigDialog> {
  late final TextEditingController _baseUrlController;
  late final TextEditingController _tokenController;
  late final TextEditingController _userIdController;
  final FocusNode _baseUrlFocusNode = FocusNode();

  @override
  void initState() {
    super.initState();
    _baseUrlController = TextEditingController(text: widget.initialBaseUrl);
    _tokenController = TextEditingController(text: widget.initialToken);
    _userIdController = TextEditingController(text: widget.initialUserId);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) {
        _baseUrlFocusNode.requestFocus();
      }
    });
  }

  @override
  void dispose() {
    _baseUrlFocusNode.dispose();
    _baseUrlController.dispose();
    _tokenController.dispose();
    _userIdController.dispose();
    super.dispose();
  }

  void _close([_OpenClawConfigDraft? value]) {
    FocusScope.of(context).unfocus();
    Navigator.of(context).pop(value);
  }

  @override
  Widget build(BuildContext context) {
    return PopScope(
      canPop: true,
      onPopInvokedWithResult: (didPop, _) {
        if (didPop) _baseUrlFocusNode.unfocus();
      },
      child: ClawBotGlassAlertDialog(
        scrollable: true,
        title: const Text('OpenClaw configuration'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: _baseUrlController,
              focusNode: _baseUrlFocusNode,
              decoration: const InputDecoration(
                labelText: 'Base URL',
                hintText: 'http://192.168.1.10:18789',
              ),
            ),
            const SizedBox(height: 8),
            TextField(
              controller: _tokenController,
              decoration: const InputDecoration(labelText: 'Token (optional)'),
            ),
            const SizedBox(height: 8),
            TextField(
              controller: _userIdController,
              decoration: const InputDecoration(labelText: 'User ID (optional)'),
            ),
          ],
        ),
        actions: [
          TextButton(onPressed: () => _close(), child: const Text('Cancel')),
          ElevatedButton(
            onPressed: () => _close(
              _OpenClawConfigDraft(
                baseUrl: _baseUrlController.text,
                token: _tokenController.text,
                userId: _userIdController.text,
              ),
            ),
            child: const Text('Save'),
          ),
        ],
      ),
    );
  }
}
