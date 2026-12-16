import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:ui/widgets/clawbot_menu.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/features/home/pages/chat/chat_page_models.dart';
import 'package:ui/features/home/pages/chat/widgets/chat_browser_overlay.dart';
import 'package:ui/l10n/generated/app_localizations.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';

void main() {
  tearDown(LegacyTextLocalizer.clearResolvedLocale);

  const channel = MethodChannel('com.clawbot.ai/AgentBrowserSession');
  Widget browser({ValueChanged<Offset>? onResizeRightDelta}) => MaterialApp(
    locale: const Locale('en'),
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: Scaffold(
      body: ChatBrowserOverlay(
        snapshot: const ChatBrowserSessionSnapshot(
          available: true,
          workspaceId: 'conversation_1',
          activeTabId: 2,
          currentUrl: 'https://example.com',
          title: '示例页面',
          tabs: [
            AgentBrowserTab(
              tabId: 2,
              url: 'https://example.com',
              title: '示例页面',
              isActive: true,
            ),
            AgentBrowserTab(
              tabId: 7,
              url: 'https://flutter.dev',
              title: 'Flutter',
              isActive: false,
            ),
          ],
        ),
        onSnapshotChanged: (_) {},
        onClose: () {},
        onDragDelta: (_) {},
        onResizeLeftDelta: (_) {},
        onResizeRightDelta: onResizeRightDelta ?? (_) {},
      ),
    ),
  );
  tearDown(
    () => TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, null),
  );

  testWidgets('browser action menu finishes returning before opening history', (
    tester,
  ) async {
    LegacyTextLocalizer.setResolvedLocale(const Locale('en'));
    await tester.pumpWidget(browser());
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Menu'));
    await tester.pumpAndSettle();
    expect(find.byType(ClawBotMenuSurface), findsOneWidget);
    expect(find.byType(BottomSheet), findsNothing);
    await tester.tap(find.text('History'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));
    expect(find.byType(BottomSheet), findsNothing);
    await tester.pumpAndSettle();
    expect(find.byType(ClawBotMenuSurface), findsNothing);
    expect(find.byType(BottomSheet), findsOneWidget);
    expect(find.text('No history yet'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('browser corner resize keeps its drag gesture and menu taps', (
    tester,
  ) async {
    LegacyTextLocalizer.setResolvedLocale(const Locale('en'));
    final deltas = <Offset>[];
    await tester.pumpWidget(browser(onResizeRightDelta: deltas.add));
    await tester.pumpAndSettle();
    await tester.drag(find.byTooltip('Menu'), const Offset(24, 0));
    await tester.pumpAndSettle();
    expect(deltas, isNotEmpty);
    expect(find.byType(ClawBotMenuSurface), findsNothing);
    await tester.tap(find.byTooltip('Menu'));
    await tester.pumpAndSettle();
    expect(find.byType(ClawBotMenuSurface), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('tab menu preserves selected IDs and invokes actions once', (
    tester,
  ) async {
    LegacyTextLocalizer.setResolvedLocale(const Locale('en'));
    final calls = <MethodCall>[];
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(channel, (
      call,
    ) async {
      calls.add(call);
      return null;
    });
    await tester.pumpWidget(browser());
    await tester.pumpAndSettle();
    await tester.tap(find.byIcon(Icons.layers_outlined));
    await tester.pumpAndSettle();
    expect(find.byType(BottomSheet), findsNothing);
    await tester.tap(find.text('Flutter'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));
    expect(calls, isEmpty);
    await tester.pumpAndSettle();
    expect(calls.single.method, 'selectTab');
    expect(calls.single.arguments, {'tabId': 7});
    await tester.tap(find.byIcon(Icons.layers_outlined));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Close tab').last);
    await tester.pumpAndSettle();
    expect(calls, hasLength(2));
    expect(calls.last.method, 'closeTab');
    expect(calls.last.arguments, {'tabId': 7});
    expect(tester.takeException(), isNull);
  });

  testWidgets('renders unsupported fallback and rich prompts', (tester) async {
    LegacyTextLocalizer.setResolvedLocale(const Locale('en'));

    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('en'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: ChatBrowserOverlay(
            snapshot: const ChatBrowserSessionSnapshot(
              available: true,
              workspaceId: 'conversation_1',
              activeTabId: 2,
              currentUrl: 'https://example.com',
              title: '示例页面',
              isBookmarked: true,
              canGoBack: true,
              riskChallengeDetected: true,
              recommendedNextAction:
                  'ask_user_to_complete_verification_manually',
              tabs: <AgentBrowserTab>[
                AgentBrowserTab(
                  tabId: 2,
                  url: 'https://example.com',
                  title: '示例页面',
                  isActive: true,
                ),
              ],
              externalOpenPrompt: BrowserExternalOpenPrompt(
                requestId: 'external-1',
                title: '打开应用',
                target: 'intent://demo',
              ),
              pendingDialog: BrowserDialogPrompt(
                requestId: 'dialog-1',
                type: 'prompt',
                message: '请输入内容',
                defaultValue: '默认值',
              ),
              permissionPrompt: BrowserPermissionPrompt(
                requestId: 'permission-1',
                kind: 'geolocation',
                origin: 'https://example.com',
                resources: <String>['android.permission.ACCESS_FINE_LOCATION'],
              ),
              userscriptSummary: BrowserUserscriptSummary(
                pendingInstall: BrowserUserscriptInstallPreview(
                  id: 4,
                  name: 'Demo Script',
                  description: '',
                  version: '1.0.0',
                  isUpdate: false,
                ),
              ),
            ),
            onSnapshotChanged: (_) {},
            onClose: () {},
            onDragDelta: (_) {},
            onResizeLeftDelta: (_) {},
            onResizeRightDelta: (_) {},
          ),
        ),
      ),
    );

    await tester.pumpAndSettle();

    expect(find.text('example.com'), findsOneWidget);
    expect(find.text('Verification challenge detected. Automation is paused; complete it manually to continue.'), findsOneWidget);
    expect(find.text('Open external link?'), findsOneWidget);
    expect(find.text('Page requests permission'), findsOneWidget);
    expect(find.text('Page prompt'), findsOneWidget);
    expect(find.text('Browser tool view is not supported on this platform yet'), findsOneWidget);
    expect(find.byIcon(Icons.star_rounded), findsOneWidget);
    expect(find.byIcon(Icons.arrow_back_ios_new_rounded), findsOneWidget);
  });
}
