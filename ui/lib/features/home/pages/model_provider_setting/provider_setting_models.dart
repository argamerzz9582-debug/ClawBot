import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:ui/services/agent_runtime_service.dart';
import 'package:ui/services/builtin_official_provider_catalog.dart';
import 'package:ui/services/chatgpt_oauth_service.dart';
import 'package:ui/services/model_provider_config_service.dart';
import 'package:ui/services/model_vendor_catalog.dart';
import 'package:ui/widgets/clawbot_menu.dart';

ClawBotPopupMenuItem<String> buildProviderActionMenuItem({
  Key? key,
  required String value,
  required IconData icon,
  required String label,
  bool enabled = true,
  bool destructive = false,
}) {
  return ClawBotPopupMenuItem<String>(
    key: key,
    value: value,
    enabled: enabled,
    destructive: destructive,
    child: Row(
      children: [
        Icon(icon, size: ClawBotMenuStyle.iconSize),
        const SizedBox(width: ClawBotMenuStyle.iconGap),
        Expanded(
          child: Text(label, maxLines: 1, overflow: TextOverflow.ellipsis),
        ),
      ],
    ),
  );
}

enum ProviderDetailTab { connection, models }

enum ProviderModelSource { manual, remote }

enum ProviderSaveState { idle, dirty, saving, saved, failed }

enum ModelTestStatus { untested, testing, passed, failed }

class ModelTestState {
  const ModelTestState({
    this.status = ModelTestStatus.untested,
    this.message,
    this.diagnosis,
    this.statusCode,
  });

  final ModelTestStatus status;
  final String? message;
  final ProviderErrorDiagnosis? diagnosis;
  final int? statusCode;
}

/// Four supported wire interfaces for custom and compatible connections.
enum ProviderWireProtocol {
  openAiChatCompletions(
    value: 'openai_chat_completions',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    label: 'OpenAI Chat Completions',
    shortLabel: 'Chat Completions',
  ),
  openAiResponses(
    value: 'openai_responses',
    protocolType: 'openai_compatible',
    wireApi: 'responses',
    label: 'OpenAI Responses',
    shortLabel: 'Responses',
  ),
  anthropicMessages(
    value: 'anthropic_messages',
    protocolType: 'anthropic',
    wireApi: 'chat_completions',
    label: 'Anthropic Messages',
    shortLabel: 'Anthropic Messages',
  ),
  geminiInteractions(
    value: 'gemini_interactions',
    protocolType: 'gemini_interactions',
    wireApi: 'chat_completions',
    label: 'Gemini Interactions',
    shortLabel: 'Gemini Interactions',
  );

  const ProviderWireProtocol({
    required this.value,
    required this.protocolType,
    required this.wireApi,
    required this.label,
    required this.shortLabel,
  });

  final String value;
  final String protocolType;
  final String wireApi;
  final String label;
  final String shortLabel;

  static ProviderWireProtocol fromProfile({
    required String protocolType,
    required String wireApi,
  }) {
    final normalizedProtocol = protocolType.trim().toLowerCase();
    final normalizedWire = wireApi.trim().toLowerCase();
    if (normalizedProtocol == 'gemini_interactions') {
      return ProviderWireProtocol.geminiInteractions;
    }
    if (normalizedProtocol == 'anthropic') {
      return ProviderWireProtocol.anthropicMessages;
    }
    if (normalizedProtocol == 'openai_compatible' &&
        normalizedWire == 'responses') {
      return ProviderWireProtocol.openAiResponses;
    }
    return ProviderWireProtocol.openAiChatCompletions;
  }
}

class ProviderPresetOption {
  const ProviderPresetOption({
    required this.value,
    required this.label,
    this.labelEn,
    required this.sourceType,
    required this.protocolType,
    required this.wireApi,
    this.baseUrl = '',
    this.defaultName = '',
    this.defaultNameEn,
    this.vendorKey,
    this.requiresCredentials = false,
    this.isCustom = false,
  });

  final String value;
  final String label;
  final String? labelEn;
  final String sourceType;
  final String baseUrl;
  final String defaultName;
  final String? defaultNameEn;
  final String protocolType;
  final String wireApi;
  final String? vendorKey;
  final bool requiresCredentials;
  final bool isCustom;

  bool get isChatGptOAuth => sourceType == ChatGptOAuthService.sourceType;

  String displayLabel() => labelEn ?? label;

  String resolvedDefaultName() {
    if (defaultNameEn != null && defaultNameEn!.isNotEmpty) {
      return defaultNameEn!;
    }
    if (defaultName.isNotEmpty) {
      return defaultName;
    }
    return displayLabel();
  }

  ProviderWireProtocol get wireProtocol => ProviderWireProtocol.fromProfile(
    protocolType: protocolType,
    wireApi: wireApi,
  );
}

const List<ProviderPresetOption> kProviderPresets = <ProviderPresetOption>[
  ProviderPresetOption(
    value: 'gemini_interactions',
    label: 'Gemini',
    sourceType: 'custom',
    baseUrl: 'https://generativelanguage.googleapis.com/v1',
    defaultName: 'Gemini',
    protocolType: 'gemini_interactions',
    wireApi: 'chat_completions',
    vendorKey: 'google',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: ChatGptOAuthService.sourceType,
    label: 'ChatGPT',
    sourceType: ChatGptOAuthService.sourceType,
    baseUrl: ChatGptOAuthService.baseUrl,
    defaultName: 'ChatGPT',
    protocolType: 'openai_compatible',
    wireApi: 'responses',
    vendorKey: 'openai',
  ),
  ProviderPresetOption(
    value: 'deepseek',
    label: 'DeepSeek',
    sourceType: 'deepseek',
    baseUrl: 'https://api.deepseek.com',
    defaultName: 'DeepSeek',
    protocolType: 'deepseek',
    wireApi: 'chat_completions',
    vendorKey: 'deepseek',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: 'mimo',
    label: 'Mimo',
    sourceType: 'mimo',
    baseUrl: 'https://api.xiaomimimo.com/v1',
    defaultName: 'Mimo',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    vendorKey: 'xiaomi',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: 'moonshot',
    label: 'Kimi',
    sourceType: 'moonshot',
    baseUrl: 'https://api.moonshot.cn/v1',
    defaultName: 'Kimi',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    vendorKey: 'moonshot',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: 'minimax',
    label: 'MiniMax',
    sourceType: 'minimax',
    baseUrl: 'https://api.minimaxi.com/v1',
    defaultName: 'MiniMax',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    vendorKey: 'minimax',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: 'bailian',
    label: 'Alibaba Bailian',
    sourceType: 'bailian',
    baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    defaultName: 'Alibaba Bailian',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    vendorKey: 'alibaba',
    requiresCredentials: true,
  ),
  ProviderPresetOption(
    value: 'openai_compatible',
    label: 'OpenAI',
    sourceType: 'custom',
    baseUrl: 'https://api.openai.com/v1',
    defaultName: 'OpenAI',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    vendorKey: 'openai',
  ),
  ProviderPresetOption(
    value: 'anthropic',
    label: 'Anthropic',
    sourceType: 'custom',
    baseUrl: 'https://api.anthropic.com',
    defaultName: 'Anthropic',
    protocolType: 'anthropic',
    wireApi: 'chat_completions',
    vendorKey: 'anthropic',
  ),
  ProviderPresetOption(
    value: 'custom',
    label: 'Custom Service Providers',
    labelEn: 'Custom Provider',
    sourceType: 'custom',
    baseUrl: '',
    defaultName: 'Custom Service Providers',
    defaultNameEn: 'Custom Provider',
    protocolType: 'openai_compatible',
    wireApi: 'chat_completions',
    isCustom: true,
  ),
];

ProviderPresetOption resolvePresetForValues({
  required String sourceType,
  required String protocolType,
  required String wireApi,
  String baseUrl = '',
  String? explicitPresetValue,
}) {
  if (explicitPresetValue != null) {
    for (final option in kProviderPresets) {
      if (option.value == explicitPresetValue) {
        return option;
      }
    }
  }
  if (sourceType == ChatGptOAuthService.sourceType) {
    return kProviderPresets.firstWhere(
      (item) => item.value == ChatGptOAuthService.sourceType,
    );
  }
  final official = BuiltinOfficialProviderCatalog.findByKey(sourceType);
  if (official != null) {
    return kProviderPresets.firstWhere(
      (item) => item.value == official.key,
      orElse: () => kProviderPresets.first,
    );
  }
  if (protocolType == 'deepseek') {
    return kProviderPresets.firstWhere((item) => item.value == 'deepseek');
  }
  if (protocolType == 'gemini_interactions') {
    return kProviderPresets.firstWhere(
      (item) => item.value == 'gemini_interactions',
    );
  }
  if (protocolType == 'anthropic') {
    return kProviderPresets.firstWhere((item) => item.value == 'anthropic');
  }
  return kProviderPresets.firstWhere(
    (item) => item.value == 'openai_compatible',
  );
}

bool isDefaultPresetName(String name) {
  final trimmed = name.trim();
  if (trimmed.isEmpty) return true;
  if (RegExp(r'^Provider\s+\d+$', caseSensitive: false).hasMatch(trimmed) ||
      RegExp('\u{81ea}\u{5b9a}\u{4e49}\u{670d}\u{52a1}\u{5546}(?:\\s*\\d+)?\$').hasMatch(trimmed) ||
      RegExp(
        r'^Custom Provider(?:\s*\d+)?$',
        caseSensitive: false,
      ).hasMatch(trimmed)) {
    return true;
  }
  for (final preset in kProviderPresets) {
    if (trimmed.toLowerCase() == preset.label.toLowerCase() ||
        trimmed.toLowerCase() == preset.defaultName.toLowerCase() ||
        (preset.labelEn != null &&
            trimmed.toLowerCase() == preset.labelEn!.toLowerCase()) ||
        (preset.defaultNameEn != null &&
            trimmed.toLowerCase() == preset.defaultNameEn!.toLowerCase())) {
      return true;
    }
  }
  return false;
}

class ProviderModelItem {
  const ProviderModelItem({required this.model, required this.source});

  final ProviderModelOption model;
  final ProviderModelSource source;

  String get id => model.id;
}

class EditableHeaderEntry {
  EditableHeaderEntry({required this.id, String name = '', String value = ''})
    : nameController = TextEditingController(text: name),
      valueController = TextEditingController(text: value);

  final int id;
  final TextEditingController nameController;
  final TextEditingController valueController;
  final FocusNode nameFocusNode = FocusNode();
  final FocusNode valueFocusNode = FocusNode();

  void dispose() {
    nameController.dispose();
    valueController.dispose();
    nameFocusNode.dispose();
    valueFocusNode.dispose();
  }
}

enum ProviderErrorCategory { auth, address, network, quota, model, general }

class ProviderErrorDiagnosis {
  const ProviderErrorDiagnosis({
    required this.category,
    required this.categoryLabel,
    required this.summary,
    required this.hint,
    this.technicalDetail,
  });

  final ProviderErrorCategory category;
  final String categoryLabel;
  final String summary;
  final String hint;
  final String? technicalDetail;

  static ProviderErrorDiagnosis analyze(
    Object? error, {
    String? fallbackSummary,
    int? statusCode,
  }) {

    String? failureKind;
    String? errorCode;
    final rawMessage = error is PlatformException
        ? error.message
        : error?.toString();
    if (error is PlatformException) {
      errorCode = error.code;
      if (error.details is Map) {
        failureKind = (error.details as Map)['failureKind']?.toString().trim();
      }
    }
    final raw = (rawMessage ?? '').toLowerCase();
    final httpMatch = RegExp(r'\b([1-5]\d{2})\b').firstMatch(raw);
    final resolvedCode =
        statusCode ?? int.tryParse(httpMatch?.group(1) ?? '');

    final formattedSummary = formatAgentRuntimeErrorForUser(
      error,
      fallback:
          fallbackSummary ??
          'Failed to fetch models. Check the configuration and try again.',
    );

    ProviderErrorCategory category = ProviderErrorCategory.general;
    if (failureKind == 'provider_authentication_failed' ||
        failureKind == 'provider_unavailable' ||
        resolvedCode == 401 ||
        resolvedCode == 403 ||
        raw.contains('unauthorized') ||
        raw.contains('invalid api key') ||
        raw.contains('authentication') ||
        raw.contains('api key') ||
        raw.contains('\u{5bc6}\u{94a5}') ||
        raw.contains('\u{9274}\u{6743}') ||
        raw.contains('\u{672a}\u{6388}\u{6743}')) {
      category = ProviderErrorCategory.auth;
    } else if (failureKind == 'provider_tls_certificate_failure' ||
        failureKind == 'provider_request_timeout' ||
        failureKind == 'provider_connection_failed' ||
        raw.contains('timeout') ||
        raw.contains('timed out') ||
        raw.contains('socket') ||
        raw.contains('certificate') ||
        raw.contains('tls') ||
        raw.contains('ssl') ||
        raw.contains('network') ||
        raw.contains('connection refused') ||
        raw.contains('unreachable') ||
        raw.contains('\u{7f51}\u{7edc}') ||
        raw.contains('\u{8d85}\u{65f6}') ||
        raw.contains('\u{8fde}\u{63a5}')) {
      category = ProviderErrorCategory.network;
    } else if (failureKind == 'provider_quota_exceeded' ||
        failureKind == 'provider_rate_limited' ||
        failureKind == 'provider_request_limited' ||
        resolvedCode == 429 ||
        raw.contains('quota') ||
        raw.contains('rate limit') ||
        raw.contains('\u{989d}\u{5ea6}') ||
        raw.contains('\u{4f59}\u{989d}')) {
      category = ProviderErrorCategory.quota;
    } else if (resolvedCode == 404 ||
        resolvedCode == 405 ||
        raw.contains('not found') ||
        raw.contains('invalid url') ||
        raw.contains('unexpected character') ||
        raw.contains('format') ||
        raw.contains('html') ||
        raw.contains('\u{5730}\u{5740}') ||
        raw.contains('\u{8def}\u{5f84}')) {
      category = ProviderErrorCategory.address;
    } else if (failureKind == 'provider_model_unavailable' ||
        raw.contains('model') ||
        raw.contains('\u{6a21}\u{578b}')) {
      category = ProviderErrorCategory.model;
    }

    final categoryLabel = switch (category) {
      ProviderErrorCategory.auth => 'Authentication Error',
      ProviderErrorCategory.address => 'Endpoint or Protocol Error',
      ProviderErrorCategory.network => 'Network Error',
      ProviderErrorCategory.quota => 'Quota or Rate Limit',
      ProviderErrorCategory.model => 'Model Unavailable',
      ProviderErrorCategory.general => 'Request Failed',
    };

    final hint = switch (category) {
      ProviderErrorCategory.auth => 'Check whether the API key in Connection is valid or re-authorize your account.',
      ProviderErrorCategory.address => 'Check whether the API URL and protocol in Connection match; verify the full endpoint in Advanced Settings.',
      ProviderErrorCategory.network => 'Check your network connection, proxy, or server certificate and try again.',
      ProviderErrorCategory.quota => 'The provider reported insufficient quota or rate limiting. Check your account balance or try again later.',
      ProviderErrorCategory.model => 'Verify that this model ID is supported by the provider and accessible to your account.',
      ProviderErrorCategory.general => 'Check the API URL, API key, and network connection, then try again.',
    };

    final detailParts = <String>[
      if (failureKind != null && failureKind.isNotEmpty) 'kind: $failureKind',
      if (resolvedCode != null) 'HTTP $resolvedCode',
      if (errorCode != null && errorCode.isNotEmpty) 'code: $errorCode',
    ];
    final technicalDetail = detailParts.isEmpty ? null : detailParts.join(' · ');

    return ProviderErrorDiagnosis(
      category: category,
      categoryLabel: categoryLabel,
      summary: formattedSummary,
      hint: hint,
      technicalDetail: technicalDetail,
    );
  }
}

/// Returns true when a profile is the untouched initial placeholder created on
/// a clean install (`profile-1` / `Provider 1` with no URL, key, headers, or models).
bool isUntouchedPlaceholderProfile(
  ModelProviderProfileSummary profile, {
  List<String> manualModelIds = const [],
}) {
  return (profile.id == 'profile-1' || profile.id == 'provider-1') &&
      profile.name.trim() == 'Provider 1' &&
      profile.baseUrl.trim().isEmpty &&
      !profile.hasApiKey &&
      profile.apiKey.trim().isEmpty &&
      !profile.hasCustomHeaders &&
      profile.customHeaders.isEmpty &&
      profile.sourceType == BuiltinOfficialProviderCatalog.customKey &&
      manualModelIds.isEmpty;
}

/// Checks if a profile/draft is missing required connection fields and returns
/// a concise human-readable description of what is missing, or null if complete.
String? describeMissingConfigItem({
  required String sourceType,
  required String baseUrl,
  required bool hasApiKey,
  required bool hasCustomHeaders,
  required bool chatGptReady,
  String? customHeadersError,
}) {

  if (sourceType == ChatGptOAuthService.sourceType) {
    if (!chatGptReady) {
      return 'Sign in with ChatGPT required';
    }
    return null;
  }

  final trimmedUrl = baseUrl.trim();
  if (trimmedUrl.isEmpty) {
    return 'Missing API URL';
  }
  if (!ModelProviderConfigService.isValidApiBase(trimmedUrl)) {
    return 'Invalid API URL (must start with http:// or https://)';
  }
  if (customHeadersError != null && customHeadersError.isNotEmpty) {
    return customHeadersError;
  }

  final requiresKey = const <String>{
    'deepseek',
    'mimo',
    'moonshot',
    'minimax',
    'bailian',
  }.contains(sourceType);
  if (requiresKey && !hasApiKey && !hasCustomHeaders) {
    return 'Missing API Key';
  }
  return null;
}

bool isProfileConnectionComplete(ModelProviderProfileSummary profile) {
  return describeMissingConfigItem(
        sourceType: profile.sourceType,
        baseUrl: profile.baseUrl,
        hasApiKey: profile.hasApiKey || profile.apiKey.trim().isNotEmpty,
        hasCustomHeaders:
            profile.hasCustomHeaders || profile.customHeaders.isNotEmpty,
        chatGptReady: profile.ready,
      ) ==
      null;
}

String? shortHostFromBaseUrl(String baseUrl) {
  final normalized = ModelProviderConfigService.normalizeApiBase(baseUrl);
  if (normalized == null) return null;
  final clean = normalized.endsWith('#')
      ? normalized.substring(0, normalized.length - 1)
      : normalized;
  final uri = Uri.tryParse(clean);
  final host = uri?.host.trim() ?? '';
  if (host.isEmpty) return null;
  return uri != null && uri.hasPort ? '$host:${uri.port}' : host;
}

String? buildRequestEndpointPreview({
  required String rawBaseUrl,
  required String protocolType,
  required String wireApi,
}) {
  final input = rawBaseUrl.trim();
  if (input.isEmpty) {
    return null;
  }
  if (protocolType == 'gemini_interactions') {
    return ModelProviderConfigService.buildGeminiInteractionsRequestUrl(input);
  }
  if (protocolType == 'anthropic') {
    return ModelProviderConfigService.buildAnthropicMessagesRequestUrl(input);
  }
  if (protocolType == 'openai_compatible' && wireApi == 'responses') {
    return ModelProviderConfigService.buildResponsesRequestUrl(input);
  }
  return ModelProviderConfigService.buildChatCompletionsRequestUrl(input);
}

String formatCompactTokenLimit(int? value) {
  if (value == null || value <= 0) {
    return '--';
  }
  if (value >= 1000000) {
    final formatted = value % 1000000 == 0
        ? '${value ~/ 1000000}'
        : (value / 1000000).toStringAsFixed(1);
    return '${formatted}M';
  }
  if (value >= 1000) {
    final formatted = value % 1000 == 0
        ? '${value ~/ 1000}'
        : (value / 1000).toStringAsFixed(1);
    return '${formatted}K';
  }
  return value.toString();
}

ModelVendorInfo? resolveVendorForProfile(ModelProviderProfileSummary profile) {
  final preset = resolvePresetForValues(
    sourceType: profile.sourceType,
    protocolType: profile.protocolType,
    wireApi: profile.wireApi,
    baseUrl: profile.baseUrl,
  );
  if (preset.vendorKey != null) {
    final byKey = ModelVendorCatalog.byKey(preset.vendorKey);
    if (byKey != null) return byKey;
  }
  return ModelVendorCatalog.resolve(
    profile.name,
    providerId: profile.sourceType,
    providerName: profile.name,
  );
}

String buildProviderRowSubtitle(
  ModelProviderProfileSummary profile, {
  required int totalModelCount,
  required int visibleChatModelCount,
}) {

  final parts = <String>[];
  final preset = resolvePresetForValues(
    sourceType: profile.sourceType,
    protocolType: profile.protocolType,
    wireApi: profile.wireApi,
    baseUrl: profile.baseUrl,
  );
  final protocolLabel = profile.sourceType == ChatGptOAuthService.sourceType
      ? 'ChatGPT Account'
      : preset.wireProtocol.shortLabel;
  final presetLabel = preset.displayLabel();

  if (profile.name.trim().toLowerCase() != presetLabel.toLowerCase() &&
      !preset.isCustom) {
    parts.add(presetLabel);
  } else {
    parts.add(protocolLabel);
  }

  if (profile.sourceType != ChatGptOAuthService.sourceType) {
    final host = shortHostFromBaseUrl(profile.baseUrl);
    if (host != null && host.isNotEmpty) {
      parts.add(host);
    }
  }

  final missingItem = describeMissingConfigItem(
    sourceType: profile.sourceType,
    baseUrl: profile.baseUrl,
    hasApiKey: profile.hasApiKey || profile.apiKey.trim().isNotEmpty,
    hasCustomHeaders:
        profile.hasCustomHeaders || profile.customHeaders.isNotEmpty,
    chatGptReady: profile.ready,
  );
  if (missingItem != null) {
    parts.add(missingItem);
  } else if (totalModelCount > 0) {
    parts.add('$totalModelCount models');
  } else {
    parts.add('No models fetched');
  }

  return parts.join(' · ');
}

String sceneDisplayNameForId(String sceneId) {
  return switch (sceneId) {
    'scene.dispatch.model' => 'Agent',
    'scene.voice' => 'Voice Synthesis',
    'scene.vlm.operation.primary' => 'GUI',
    'scene.compactor.context.chat' => 'Chat Compactor',
    'scene.memory.embedding' => 'Memory Embed',
    'scene.memory.rollup' => 'Memory Rollup',
    _ => sceneId,
  };
}
