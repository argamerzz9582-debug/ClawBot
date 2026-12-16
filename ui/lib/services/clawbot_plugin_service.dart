import 'package:flutter/services.dart';
import 'package:ui/models/clawbot_plugin_item.dart';

class ClawBotVlmReadiness {
  const ClawBotVlmReadiness({
    this.debugBuild = false,
    this.providerConfigured = false,
    this.providerName = '',
    this.model = '',
  });

  final bool debugBuild;
  final bool providerConfigured;
  final String providerName;
  final String model;

  factory ClawBotVlmReadiness.fromMap(Map<dynamic, dynamic>? raw) {
    return ClawBotVlmReadiness(
      debugBuild: raw?['debugBuild'] == true,
      providerConfigured: raw?['providerConfigured'] == true,
      providerName: (raw?['providerName'] ?? '').toString(),
      model: (raw?['model'] ?? '').toString(),
    );
  }
}

class ClawBotPluginActionItem {
  const ClawBotPluginActionItem({
    required this.id,
    required this.pluginId,
    required this.displayName,
    required this.description,
    required this.presentation,
  });

  final String id;
  final String pluginId;
  final String displayName;
  final String description;
  final Map<String, dynamic> presentation;

  factory ClawBotPluginActionItem.fromMap(Map<dynamic, dynamic> raw) {
    return ClawBotPluginActionItem(
      id: (raw['id'] ?? '').toString(),
      pluginId: (raw['pluginId'] ?? '').toString(),
      displayName: (raw['displayName'] ?? '').toString(),
      description: (raw['description'] ?? '').toString(),
      presentation: Map<String, dynamic>.from(
        (raw['presentation'] as Map?) ?? const <String, dynamic>{},
      ),
    );
  }

  bool supportsPlacement(String placement) {
    final normalized = placement.trim();
    if (normalized.isEmpty) return false;
    if (presentation['placement']?.toString().trim() == normalized) {
      return true;
    }
    final placements = presentation['placements'];
    return placements is Iterable &&
        placements.any((value) => value?.toString().trim() == normalized);
  }

  String localizedPresentationValue(
    String key, {
    required String fallback,
  }) {
    final value = presentation[key];
    if (value is Map) {
      final english = value['en']?.toString().trim() ?? '';
      // Catalogs keep a `zh` mirror for schema compatibility, but native
      // English chrome must never surface legacy Chinese-only metadata or a
      // stringified map when `en` is unavailable.
      return english.isEmpty ? fallback : english;
    }
    final text = value?.toString().trim() ?? '';
    return text.isEmpty ? fallback : text;
  }

  int get quickLaunchOrder =>
      int.tryParse(presentation['quickLaunchOrder']?.toString() ?? '') ?? 0;
}

class ClawBotPluginService {
  static const MethodChannel _channel = MethodChannel(
    'com.clawbot.ai/PluginPlatform',
  );

  static Future<List<ClawBotPluginItem>> listPlugins() async {
    final raw = await _channel.invokeListMethod<dynamic>('list');
    return raw
            ?.whereType<Map>()
            .map(ClawBotPluginItem.fromMap)
            .toList(growable: false) ??
        const <ClawBotPluginItem>[];
  }

  static Future<ClawBotPluginItem?> getPlugin(String pluginId) async {
    final plugins = await listPlugins();
    for (final plugin in plugins) {
      if (plugin.id == pluginId) return plugin;
    }
    return null;
  }

  static Future<ClawBotPluginItem> install(String pluginId) async {
    return _invokeState('install', <String, Object?>{'pluginId': pluginId});
  }

  static Future<ClawBotPluginItem> update(String pluginId) async {
    return _invokeState('update', <String, Object?>{'pluginId': pluginId});
  }

  static Future<ClawBotPluginItem> setEnabled(
    String pluginId,
    bool enabled,
  ) async {
    return _invokeState('setEnabled', <String, Object?>{
      'pluginId': pluginId,
      'enabled': enabled,
    });
  }

  static Future<List<ClawBotPluginActionItem>> listActions() async {
    final raw = await _channel.invokeListMethod<dynamic>('listActions');
    return raw
            ?.whereType<Map>()
            .map(ClawBotPluginActionItem.fromMap)
            .where(
              (action) => action.id.isNotEmpty && action.pluginId.isNotEmpty,
            )
            .toList(growable: false) ??
        const <ClawBotPluginActionItem>[];
  }

  static Future<Map<String, dynamic>> invokeAction(
    String pluginId,
    String actionId, [
    Map<String, dynamic> arguments = const <String, dynamic>{},
  ]) async {
    final raw = await _channel.invokeMapMethod<dynamic, dynamic>(
      'invokeAction',
      <String, Object?>{
        'pluginId': pluginId,
        'actionId': actionId,
        'arguments': arguments,
      },
    );
    return Map<String, dynamic>.from(raw ?? const <dynamic, dynamic>{});
  }

  static Future<ClawBotVlmReadiness> getVlmReadiness() async {
    final raw = await _channel.invokeMapMethod<dynamic, dynamic>(
      'getVlmReadiness',
    );
    return ClawBotVlmReadiness.fromMap(raw);
  }

  static Future<Map<String, dynamic>> invokeSandbox(
    String pluginId,
    String method,
    Map<String, dynamic> params,
  ) async {
    final raw = await _channel.invokeMapMethod<dynamic, dynamic>(
      'sandboxInvoke',
      <String, Object?>{
        'pluginId': pluginId,
        'method': method,
        'params': params,
      },
    );
    return Map<String, dynamic>.from(raw ?? const <dynamic, dynamic>{});
  }

  static Future<void> uninstall(String pluginId) async {
    await _channel.invokeMethod<bool>('uninstall', <String, Object?>{
      'pluginId': pluginId,
    });
  }

  static Future<ClawBotPluginItem> _invokeState(
    String method,
    Map<String, Object?> arguments,
  ) async {
    final raw = await _channel.invokeMapMethod<dynamic, dynamic>(
      method,
      arguments,
    );
    if (raw == null) {
      throw StateError('Plugin platform returned no state for $method');
    }
    return ClawBotPluginItem.fromMap(raw);
  }
}
