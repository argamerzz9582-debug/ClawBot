import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/features/home/pages/chat/widgets/chat_empty_greeting.dart';
import 'package:ui/l10n/generated/app_localizations.dart';

void main() {
  testWidgets('does not show a standalone guide action', (tester) async {
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('en'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: MediaQuery(
            data: const MediaQueryData(disableAnimations: true),
            child: const ChatEmptyGreeting(),
          ),
        ),
      ),
    );
    await tester.pump();

    expect(
      find.byKey(const ValueKey('chat-empty-clawbot-guide')),
      findsNothing,
    );
  });

  testWidgets('uses English Georgia greeting across host locales', (
    tester,
  ) async {
    const rotatingWords = <String>{
      'chat',
      'execute',
      'build',
      'explore',
      'plan',
      'summarize',
      'search',
      'remember',
    };
    for (final locale in const <Locale>[
      Locale('en', 'US'),
      Locale('pt', 'BR'),
      Locale('ar'),
    ]) {
      await tester.pumpWidget(
        MaterialApp(
          locale: locale,
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: const Scaffold(
            body: MediaQuery(
              data: MediaQueryData(disableAnimations: true),
              child: ChatEmptyGreeting(agentName: 'OpenCode'),
            ),
          ),
        ),
      );
      await tester.pump();

      expect(find.text("Hi 👋, I'm OpenCode"), findsOneWidget);
      expect(find.text('I can help you'), findsOneWidget);
      expect(find.textContaining("I'm ClawBot"), findsNothing);
      final keyword = tester
          .widgetList<Text>(find.byType(Text))
          .singleWhere((text) => rotatingWords.contains(text.data));
      expect(keyword.style?.fontFamily, 'Georgia');
      expect(
        keyword.style?.fontFamilyFallback?.take(4),
        <String>['Times New Roman', 'Noto Serif', 'serif', 'Noto Serif CJK SC'],
      );
      expect(
        keyword.style?.fontFamilyFallback?.toSet().length,
        keyword.style?.fontFamilyFallback?.length,
      );
      await tester.pumpWidget(const SizedBox.shrink());
    }
  });
}
