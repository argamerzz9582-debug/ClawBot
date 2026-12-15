import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/widgets/clawbot_error_widget.dart';

void main() {
  testWidgets('global fallback replaces Flutter error widget', (tester) async {
    final originalBuilder = ErrorWidget.builder;
    addTearDown(() => ErrorWidget.builder = originalBuilder);
    installClawBotErrorWidget();
    late final Widget fallback;
    try {
      fallback = ErrorWidget.builder(
        FlutterErrorDetails(exception: StateError('test rendering failure')),
      );
    } finally {
      ErrorWidget.builder = originalBuilder;
    }

    await tester.pumpWidget(MaterialApp(home: fallback));

    expect(find.byType(ClawBotSafeErrorWidget), findsOneWidget);
    expect(find.text('Content cannot be displayed for a while.'), findsOneWidget);
  });

  testWidgets('safe error widget does not expose Flutter red error UI', (
    tester,
  ) async {
    await tester.pumpWidget(const MaterialApp(home: ClawBotSafeErrorWidget()));

    expect(find.text('Content cannot be displayed for a while.'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
