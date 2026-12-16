import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/services/embedded_terminal_preparation_service.dart';
import 'package:ui/services/special_permission.dart';
import 'package:ui/widgets/installation_notification_permission_button.dart';

void main() {
  for (final allow in [true, false]) {
    testWidgets('notification access is user initiated: allow=$allow', (
      tester,
    ) async {
      var snapshot = EmbeddedTerminalInitSnapshot.fromMap({'running': true});
      var granted = false;
      var requests = 0;
      var installs = 0;
      var foregroundActions = 0;
      var settingsOpens = 0;
      final preparation = EmbeddedTerminalPreparationService(
        loadSnapshot: () async => snapshot,
        progressStream: const Stream.empty(),
        prepare: () async {
          installs++;
          return {'success': true};
        },
      );
      addTearDown(preparation.dispose);
      await tester.pumpWidget(
        MaterialApp(
          locale: const Locale('en'),
          supportedLocales: const [Locale('en')],
          localizationsDelegates: const [
            GlobalMaterialLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
          ],
          home: Scaffold(
            body: Column(
              children: [
                InstallationNotificationPermissionButton(
                  preparation: preparation,
                  checkPermission: () async => granted,
                  requestPermission: () async {
                    requests++;
                    return granted = allow;
                  },
                  openSettings: () async => settingsOpens++,
                ),
                TextButton(
                  onPressed: () => foregroundActions++,
                  child: const Text('Continue'),
                ),
              ],
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Show installation notification'), findsOneWidget);
      expect(requests, 0);
      expect(installs, 0);
      await tester.tap(find.text('Continue'));
      expect(foregroundActions, 1);

      await tester.tap(find.text('Show installation notification'));
      await tester.pumpAndSettle();
      expect(requests, 1);
      expect(installs, 0);
      expect(preparation.snapshot?.running, isTrue);
      expect(find.text('Show installation notification'), findsNothing);
      if (!allow) {
        expect(find.text('Notification settings'), findsOneWidget);
        expect(settingsOpens, 0);
        await tester.tap(find.text('Notification settings'));
        await tester.pumpAndSettle();
        expect(settingsOpens, 1);
        expect(requests, 1);
      }
      await tester.tap(find.text('Continue'));
      expect(foregroundActions, 2);

      snapshot = EmbeddedTerminalInitSnapshot.fromMap({
        'completed': true,
        'success': true,
      });
      await preparation.refresh();
      await tester.pumpAndSettle();
      expect(find.text('Show installation notification'), findsNothing);
      expect(tester.takeException(), isNull);
      await tester.pumpWidget(const SizedBox.shrink());
    });
  }
}
