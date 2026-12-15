import 'dart:convert';

import 'package:flutter/widgets.dart';
import 'package:ui/services/storage_service.dart';

const String kHomeGreetingSettingsStorageKey = 'home_greeting_settings';

@immutable
class HomeQuickPrompt {
  final String id;
  final String title;
  final String prompt;
  final String? titleEn;
  final String? promptEn;
  final String iconKey;
  final bool builtIn;

  const HomeQuickPrompt({
    required this.id,
    required this.title,
    required this.prompt,
    this.titleEn,
    this.promptEn,
    required this.iconKey,
    required this.builtIn,
  });

  factory HomeQuickPrompt.fromJson(Map<String, dynamic> json) {
    return HomeQuickPrompt(
      id: (json['id'] ?? '').toString(),
      title: (json['title'] ?? '').toString(),
      prompt: (json['prompt'] ?? '').toString(),
      titleEn: json['titleEn']?.toString(),
      promptEn: json['promptEn']?.toString(),
      iconKey: (json['iconKey'] ?? 'spark').toString(),
      builtIn: json['builtIn'] == true,
    )._canonicalizedBuiltIn();
  }

  Map<String, dynamic> toJson() {
    return {
      'id': id,
      'title': title,
      'prompt': prompt,
      if (titleEn != null) 'titleEn': titleEn,
      if (promptEn != null) 'promptEn': promptEn,
      'iconKey': iconKey,
      'builtIn': builtIn,
    };
  }

  HomeQuickPrompt copyWith({
    String? id,
    String? title,
    String? prompt,
    String? titleEn,
    String? promptEn,
    String? iconKey,
    bool? builtIn,
  }) {
    return HomeQuickPrompt(
      id: id ?? this.id,
      title: title ?? this.title,
      prompt: prompt ?? this.prompt,
      titleEn: titleEn ?? this.titleEn,
      promptEn: promptEn ?? this.promptEn,
      iconKey: iconKey ?? this.iconKey,
      builtIn: builtIn ?? this.builtIn,
    );
  }

  HomeQuickPrompt? get _builtInDefault {
    if (!builtIn) return null;
    for (final candidate in HomeGreetingSettingsService.defaultQuickPrompts) {
      if (candidate.id == id) return candidate;
    }
    return null;
  }

  HomeQuickPrompt _canonicalizedBuiltIn() {
    final defaults = _builtInDefault;
    final legacy = _legacyBuiltInQuickPromptText[id];
    if (defaults == null || legacy == null) return this;
    return copyWith(
      title: _isDefaultText(title, legacy.title, defaults.title)
          ? defaults.title
          : title,
      prompt: _isDefaultText(prompt, legacy.prompt, defaults.prompt)
          ? defaults.prompt
          : prompt,
    );
  }

  static bool _isDefaultText(String value, String legacy, String canonical) {
    final normalized = value.trim();
    return normalized == legacy || normalized == canonical;
  }

  String resolveTitle() {
    final defaults = _builtInDefault;
    final legacy = _legacyBuiltInQuickPromptText[id];
    if (defaults != null &&
        legacy != null &&
        _isDefaultText(title, legacy.title, defaults.title)) {
      return defaults.title;
    }
    return title.trim();
  }

  String resolvePrompt() {
    final defaults = _builtInDefault;
    final legacy = _legacyBuiltInQuickPromptText[id];
    if (defaults != null &&
        legacy != null &&
        _isDefaultText(prompt, legacy.prompt, defaults.prompt)) {
      return defaults.prompt;
    }
    return prompt.trim();
  }
}

class _LegacyQuickPromptText {
  final String title;
  final String prompt;

  const _LegacyQuickPromptText({required this.title, required this.prompt});
}

// Escaped compatibility data, not app copy. Matching these exact values lets
// stable built-in IDs migrate without overwriting a user's edited fields.
const Map<String, _LegacyQuickPromptText> _legacyBuiltInQuickPromptText =
    <String, _LegacyQuickPromptText>{
      'builtin_summarize': _LegacyQuickPromptText(
        title: '\u{603b}\u{7ed3}\u{4e00}\u{4e0b}',
        prompt:
            '\u{8bf7}\u{5e2e}\u{6211}\u{603b}\u{7ed3}\u{4e0b}\u{9762}\u{5185}\u{5bb9}\u{ff0c}\u{5e76}\u{5217}\u{51fa}\u{5173}\u{952e}\u{8981}\u{70b9}\u{ff1a}',
      ),
      'builtin_search': _LegacyQuickPromptText(
        title: '\u{5e2e}\u{6211}\u{67e5}\u{4e00}\u{4e0b}',
        prompt:
            '\u{8bf7}\u{5e2e}\u{6211}\u{67e5}\u{4e00}\u{4e0b}\u{4e0b}\u{9762}\u{5185}\u{5bb9}\u{ff0c}\u{5e76}\u{7ed9}\u{51fa}\u{53ef}\u{9760}\u{6765}\u{6e90}\u{548c}\u{7b80}\u{660e}\u{7ed3}\u{8bba}\u{ff1a}',
      ),
      'builtin_execute': _LegacyQuickPromptText(
        title: '\u{6267}\u{884c}\u{4efb}\u{52a1}',
        prompt: '\u{8bf7}\u{5e2e}\u{6211}\u{6267}\u{884c}\u{8fd9}\u{4e2a}\u{4efb}\u{52a1}\u{ff1a}',
      ),
      'builtin_explore': _LegacyQuickPromptText(
        title: '\u{63a2}\u{7d22}\u{60f3}\u{6cd5}',
        prompt:
            '\u{6211}\u{60f3}\u{63a2}\u{7d22}\u{4e00}\u{4e2a}\u{60f3}\u{6cd5}\u{ff0c}\u{8bf7}\u{5148}\u{5e2e}\u{6211}\u{68b3}\u{7406}\u{53ef}\u{80fd}\u{65b9}\u{5411}\u{ff1a}',
      ),
      'builtin_install_minis_skills': _LegacyQuickPromptText(
        title: '\u{5b89}\u{88c5}\u{6280}\u{80fd}',
        prompt:
            '\u{5e2e}\u{6211}\u{5b89}\u{88c5}\u{8fd9}\u{4e9b}skills\u{ff1a}https://github.com/OpenMinis/MinisSkills',
      ),
    };

@immutable
class HomeGreetingSettings {
  final bool greetingEnabled;
  final List<HomeQuickPrompt> quickPrompts;
  final List<String> pinnedQuickPromptIds;

  const HomeGreetingSettings({
    required this.greetingEnabled,
    required this.quickPrompts,
    this.pinnedQuickPromptIds = const <String>[],
  });

  static HomeGreetingSettings get defaults => const HomeGreetingSettings(
    greetingEnabled: true,
    quickPrompts: HomeGreetingSettingsService.defaultQuickPrompts,
    pinnedQuickPromptIds: <String>[],
  );

  factory HomeGreetingSettings.fromJson(Map<String, dynamic> json) {
    final rawPrompts = json['quickPrompts'];
    final prompts = rawPrompts is List
        ? rawPrompts
              .whereType<Map>()
              .map(
                (item) =>
                    HomeQuickPrompt.fromJson(Map<String, dynamic>.from(item)),
              )
              .where((item) => item.id.trim().isNotEmpty)
              .toList(growable: false)
        : HomeGreetingSettingsService.defaultQuickPrompts;
    final rawPinnedIds = json['pinnedQuickPromptIds'];
    final pinnedIds = rawPinnedIds is List
        ? rawPinnedIds
              .map((item) => item.toString().trim())
              .where((item) => item.isNotEmpty)
              .take(2)
              .toList(growable: false)
        : const <String>[];
    return HomeGreetingSettings(
      greetingEnabled: json['greetingEnabled'] != false,
      quickPrompts: prompts,
      pinnedQuickPromptIds: pinnedIds,
    );
  }

  Map<String, dynamic> toJson() {
    return {
      'greetingEnabled': greetingEnabled,
      'quickPrompts': quickPrompts.map((item) => item.toJson()).toList(),
      'pinnedQuickPromptIds': pinnedQuickPromptIds,
    };
  }

  HomeGreetingSettings copyWith({
    bool? greetingEnabled,
    List<HomeQuickPrompt>? quickPrompts,
    List<String>? pinnedQuickPromptIds,
  }) {
    return HomeGreetingSettings(
      greetingEnabled: greetingEnabled ?? this.greetingEnabled,
      quickPrompts: quickPrompts ?? this.quickPrompts,
      pinnedQuickPromptIds: pinnedQuickPromptIds ?? this.pinnedQuickPromptIds,
    );
  }
}

class HomeGreetingSettingsService {
  static const List<HomeQuickPrompt> defaultQuickPrompts = <HomeQuickPrompt>[
    HomeQuickPrompt(
      id: 'builtin_summarize',
      title: 'Summarize',
      prompt: 'Please summarize the following content and list the key points:',
      iconKey: 'summarize',
      builtIn: true,
    ),
    HomeQuickPrompt(
      id: 'builtin_search',
      title: 'Look Up',
      prompt:
          'Please look up the following topic, then provide reliable sources and a concise conclusion:',
      iconKey: 'search',
      builtIn: true,
    ),
    HomeQuickPrompt(
      id: 'builtin_execute',
      title: 'Execute',
      prompt: 'Please help me execute this task:',
      iconKey: 'execute',
      builtIn: true,
    ),
    HomeQuickPrompt(
      id: 'builtin_explore',
      title: 'Explore',
      prompt:
          'I want to explore an idea. Please help map possible directions first:',
      iconKey: 'explore',
      builtIn: true,
    ),
    HomeQuickPrompt(
      id: 'builtin_install_minis_skills',
      title: 'Install Skills',
      prompt:
          'Help me install these skills: https://github.com/OpenMinis/MinisSkills',
      iconKey: 'install',
      builtIn: true,
    ),
  ];

  static final ValueNotifier<HomeGreetingSettings> notifier =
      ValueNotifier<HomeGreetingSettings>(HomeGreetingSettings.defaults);

  static bool _loaded = false;

  @visibleForTesting
  static void resetForTesting() {
    _loaded = false;
    notifier.value = HomeGreetingSettings.defaults;
  }

  static Future<void> load() async {
    if (_loaded) {
      return;
    }
    _loaded = true;
    final raw = StorageService.getString(kHomeGreetingSettingsStorageKey);
    if (raw == null || raw.trim().isEmpty) {
      notifier.value = HomeGreetingSettings.defaults;
      return;
    }
    try {
      final decoded = jsonDecode(raw);
      if (decoded is Map<String, dynamic>) {
        notifier.value = HomeGreetingSettings.fromJson(decoded);
      } else if (decoded is Map) {
        notifier.value = HomeGreetingSettings.fromJson(
          Map<String, dynamic>.from(decoded),
        );
      }
    } catch (error) {
      debugPrint('Load home greeting settings failed: $error');
      notifier.value = HomeGreetingSettings.defaults;
    }
  }

  static Future<bool> setGreetingEnabled(bool enabled) {
    return _save(notifier.value.copyWith(greetingEnabled: enabled));
  }

  static Future<bool> addQuickPrompt({
    required String title,
    required String prompt,
  }) {
    final normalizedTitle = title.trim();
    final normalizedPrompt = prompt.trim();
    if (normalizedTitle.isEmpty || normalizedPrompt.isEmpty) {
      return Future.value(false);
    }
    final nextPrompt = HomeQuickPrompt(
      id: 'custom_${DateTime.now().microsecondsSinceEpoch}',
      title: normalizedTitle,
      prompt: normalizedPrompt,
      iconKey: 'spark',
      builtIn: false,
    );
    return _save(
      notifier.value.copyWith(
        quickPrompts: [nextPrompt, ...notifier.value.quickPrompts],
      ),
    );
  }

  static Future<bool> updateQuickPrompt(HomeQuickPrompt prompt) {
    final nextPrompt = prompt.copyWith(
      title: prompt.title.trim(),
      prompt: prompt.prompt.trim(),
    );
    if (nextPrompt.title.isEmpty || nextPrompt.prompt.isEmpty) {
      return Future.value(false);
    }
    final nextPrompts = notifier.value.quickPrompts
        .map((item) => item.id == nextPrompt.id ? nextPrompt : item)
        .toList(growable: false);
    return _save(notifier.value.copyWith(quickPrompts: nextPrompts));
  }

  static Future<bool> deleteQuickPrompt(String id) {
    final nextPrompts = notifier.value.quickPrompts
        .where((item) => item.id != id)
        .toList(growable: false);
    final nextPinnedIds = notifier.value.pinnedQuickPromptIds
        .where((item) => item != id)
        .toList(growable: false);
    return _save(
      notifier.value.copyWith(
        quickPrompts: nextPrompts,
        pinnedQuickPromptIds: nextPinnedIds,
      ),
    );
  }

  static Future<bool> resetQuickPrompts() {
    return _save(
      notifier.value.copyWith(
        quickPrompts: defaultQuickPrompts,
        pinnedQuickPromptIds: const <String>[],
      ),
    );
  }

  static Future<bool> togglePinnedQuickPrompt(String id) {
    final normalizedId = id.trim();
    if (normalizedId.isEmpty) {
      return Future.value(false);
    }
    final existingIds = notifier.value.quickPrompts
        .map((prompt) => prompt.id)
        .toSet();
    if (!existingIds.contains(normalizedId)) {
      return Future.value(false);
    }
    final currentPinnedIds = notifier.value.pinnedQuickPromptIds;
    final nextPinnedIds = currentPinnedIds.contains(normalizedId)
        ? currentPinnedIds
              .where((item) => item != normalizedId)
              .toList(growable: false)
        : currentPinnedIds.length >= 2
        ? null
        : <String>[...currentPinnedIds, normalizedId];
    if (nextPinnedIds == null) {
      return Future.value(false);
    }
    return _save(notifier.value.copyWith(pinnedQuickPromptIds: nextPinnedIds));
  }

  static Future<bool> _save(HomeGreetingSettings settings) async {
    final saved = await StorageService.setString(
      kHomeGreetingSettingsStorageKey,
      jsonEncode(settings.toJson()),
    );
    if (saved) {
      notifier.value = settings;
    }
    return saved;
  }
}
