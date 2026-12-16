import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:ui/services/home_greeting_settings_service.dart';
import 'package:ui/services/storage_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() async {
    SharedPreferences.setMockInitialValues(<String, Object>{});
    await StorageService.init();
    HomeGreetingSettingsService.resetForTesting();
  });

  tearDown(HomeGreetingSettingsService.resetForTesting);

  Future<void> seedSettings(Map<String, dynamic> settings) async {
    SharedPreferences.setMockInitialValues(<String, Object>{
      kHomeGreetingSettingsStorageKey: jsonEncode(settings),
    });
    await StorageService.init();
    HomeGreetingSettingsService.resetForTesting();
    await HomeGreetingSettingsService.load();
  }

  Future<void> reloadFromStorage() async {
    final preferences = await SharedPreferences.getInstance();
    await preferences.reload();
    await StorageService.init();
    HomeGreetingSettingsService.resetForTesting();
    await HomeGreetingSettingsService.load();
  }

  Map<String, dynamic> legacyBuiltIn(
    String id,
    String title,
    String prompt,
    String titleEn,
    String promptEn,
  ) {
    return <String, dynamic>{
      'id': id,
      'title': title,
      'prompt': prompt,
      'titleEn': titleEn,
      'promptEn': promptEn,
      'iconKey': 'spark',
      'builtIn': true,
    };
  }

  test('built-in defaults are canonical English by stable ID', () async {
    await HomeGreetingSettingsService.load();

    final prompts = HomeGreetingSettingsService.notifier.value.quickPrompts;
    expect(
      prompts.map((prompt) => prompt.id),
      <String>[
        'builtin_summarize',
        'builtin_search',
        'builtin_execute',
        'builtin_explore',
        'builtin_install_minis_skills',
      ],
    );
    for (final prompt in prompts) {
      expect(prompt.resolveTitle(), prompt.title);
      expect(prompt.resolvePrompt(), prompt.prompt);
      expect(prompt.titleEn, isNull);
      expect(prompt.promptEn, isNull);
    }
    expect(prompts.first.resolveTitle(), 'Summarize');
    expect(
      prompts.first.resolvePrompt(),
      'Please summarize the following content and list the key points:',
    );
  });

  test('untouched legacy built-ins migrate and persist English by ID', () async {
    await seedSettings(<String, dynamic>{
      'greetingEnabled': true,
      'pinnedQuickPromptIds': <String>['builtin_search'],
      'quickPrompts': <Map<String, dynamic>>[
        legacyBuiltIn(
          'builtin_summarize',
          '\u603b\u7ed3\u4e00\u4e0b',
          '\u8bf7\u5e2e\u6211\u603b\u7ed3\u4e0b\u9762\u5185\u5bb9\uff0c\u5e76\u5217\u51fa\u5173\u952e\u8981\u70b9\uff1a',
          'Summarize',
          'Please summarize the following content and list the key points:',
        ),
        legacyBuiltIn(
          'builtin_search',
          '\u5e2e\u6211\u67e5\u4e00\u4e0b',
          '\u8bf7\u5e2e\u6211\u67e5\u4e00\u4e0b\u4e0b\u9762\u5185\u5bb9\uff0c\u5e76\u7ed9\u51fa\u53ef\u9760\u6765\u6e90\u548c\u7b80\u660e\u7ed3\u8bba\uff1a',
          'Look Up',
          'Please look up the following topic, then provide reliable sources and a concise conclusion:',
        ),
        legacyBuiltIn(
          'builtin_execute',
          '\u6267\u884c\u4efb\u52a1',
          '\u8bf7\u5e2e\u6211\u6267\u884c\u8fd9\u4e2a\u4efb\u52a1\uff1a',
          'Execute',
          'Please help me execute this task:',
        ),
        legacyBuiltIn(
          'builtin_explore',
          '\u63a2\u7d22\u60f3\u6cd5',
          '\u6211\u60f3\u63a2\u7d22\u4e00\u4e2a\u60f3\u6cd5\uff0c\u8bf7\u5148\u5e2e\u6211\u68b3\u7406\u53ef\u80fd\u65b9\u5411\uff1a',
          'Explore',
          'I want to explore an idea. Please help map possible directions first:',
        ),
        legacyBuiltIn(
          'builtin_install_minis_skills',
          '\u5b89\u88c5\u6280\u80fd',
          '\u5e2e\u6211\u5b89\u88c5\u8fd9\u4e9bskills\uff1ahttps://github.com/OpenMinis/MinisSkills',
          'Install Skills',
          'Help me install these skills: https://github.com/OpenMinis/MinisSkills',
        ),
      ],
    });

    final loaded = HomeGreetingSettingsService.notifier.value;
    expect(loaded.pinnedQuickPromptIds, <String>['builtin_search']);
    for (final prompt in loaded.quickPrompts) {
      final canonical = HomeGreetingSettingsService.defaultQuickPrompts
          .singleWhere((candidate) => candidate.id == prompt.id);
      expect(prompt.title, canonical.title);
      expect(prompt.prompt, canonical.prompt);
      expect(prompt.resolveTitle(), canonical.title);
      expect(prompt.resolvePrompt(), canonical.prompt);
    }

    expect(await HomeGreetingSettingsService.setGreetingEnabled(false), isTrue);
    final persisted = StorageService.getString(kHomeGreetingSettingsStorageKey)!;
    expect(persisted.contains(RegExp(r'[\u3400-\u9fff]')), isFalse);

    await reloadFromStorage();
    final reloaded = HomeGreetingSettingsService.notifier.value;
    expect(reloaded.greetingEnabled, isFalse);
    expect(reloaded.pinnedQuickPromptIds, <String>['builtin_search']);
    expect(reloaded.quickPrompts.first.title, 'Summarize');
    expect(reloaded.quickPrompts[1].title, 'Look Up');
  });

  test('migration preserves edited built-in fields independently', () async {
    await seedSettings(<String, dynamic>{
      'quickPrompts': <Map<String, dynamic>>[
        legacyBuiltIn(
          'builtin_summarize',
          'My custom label',
          '\u8bf7\u5e2e\u6211\u603b\u7ed3\u4e0b\u9762\u5185\u5bb9\uff0c\u5e76\u5217\u51fa\u5173\u952e\u8981\u70b9\uff1a',
          'Summarize',
          'Please summarize the following content and list the key points:',
        ),
        const HomeQuickPrompt(
          id: 'builtin_execute',
          title: 'Execute',
          prompt: '\u4fdd\u7559\u6211\u7684\u81ea\u5b9a\u4e49\u63d0\u793a',
          iconKey: 'execute',
          builtIn: true,
        ).toJson(),
      ],
    });

    final prompts = HomeGreetingSettingsService.notifier.value.quickPrompts;
    expect(prompts[0].resolveTitle(), 'My custom label');
    expect(
      prompts[0].resolvePrompt(),
      'Please summarize the following content and list the key points:',
    );
    expect(prompts[1].resolveTitle(), 'Execute');
    expect(prompts[1].resolvePrompt(), '\u4fdd\u7559\u6211\u7684\u81ea\u5b9a\u4e49\u63d0\u793a');

    expect(await HomeGreetingSettingsService.setGreetingEnabled(true), isTrue);
    await reloadFromStorage();
    final reloaded = HomeGreetingSettingsService.notifier.value.quickPrompts;
    expect(reloaded[0].title, 'My custom label');
    expect(reloaded[1].prompt, '\u4fdd\u7559\u6211\u7684\u81ea\u5b9a\u4e49\u63d0\u793a');
  });

  test('custom prompts preserve user text across add edit pin and delete', () async {
    await HomeGreetingSettingsService.load();
    expect(
      await HomeGreetingSettingsService.addQuickPrompt(
        title: '  \u6211\u7684\u7b14\u8bb0  ',
        prompt: '  \u4fdd\u7559\u4e2d\u6587\u5185\u5bb9  ',
      ),
      isTrue,
    );

    final added = HomeGreetingSettingsService.notifier.value.quickPrompts.first;
    expect(added.builtIn, isFalse);
    expect(added.id, startsWith('custom_'));
    expect(added.resolveTitle(), '\u6211\u7684\u7b14\u8bb0');
    expect(added.resolvePrompt(), '\u4fdd\u7559\u4e2d\u6587\u5185\u5bb9');

    final edited = added.copyWith(
      title: '  Edited note  ',
      prompt: '  Keep \u7528\u6237\u5185\u5bb9 unchanged  ',
    );
    expect(
      await HomeGreetingSettingsService.updateQuickPrompt(edited),
      isTrue,
    );
    expect(
      await HomeGreetingSettingsService.togglePinnedQuickPrompt(added.id),
      isTrue,
    );
    await reloadFromStorage();

    final reloaded = HomeGreetingSettingsService.notifier.value;
    final saved = reloaded.quickPrompts.singleWhere(
      (prompt) => prompt.id == added.id,
    );
    expect(saved.title, 'Edited note');
    expect(saved.prompt, 'Keep \u7528\u6237\u5185\u5bb9 unchanged');
    expect(reloaded.pinnedQuickPromptIds, <String>[added.id]);

    expect(
      await HomeGreetingSettingsService.deleteQuickPrompt(added.id),
      isTrue,
    );
    await reloadFromStorage();
    final afterDelete = HomeGreetingSettingsService.notifier.value;
    expect(afterDelete.quickPrompts.any((prompt) => prompt.id == added.id), isFalse);
    expect(afterDelete.pinnedQuickPromptIds, isEmpty);
  });
}
