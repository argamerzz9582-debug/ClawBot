import 'dart:ui';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';
import 'package:ui/services/office_preview_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const channel = MethodChannel('com.clawbot.ai/file_save');
  final messenger =
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
  const hostLocales = <String, Locale>{
    'en': Locale('en', 'US'),
    'pt': Locale('pt', 'BR'),
    'ar': Locale('ar'),
  };

  setUp(() => LegacyTextLocalizer.setResolvedLocale(const Locale('en', 'US')));
  tearDown(() => messenger.setMockMethodCallHandler(channel, null));

  test(
    'only the source identity crosses the channel and every paragraph is retained',
    () async {
      final paragraphs = List.generate(
        30,
        (i) => '$i:${'\u6b63\u6587' * 200}:END-$i',
      );
      messenger.setMockMethodCallHandler(channel, (call) async {
        expect(call.method, 'loadOfficePreview');
        expect(call.arguments, {
          'path': '/workspace/long.docx',
          'previewKind': 'office_word',
        });
        return {
          'sections': [
            {'lines': paragraphs, 'tableRows': <Object?>[]},
          ],
        };
      });
      final preview = await ClawBotOfficePreviewService.loadPreview(
        path: '/workspace/long.docx',
        previewKind: 'office_word',
      );
      expect(preview.sections.single.lines, paragraphs);
      expect(preview.summary, 'Extracted 30 paragraphs in total');
      expect(preview.truncated, isFalse);
    },
  );

  for (final entry in hostLocales.entries) {
    final localeName = entry.key;
    final locale = entry.value;

    test('Word presentation stays English with a $localeName host locale', () async {
      LegacyTextLocalizer.setResolvedLocale(locale);
      const sourceLines = <String>['\u7b2c\u4e00\u6bb5', '\u7b2c\u4e8c\u6bb5'];
      messenger.setMockMethodCallHandler(
        channel,
        (_) async => {
          'sections': [
            {'lines': sourceLines, 'tableRows': <Object?>[]},
          ],
        },
      );
      final preview = await ClawBotOfficePreviewService.loadPreview(
        path: '/workspace/demo.docx',
        previewKind: 'office_word',
      );
      expect(preview.kindLabel, 'Word Preview');
      expect(preview.summary, 'Extracted 2 paragraphs in total');
      expect(preview.sections.single.title, 'Body');
      expect(
        preview.sections.single.subtitle,
        'Scroll to view extracted document content',
      );
      expect(preview.sections.single.lines, sourceLines);
    });

    test(
      'sheet presentation preserves source data and English chrome with a $localeName host locale',
      () async {
        LegacyTextLocalizer.setResolvedLocale(locale);
        const sourceTitle = '\u539f\u5de5\u4f5c\u8868';
        final rows = List.generate(
          25,
          (_) => List.filled(12, '${'\u6570\u636e' * 80}:END'),
        );
        messenger.setMockMethodCallHandler(
          channel,
          (_) async => {
            'sections': [
              {'title': sourceTitle, 'lines': <Object?>[], 'tableRows': rows},
              {'title': '', 'lines': <Object?>[], 'tableRows': <Object?>[]},
            ],
          },
        );
        final preview = await ClawBotOfficePreviewService.loadPreview(
          path: '/workspace/demo.xlsx',
          previewKind: 'office_sheet',
        );
        expect(preview.kindLabel, 'Excel Preview');
        expect(preview.summary, 'Extracted 2 worksheets in total');
        expect(preview.sections.first.title, sourceTitle);
        expect(preview.sections.first.subtitle, 'Extracted 25 rows in total');
        expect(preview.sections.first.tableRows, rows);
        expect(preview.sections.first.hasTable, isTrue);
        expect(preview.sections.last.title, 'Sheet 2');
        expect(preview.sections.last.subtitle, 'No cell content extracted');
        expect(preview.sections.last.lines, [
          'No previewable text in this worksheet',
        ]);
        expect(preview.truncated, isFalse);
      },
    );

    test('slide presentation stays English with a $localeName host locale', () async {
      LegacyTextLocalizer.setResolvedLocale(locale);
      final lines = List.generate(
        12,
        (i) => '$i:${'\u5e7b\u706f\u7247' * 100}:END-$i',
      );
      messenger.setMockMethodCallHandler(
        channel,
        (_) async => {
          'sections': [
            {'lines': lines, 'tableRows': <Object?>[]},
            {'lines': <Object?>[], 'tableRows': <Object?>[]},
          ],
        },
      );
      final preview = await ClawBotOfficePreviewService.loadPreview(
        path: '/workspace/demo.pptx',
        previewKind: 'office_slide',
      );
      expect(preview.kindLabel, 'PowerPoint Preview');
      expect(preview.summary, 'Extracted 2 slides in total');
      expect(preview.sections.first.title, 'Slide 1');
      expect(preview.sections.first.lines, lines);
      expect(preview.sections.last.title, 'Slide 2');
      expect(preview.sections.last.lines, [
        'No extractable text on this slide',
      ]);
      expect(preview.truncated, isFalse);
    });

    test('native errors stay English with a $localeName host locale', () async {
      LegacyTextLocalizer.setResolvedLocale(locale);
      const cases = <String, String>{
        'OFFICE_UNSUPPORTED': 'This Office file type is not supported',
        'OFFICE_MISSING_ENTRY': 'File missing: detail',
        'OFFICE_EMPTY_WORD': 'No previewable Word text content found',
        'OFFICE_EMPTY_SHEETS': 'No previewable Excel worksheet content found',
        'OFFICE_EMPTY_SLIDES': 'No previewable PowerPoint slides found',
        'OFFICE_XML_ERROR': 'Failed to parse Office file structure: detail',
        'OFFICE_PREVIEW_FAILED': 'Office file preview failed: detail',
      };
      for (final entry in cases.entries) {
        messenger.setMockMethodCallHandler(
          channel,
          (_) async =>
              throw PlatformException(code: entry.key, message: 'detail'),
        );
        await expectLater(
          ClawBotOfficePreviewService.loadPreview(
            path: '/workspace/broken.docx',
            previewKind: 'office_word',
          ),
          throwsA(
            isA<StateError>().having(
              (error) => error.message,
              'message',
              entry.value,
            ),
          ),
        );
      }
    });
  }
}
